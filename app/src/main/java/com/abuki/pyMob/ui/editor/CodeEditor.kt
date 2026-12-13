package com.abuki.pyMob.ui.editor

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONObject
import org.json.JSONTokener

/**
 * Shared handle used by the chrome around the editor.
 *
 * The buffer lives in a WebView, so it cannot be read synchronously the way an
 * [android.widget.EditText] could. [CodeMirrorEditor] keeps a Kotlin mirror of
 * every change it is told about, which is what [flushNow] publishes, so Run and
 * Save always see the text that is on screen.
 */
class EditorHandle {
    internal var owner: CodeMirrorEditor? = null
    internal var flush: (() -> Unit)? = null
    internal var blur: (() -> Unit)? = null

    fun flushNow() {
        flush?.invoke()
    }

    /** Releases the IME without touching Compose focus state elsewhere. */
    fun blurEditor() {
        blur?.invoke()
    }

    fun undo() {
        owner?.undo()
    }

    fun redo() {
        owner?.redo()
    }
}

@Composable
fun CodeEditor(
    path: String,
    initialText: String,
    onTextChange: (path: String, text: String) -> Unit,
    onModified: (path: String) -> Unit,
    onCursorChange: (line: Int, column: Int) -> Unit,
    handle: EditorHandle,
    modifier: Modifier = Modifier,
) {
    // The WebView is created once and outlives these lambdas, so it reaches the
    // current callbacks through remembered state instead of capturing copies.
    val textChange = rememberUpdatedState(onTextChange)
    val modified = rememberUpdatedState(onModified)
    val cursorChange = rememberUpdatedState(onCursorChange)

    AndroidView(
        factory = { ctx ->
            CodeMirrorEditor(
                context = ctx,
                onTextChange = { line, text -> textChange.value(line, text) },
                onModified = { line -> modified.value(line) },
                onCursorChange = { line, column -> cursorChange.value(line, column) },
                handle = handle,
            )
        },
        update = { view -> view.sync(path, initialText) },
        onRelease = { view -> view.release() },
        modifier = modifier.fillMaxSize(),
    )
}

/**
 * CodeMirror 5 hosted in a WebView.
 *
 * Android's [android.text.DynamicLayout] reflows the whole editable buffer, so
 * a 2 MB file can pin the main thread for minutes. CodeMirror only lays out the
 * visible window, which keeps opening, scrolling and typing instant for the
 * files CS1 students actually work with.
 *
 * Text moves in both directions:
 *
 *  - Kotlin -> JS as chunked `evaluateJavascript` calls, because no single
 *    message should carry a multi-megabyte document;
 *  - JS -> Kotlin as incremental diffs, applied to a [StringBuilder] mirror.
 *    Only a tiny "modified" signal travels while typing; [flushNow] publishes
 *    the full text when the student saves or runs, so Run and Save never
 *    observe a stale buffer.
 */
