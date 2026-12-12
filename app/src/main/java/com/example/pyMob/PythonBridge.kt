package com.example.pyMob

import android.os.Handler
import android.os.Looper
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicLong

/**
 * Static entry points called by Python through Chaquopy.  Scene updates and
 * output are posted to the main thread.  `dialog` blocks the Python worker
 * until the Compose dialog has a result, which mirrors Tk's modal behaviour.
 */
object PythonBridge {
    private const val CANCELLED = "{\"cancelled\":true}"

    interface Listener {
        fun onPythonOutput(text: String, isError: Boolean)
        fun onPythonScene(json: String)
        fun onPythonClearScene()
        fun onPythonImage(json: String)
        fun onPythonDialog(requestId: Long, specJson: String)
    }

    private class PendingDialog {
        val latch = CountDownLatch(1)
        @Volatile var result: String? = null
    }

    private val main = Handler(Looper.getMainLooper())
    private val nextDialogId = AtomicLong(1L)
    private val pending = ConcurrentHashMap<Long, PendingDialog>()

    @Volatile
    private var listener: Listener? = null

    fun setListener(value: Listener?) {
        listener = value
    }

    fun clearListener(value: Listener) {
        if (listener === value) {
            listener = null
        }
    }

    @JvmStatic
    fun output(text: String, error: Boolean) {
        if (text.isEmpty()) return
        val target = listener ?: return
        main.post { target.onPythonOutput(text, error) }
    }

    @JvmStatic
    fun scene(sceneJson: String) {
        if (sceneJson.isEmpty()) return
        val target = listener ?: return
        main.post { target.onPythonScene(sceneJson) }
    }

    @JvmStatic
    fun clearScene() {
        val target = listener ?: return
        main.post { target.onPythonClearScene() }
    }

    @JvmStatic
    fun image(payloadJson: String) {
        if (payloadJson.isEmpty()) return
        val target = listener ?: return
        main.post { target.onPythonImage(payloadJson) }
    }

    @JvmStatic
    fun dialog(specJson: String): String {
        val target = listener ?: return CANCELLED
        val id = nextDialogId.getAndIncrement()
        val request = PendingDialog()
        pending[id] = request
        main.post {
            val current = listener
            if (current == null) {
                resolveDialog(id, CANCELLED)
            } else {
                current.onPythonDialog(id, specJson)
            }
        }
        return try {
            request.latch.await()
            request.result ?: CANCELLED
        } catch (interrupted: InterruptedException) {
            Thread.currentThread().interrupt()
            CANCELLED
        } finally {
            pending.remove(id)
        }
    }

    fun resolveDialog(requestId: Long, resultJson: String) {
        val request = pending.remove(requestId) ?: return
        request.result = resultJson
        request.latch.countDown()
    }

    fun cancelPendingDialogs() {
        for (id in pending.keys.toList()) {
            resolveDialog(id, CANCELLED)
        }
    }
}