@SuppressLint("ViewConstructor")
internal class CodeMirrorEditor(
    context: Context,
    private val onTextChange: (path: String, text: String) -> Unit,
    private val onModified: (path: String) -> Unit,
    private val onCursorChange: (line: Int, column: Int) -> Unit,
    private val handle: EditorHandle,
) : WebView(context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val mirror = StringBuilder()

    /** Path whose document is currently loaded in the WebView. */
    private var loadedPath: String? = null

    /**
     * The exact string instance the ViewModel holds for [loadedPath]. Reference
     * equality lets [sync] recognise our own echo without comparing megabytes.
     */
    private var lastPushed: String? = null

    private var ready = false
    private var released = false

    /** True from [loadDoc] until CodeMirror confirms it swapped the document. */
    private var loading = false

    /** An edit arrived while the document was being swapped. */
    private var needsResync = false
    private var resyncInFlight = false
    private var dirty = false

    /** True once the current dirty buffer has been reported to the UI. */
    private var modifiedNotified = false

    private val queued = ArrayDeque<String>()

    init {
        settings.javaScriptEnabled = true
        settings.allowFileAccess = true
        settings.defaultTextEncodingName = "utf-8"
        settings.textZoom = 100
        settings.setSupportZoom(false)
        settings.builtInZoomControls = false
        settings.displayZoomControls = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // The page ships its own dark palette; darkening would invert it.
            settings.isAlgorithmicDarkeningAllowed = false
        } else {
            @Suppress("DEPRECATION")
            settings.setForceDark(WebSettings.FORCE_DARK_OFF)
        }
        setBackgroundColor(BACKGROUND)
        isHorizontalScrollBarEnabled = false
        isVerticalScrollBarEnabled = false
        webViewClient = WebViewClient()
        addJavascriptInterface(Bridge(), JS_INTERFACE)
        loadUrl(EDITOR_URL)

        handle.owner = this
        handle.flush = { flushNow() }
        handle.blur = { blurEditor() }
    }

    /**
     * Brings the WebView in line with the ViewModel. Called on every
     * recomposition, so the common paths have to stay allocation free.
     */
    fun sync(path: String, text: String) {
        if (released) return
        if (path != loadedPath) {
            flushNow()
            loadDoc(path, text)
            return
        }
        // Our own echo, or content that has not changed since the load.
        if (text === lastPushed || text == lastPushed) return
        loadDoc(path, text)
    }

    /** Publishes the mirrored buffer on demand (Save, Run, tab close, background). */
    fun flushNow() {
        pushNow()
    }

    fun undo() {
        if (released) return
        eval("$JS.__undo()")
        requestFocus()
    }

    fun redo() {
        if (released) return
        eval("$JS.__redo()")
        requestFocus()
    }

    fun release() {
        if (released) return
        pushNow()
        released = true
        mainHandler.removeCallbacksAndMessages(null)
        if (handle.owner === this) {
            handle.owner = null
            handle.flush = null
            handle.blur = null
        }
        stopLoading()
        removeJavascriptInterface(JS_INTERFACE)
        destroy()
    }

    private fun blurEditor() {
        clearFocus()
        if (!released && ready) evaluateJavascript("$JS.__blur()", null)
    }

    private fun loadDoc(path: String, text: String) {
        loadedPath = path
        lastPushed = text
        mirror.setLength(0)
        mirror.append(text)
        dirty = false
        modifiedNotified = false
        loading = true
        needsResync = false
        val chunks = splitForJs(text)
        eval("$JS.__docBegin(${chunks.size})")
        chunks.forEachIndexed { index, chunk ->
            eval("$JS.__docPush($index,${JSONObject.quote(chunk)})")
        }
        eval("$JS.__docApply()")
    }

    private fun handleChange(start: Int, end: Int, text: String) {
        if (released) return
        if (loading) {
            // The document is being replaced; the mirror would be meaningless.
            needsResync = true
            return
        }
        val length = mirror.length
        val from = start.coerceIn(0, length)
        val to = end.coerceIn(from, length)
        if (from != start || to != end) {
            Log.w(TAG, "diff out of range: [$start,$end) on $length chars")
            needsResync = true
            resync()
            return
        }
        mirror.replace(from, to, text)
        dirty = true
        if (!modifiedNotified) {
            modifiedNotified = true
            loadedPath?.let(onModified)
        }
    }

    private fun handleDocApplied() {
        if (released) return
        loading = false
        if (needsResync) {
            needsResync = false
            resync()
        }
    }

    private fun handleReady() {
        if (released) return
        ready = true
        while (queued.isNotEmpty()) {
            evaluateJavascript(queued.removeFirst(), null)
        }
    }

    private fun pushNow() {
        val path = loadedPath
        if (released || path == null || !dirty) return
        dirty = false
        modifiedNotified = false
        val text = mirror.toString()
        lastPushed = text
        onTextChange(path, text)
    }

    /** Pulls the authoritative document after the mirror and CodeMirror diverge. */
    private fun resync() {
        if (released || resyncInFlight) return
        resyncInFlight = true
        evaluateJavascript("$JS.__docGet()") { result ->
            resyncInFlight = false
            if (released || result == null || result == "null") return@evaluateJavascript
            val text = try {
                JSONTokener(result).nextValue() as? String
            } catch (_: Exception) {
                null
            } ?: return@evaluateJavascript
            mirror.setLength(0)
            mirror.append(text)
            dirty = true
            pushNow()
        }
    }

    private fun eval(script: String) {
        if (released) return
        if (ready) {
            evaluateJavascript(script, null)
        } else {
            queued.addLast(script)
        }
    }

    private inner class Bridge {
        @JavascriptInterface
        fun onReady() {
            mainHandler.post { handleReady() }
        }

        @JavascriptInterface
        fun onChange(start: Int, end: Int, text: String) {
            mainHandler.post { handleChange(start, end, text) }
        }

        @JavascriptInterface
        fun onCursor(line: Int, column: Int) {
            mainHandler.post { if (!released) onCursorChange(line, column) }
        }

        @JavascriptInterface
        fun onDocApplied() {
            mainHandler.post { handleDocApplied() }
        }
    }

    /**
     * Splits the document for `evaluateJavascript`. Every chunk has to be a
     * complete JavaScript string literal on its own, so a chunk may never end
     * between the halves of a surrogate pair; preferring a nearby newline keeps
     * line-oriented diffs sane as well.
     */
    private fun splitForJs(text: String): List<String> {
        if (text.length <= CHUNK_CHARS) return listOf(text)
        val chunks = ArrayList<String>(text.length / CHUNK_CHARS + 1)
        var start = 0
        while (start < text.length) {
            var end = minOf(start + CHUNK_CHARS, text.length)
            if (end < text.length) {
                if (text[end - 1].isHighSurrogate()) end -= 1
                val newline = text.lastIndexOf('\n', end - 1)
                if (newline >= start + CHUNK_CHARS / 2) end = newline + 1
            }
            if (end <= start) end = minOf(start + CHUNK_CHARS, text.length)
            chunks.add(text.substring(start, end))
            start = end
        }
        return chunks
    }

    private companion object {
        const val TAG = "PyMobEditor"
        const val EDITOR_URL = "file:///android_asset/editor/editor.html"
        const val JS_INTERFACE = "PyMob"
        const val JS = "window"
        const val CHUNK_CHARS = 100_000
        val BACKGROUND = 0xFF0A111C.toInt()
    }
}
