package com.abuki.pyMob

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chaquo.python.Python
import com.abuki.pyMob.data.ProjectInfo
import com.abuki.pyMob.data.ProjectRepository
import com.abuki.pyMob.model.BridgeDialogRequest
import com.abuki.pyMob.model.BridgeDialogResult
import com.abuki.pyMob.model.BridgeDialogSpec
import com.abuki.pyMob.model.ConsoleChunk
import com.abuki.pyMob.model.ConsoleKind
import com.abuki.pyMob.model.FileNode
import com.abuki.pyMob.model.ImageViewerState
import com.abuki.pyMob.model.OpenFile
import com.abuki.pyMob.model.OutputTab
import com.abuki.pyMob.model.ProjectFile
import com.abuki.pyMob.model.SceneParser
import com.abuki.pyMob.model.SceneSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

class IdeViewModel(application: Application) : AndroidViewModel(application), PythonBridge.Listener {
    private val repository = ProjectRepository(application)

    var projects by mutableStateOf<List<ProjectInfo>>(emptyList())
        private set
    var currentProject by mutableStateOf<ProjectInfo?>(null)
        private set
    var files by mutableStateOf<List<ProjectFile>>(emptyList())
        private set
    var directories by mutableStateOf<List<String>>(emptyList())
        private set
    var worlds by mutableStateOf<List<String>>(emptyList())
        private set
    var openFiles by mutableStateOf<List<OpenFile>>(emptyList())
        private set
    var activePath by mutableStateOf<String?>(null)
        private set
    var isReady by mutableStateOf(false)
        private set
    var isRunning by mutableStateOf(false)
        private set
    var exitCode by mutableStateOf<Int?>(null)
        private set
    var console by mutableStateOf<List<ConsoleChunk>>(emptyList())
        private set
    var scene by mutableStateOf<SceneSnapshot?>(null)
        private set
    var selectedOutput by mutableStateOf(OutputTab.CONSOLE)
        private set
    var busyMessage by mutableStateOf<String?>(null)
        private set
    var activeDialog by mutableStateOf<BridgeDialogRequest?>(null)
        private set
    var imageViewer by mutableStateOf<ImageViewerState?>(null)
        private set
    var cursorLine by mutableStateOf(1)
        private set
    var cursorColumn by mutableStateOf(1)
        private set

    /**
     * Files whose editor buffer differs from the last flushed copy. The
     * editor no longer pushes after every pause, so this set carries the
     * "unsaved" dot until Save or Run publishes the text.
     */
    var editedPaths by mutableStateOf<Set<String>>(emptySet())
        private set

    val messages = Channel<String>(Channel.BUFFERED)

    private var nextConsoleId = 1L
    private val dialogQueue = ArrayDeque<BridgeDialogRequest>()
    private var sceneAutoShown = false
    private var outputManuallySelected = false
    private val sceneChannel = Channel<String>(Channel.CONFLATED)
    private var pendingExternalFile: android.net.Uri? = null

    @Volatile
    private var sceneEpoch = 0

    val activeFile: OpenFile?
        get() = openFiles.firstOrNull { it.relativePath == activePath }

    init {
        PythonBridge.setListener(this)
        viewModelScope.launch(Dispatchers.Default) {
            for (payload in sceneChannel) {
                val epoch = sceneEpoch
                val parsed = try {
                    SceneParser.parse(payload)
                } catch (_: Exception) {
                    null
                } ?: continue
                withContext(Dispatchers.Main) {
                    if (epoch != sceneEpoch) return@withContext
                    scene = parsed
                    if (parsed.scenes.isEmpty()) {
                        if (selectedOutput == OutputTab.WORLD && sceneAutoShown) {
                            selectedOutput = OutputTab.CONSOLE
                        }
                    } else if (!sceneAutoShown && !outputManuallySelected) {
                        selectedOutput = OutputTab.WORLD
                        sceneAutoShown = true
                    }
                }
            }
        }
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                repository.ensureInitialized()
                val allProjects = repository.listProjects()
                val remembered = repository.lastProjectName()
                val project = allProjects.firstOrNull { it.name == remembered } ?: allProjects.firstOrNull()
                val projectFiles = project?.let(repository::listFiles) ?: emptyList()
                val projectDirectories = project?.let(repository::listDirectories) ?: emptyList()
                val initial = project?.let { current ->
                    projectFiles.firstOrNull { it.isPython }?.let { file ->
                        repository.readText(current, file.relativePath)?.let { text -> file to text }
                    }
                }
                LoadedState(allProjects, project, projectFiles, projectDirectories, repository.worldNames(), initial)
            }
            projects = loaded.projects
            currentProject = loaded.project
            files = loaded.files
            directories = loaded.directories
            worlds = loaded.worlds
            loaded.project?.let { repository.rememberProject(it) }
            loaded.initial?.let { (file, text) ->
                openFiles = listOf(OpenFile(file.relativePath, file.name, text, text))
                activePath = file.relativePath
            }
            isReady = true
            consumePendingExternalFile()
        }
    }

    fun fileTree(): List<FileNode> = repository.buildFileTree(files, directories)

    // ------------------------------------------------------------------
    // Project lifecycle

    fun selectProject(project: ProjectInfo) {
        if (project.name == currentProject?.name) return
        viewModelScope.launch {
            busyMessage = "Opening ${project.name}…"
            val previous = currentProject
            if (previous != null) {
                persistDirty(previous)
            }
            val loaded = withContext(Dispatchers.IO) {
                val projectFiles = repository.listFiles(project)
                val projectDirectories = repository.listDirectories(project)
                val initial = projectFiles.firstOrNull { it.isPython }?.let { file ->
                    repository.readText(project, file.relativePath)?.let { text -> file to text }
                }
                ProjectContent(projectFiles, projectDirectories, repository.worldNames(), initial)
            }
            repository.rememberProject(project)
            currentProject = project
            files = loaded.files
            directories = loaded.directories
            worlds = loaded.worlds
            openFiles = emptyList()
            activePath = null
            resetRunUi()
            loaded.initial?.let { (file, text) ->
                openFiles = listOf(OpenFile(file.relativePath, file.name, text, text))
                activePath = file.relativePath
            }
            busyMessage = null
        }
    }

    fun createProject(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            busyMessage = "Creating project…"
            try {
                val project = withContext(Dispatchers.IO) { repository.createProject(name) }
                currentProject?.let { persistDirty(it) }
                refreshProjects()
                busyMessage = null
                activateProject(project)
                message("Created “${project.name}”.")
            } catch (error: Exception) {
                busyMessage = null
                message(error.message ?: "Could not create the project.")
            }
        }
    }

    fun deleteCurrentProject() {
        val project = currentProject ?: return
        viewModelScope.launch {
            busyMessage = "Deleting ${project.name}…"
            persistDirty(project)
            val ok = withContext(Dispatchers.IO) { repository.deleteProject(project) }
            busyMessage = null
            if (!ok) {
                message("Could not delete the project.")
                return@launch
            }
            val all = withContext(Dispatchers.IO) { repository.listProjects() }
            projects = all
            openFiles = emptyList()
            activePath = null
            resetRunUi()
            if (all.isEmpty()) {
                val scratch = withContext(Dispatchers.IO) { repository.createProject("Scratch") }
                projects = withContext(Dispatchers.IO) { repository.listProjects() }
                activateProject(scratch)
            } else {
                activateProject(all.first())
            }
            message("Deleted “${project.name}”.")
        }
    }

    fun importProject(uri: android.net.Uri) {
        viewModelScope.launch {
            busyMessage = "Importing folder…"
            try {
                val project = withContext(Dispatchers.IO) {
                    repository.importProject(uri, null)
                }
                currentProject?.let { persistDirty(it) }
                refreshProjects()
                busyMessage = null
                activateProject(project)
                message("Imported “${project.name}” into local storage.")
            } catch (error: Exception) {
                busyMessage = null
                message(error.message ?: "Could not import that folder.")
            }
        }
    }

    fun exportCurrentProject(uri: android.net.Uri) {
        val project = currentProject ?: return
        viewModelScope.launch {
            busyMessage = "Exporting ${project.name}…"
            try {
                persistDirty(project)
                val exportedName = withContext(Dispatchers.IO) {
                    repository.exportProject(project, uri)
                }
                busyMessage = null
                message("Exported to “$exportedName”.")
            } catch (error: Exception) {
                busyMessage = null
                message(error.message ?: "Could not export the project.")
            }
        }
    }

    /**
     * Called when PyMob is chosen as the viewer for a `.py` file. The file is
     * copied into the local "Opened Files" project while Android's temporary
     * read grant is still valid.
     */
    fun openExternalFile(uri: android.net.Uri) {
        pendingExternalFile = uri
        if (isReady) consumePendingExternalFile()
    }

    private fun consumePendingExternalFile() {
        val uri = pendingExternalFile ?: return
        pendingExternalFile = null
        viewModelScope.launch {
            busyMessage = "Opening file…"
            try {
                val previous = currentProject
                if (previous != null) persistDirty(previous)
                val opened = withContext(Dispatchers.IO) { repository.importExternalFile(uri) }
                refreshProjects()
                activateProject(opened.project)
                if (openFiles.none { it.relativePath == opened.file.relativePath }) {
                    openFiles = openFiles + OpenFile(
                        opened.file.relativePath,
                        opened.file.name,
                        opened.text,
                        opened.text,
                    )
                }
                activePath = opened.file.relativePath
                busyMessage = null
                message("Opened ${opened.file.name}.")
            } catch (error: Exception) {
                busyMessage = null
                message(error.message ?: "Could not open that file.")
            }
        }
    }

    fun copyWorldToProject(worldName: String) {
        val project = currentProject ?: return
        viewModelScope.launch {
            try {
                val file = withContext(Dispatchers.IO) { repository.copyWorld(project, worldName) }
                refreshFiles()
                message("Copied ${file.name} into worlds/.")
            } catch (error: Exception) {
                message(error.message ?: "Could not copy the world.")
            }
        }
    }

    // ------------------------------------------------------------------
    // Files and editor

    fun openFile(file: ProjectFile) {
        if (activePath == file.relativePath) return
        if (openFiles.any { it.relativePath == file.relativePath }) {
            activePath = file.relativePath
            return
        }
        val project = currentProject ?: return
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) {
                repository.readText(project, file.relativePath)
            }
            if (text == null) {
                message("That file is too large or is not a text file.")
                return@launch
            }
            openFiles = openFiles + OpenFile(file.relativePath, file.name, text, text)
            activePath = file.relativePath
        }
    }

    fun closeFile(relativePath: String) {
        val project = currentProject
        val closing = openFiles.firstOrNull { it.relativePath == relativePath } ?: return
        viewModelScope.launch {
            if (project != null && closing.isDirty) {
                try {
                    withContext(Dispatchers.IO) {
                        repository.writeText(project, closing.relativePath, closing.content)
                    }
                } catch (_: Exception) {
                    // Leave the existing saved copy in place if the write fails.
                }
            }
            openFiles = openFiles.filterNot { it.relativePath == relativePath }
            editedPaths = editedPaths - relativePath
            if (activePath == relativePath) {
                activePath = openFiles.lastOrNull()?.relativePath
            }
        }
    }

    fun updateEditorContent(relativePath: String, text: String) {
        if (openFiles.none { it.relativePath == relativePath }) return
        val unchanged = openFiles.firstOrNull { it.relativePath == relativePath }?.content == text
        if (unchanged) return
        openFiles = openFiles.map { file ->
            if (file.relativePath == relativePath) file.copy(content = text) else file
        }
    }

    /**
     * Signals that the editor buffer differs from what the ViewModel holds.
     * Only a path is sent, never the document, so typing stays cheap until the
     * student taps Save (or Run/leaves the app, which flush the buffer).
     */
    fun markEditorModified(relativePath: String) {
        if (relativePath !in editedPaths) {
            editedPaths = editedPaths + relativePath
        }
    }

    fun updateCursor(line: Int, column: Int) {
        cursorLine = line.coerceAtLeast(1)
        cursorColumn = column.coerceAtLeast(1)
    }

    fun saveCurrent() {
        val project = currentProject ?: return
        val active = activeFile ?: return
        viewModelScope.launch {
            try {
                val text = active.content
                withContext(Dispatchers.IO) {
                    repository.writeText(project, active.relativePath, text)
                }
                markSaved(active.relativePath, text)
                message("Saved ${active.name}.")
            } catch (error: Exception) {
                message(error.message ?: "Could not save the file.")
            }
        }
    }

    fun createFile(relativePath: String) {
        val project = currentProject ?: return
        if (relativePath.isBlank()) return
        viewModelScope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    repository.createFile(project, relativePath, "")
                }
                refreshFiles()
                openFile(file)
                message("Created ${file.name}.")
            } catch (error: Exception) {
                message(error.message ?: "Could not create the file.")
            }
        }
    }

    fun renameFile(file: ProjectFile, newRelativePath: String) {
        val project = currentProject ?: return
        viewModelScope.launch {
            try {
                val renamed = withContext(Dispatchers.IO) {
                    repository.renameFile(project, file, newRelativePath)
                }
                val opened = openFiles.firstOrNull { it.relativePath == file.relativePath }
                if (opened != null) {
                    openFiles = openFiles.map {
                        if (it.relativePath == file.relativePath) {
                            it.copy(relativePath = renamed.relativePath, name = renamed.name)
                        } else {
                            it
                        }
                    }
                    if (activePath == file.relativePath) activePath = renamed.relativePath
                    if (opened.isDirty) {
                        withContext(Dispatchers.IO) {
                            repository.writeText(project, renamed.relativePath, opened.content)
                        }
                        markSaved(renamed.relativePath, opened.content)
                    }
                }
                editedPaths = editedPaths - file.relativePath
                refreshFiles()
                message("Renamed to ${renamed.name}.")
            } catch (error: Exception) {
                message(error.message ?: "Could not rename the file.")
            }
        }
    }

    fun deleteFile(file: ProjectFile) {
        val project = currentProject ?: return
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { repository.deleteFile(project, file) }
                if (openFiles.any { it.relativePath == file.relativePath }) {
                    openFiles = openFiles.filterNot { it.relativePath == file.relativePath }
                    if (activePath == file.relativePath) {
                        activePath = openFiles.lastOrNull()?.relativePath
                    }
                }
                editedPaths = editedPaths - file.relativePath
                refreshFiles()
                message("Deleted ${file.name}.")
            } catch (error: Exception) {
                message(error.message ?: "Could not delete the file.")
            }
        }
    }

    // ------------------------------------------------------------------
    // Running Python

    fun run() {
        if (isRunning || busyMessage != null) return
        val project = currentProject ?: return
        val active = activeFile
        if (active == null) {
            message("Open a Python file to run.")
            return
        }
        if (!active.isPython) {
            message("Only .py files can be run.")
            return
        }
        viewModelScope.launch {
            try {
                persistDirty(project)
                resetRunUi()
                appendInfo("▶ Running ${active.name}\n")
                isRunning = true
                val exit = withContext(Dispatchers.IO) {
                    val module = Python.getInstance().getModule("pymob_runner")
                    val script = File(project.directory, active.relativePath)
                    module.callAttr(
                        "run_file",
                        script.absolutePath,
                        project.path,
                        repository.worldsDir.absolutePath,
                    ).toInt()
                }
                isRunning = false
                exitCode = exit
                if (exit == 0) {
                    appendInfo("Process finished with exit code 0\n")
                } else if (exit == 130) {
                    appendInfo("Stopped with exit code 130\n", ConsoleKind.STDERR)
                } else {
                    appendInfo("Process finished with exit code $exit\n", ConsoleKind.STDERR)
                }
            } catch (error: Throwable) {
                isRunning = false
                exitCode = 1
                appendInfo("PyMob could not start the Python runtime.\n", ConsoleKind.STDERR)
                appendInfo(error.stackTraceToString(), ConsoleKind.STDERR)
            }
        }
    }

    fun stop() {
        if (!isRunning) return
        appendInfo("\nRequesting stop…\n", ConsoleKind.INFO)
        dialogQueue.clear()
        activeDialog = null
        PythonBridge.cancelPendingDialogs()
        viewModelScope.launch(Dispatchers.IO) {
            try {
                Python.getInstance().getModule("pymob_runner").callAttr("stop")
            } catch (_: Throwable) {
                // The worker may have exited between the tap and this call.
            }
        }
    }

    fun clearConsole() {
        console = emptyList()
    }

    fun selectOutput(tab: OutputTab) {
        selectedOutput = tab
        outputManuallySelected = true
    }

    // ------------------------------------------------------------------
    // Dialogs

    fun completeDialog(result: BridgeDialogResult) {
        val request = activeDialog ?: return
        activeDialog = null
        PythonBridge.resolveDialog(request.id, result.toJson())
        presentNextDialog()
    }

    fun dismissImageViewer() {
        imageViewer = null
    }

    override fun onPythonOutput(text: String, isError: Boolean) {
        appendChunk(text, if (isError) ConsoleKind.STDERR else ConsoleKind.STDOUT)
    }

    override fun onPythonScene(json: String) {
        sceneChannel.trySend(json)
    }

    override fun onPythonClearScene() {
        sceneEpoch += 1
        scene = null
    }

    override fun onPythonImage(json: String) {
        try {
            val root = JSONObject(json)
            val data = root.optString("image", "")
            if (data.isNotEmpty()) {
                imageViewer = ImageViewerState(
                    title = root.optString("title", "Picture").ifBlank { "Picture" },
                    dataUrl = data,
                )
            }
        } catch (_: Exception) {
            // Ignore malformed image payloads.
        }
    }

    override fun onPythonDialog(requestId: Long, specJson: String) {
        val spec = try {
            BridgeDialogSpec.fromJson(specJson)
        } catch (_: Exception) {
            PythonBridge.resolveDialog(requestId, BridgeDialogResult.Cancelled.toJson())
            return
        }
        // The request id used by the bridge is what unblocks Python.
        val request = BridgeDialogRequest(requestId, spec)
        if (activeDialog == null) {
            activeDialog = request
        } else {
            dialogQueue.addLast(request)
        }
    }

    private fun presentNextDialog() {
        if (activeDialog != null) return
        activeDialog = dialogQueue.removeFirstOrNull()
    }

    // ------------------------------------------------------------------
    // Helpers

    private suspend fun activateProject(project: ProjectInfo) {
        val loaded = withContext(Dispatchers.IO) {
            val projectFiles = repository.listFiles(project)
            val projectDirectories = repository.listDirectories(project)
            val initial = projectFiles.firstOrNull { it.isPython }?.let { file ->
                repository.readText(project, file.relativePath)?.let { text -> file to text }
            }
            ProjectContent(projectFiles, projectDirectories, repository.worldNames(), initial)
        }
        repository.rememberProject(project)
        currentProject = project
        files = loaded.files
        directories = loaded.directories
        worlds = loaded.worlds
        openFiles = emptyList()
        activePath = null
        resetRunUi()
        loaded.initial?.let { (file, text) ->
            openFiles = listOf(OpenFile(file.relativePath, file.name, text, text))
            activePath = file.relativePath
        }
    }

    private suspend fun refreshProjects() {
        projects = withContext(Dispatchers.IO) { repository.listProjects() }
    }

    private suspend fun refreshFiles() {
        val project = currentProject ?: return
        val loaded = withContext(Dispatchers.IO) {
            repository.listFiles(project) to repository.listDirectories(project)
        }
        files = loaded.first
        directories = loaded.second
    }

    private suspend fun persistDirty(project: ProjectInfo) {
        val snapshot = openFiles.filter { it.isDirty }
        if (snapshot.isEmpty()) return
        withContext(Dispatchers.IO) {
            snapshot.forEach { file ->
                repository.writeText(project, file.relativePath, file.content)
            }
        }
        val saved = snapshot.associate { it.relativePath to it.content }
        openFiles = openFiles.map { file ->
            val content = saved[file.relativePath]
            if (content != null && content == file.content) {
                file.copy(savedContent = content)
            } else {
                file
            }
        }
        editedPaths = editedPaths - saved.keys
    }

    private fun markSaved(path: String, text: String) {
        openFiles = openFiles.map { file ->
            if (file.relativePath == path && file.content == text) {
                file.copy(savedContent = text)
            } else {
                file
            }
        }
        val current = openFiles.firstOrNull { it.relativePath == path }?.content
        if (current == text) {
            editedPaths = editedPaths - path
        }
    }

    private fun appendInfo(text: String, kind: ConsoleKind = ConsoleKind.INFO) {
        appendChunk(text, kind)
    }

    private fun appendChunk(text: String, kind: ConsoleKind) {
        if (text.isEmpty()) return
        val limited = if (text.length > 200_000) text.take(200_000) + "\n[output truncated]\n" else text
        val chunk = ConsoleChunk(nextConsoleId++, limited, kind)
        val next = console + chunk
        console = if (next.size > 6000) next.takeLast(6000) else next
    }

    private fun resetRunUi() {
        sceneEpoch += 1
        scene = null
        console = emptyList()
        exitCode = null
        isRunning = false
        selectedOutput = OutputTab.CONSOLE
        sceneAutoShown = false
        outputManuallySelected = false
        imageViewer = null
        editedPaths = emptySet()
    }

    private fun message(text: String) {
        messages.trySend(text)
    }

    fun flushSaves() {
        val project = currentProject ?: return
        viewModelScope.launch { persistDirty(project) }
    }

    override fun onCleared() {
        PythonBridge.clearListener(this)
        PythonBridge.cancelPendingDialogs()
        sceneChannel.close()
        val running = isRunning
        if (running) {
            Thread {
                try {
                    Python.getInstance().getModule("pymob_runner").callAttr("stop")
                } catch (_: Throwable) {
                    // The process is leaving; nothing else to do.
                }
            }.start()
        }
        super.onCleared()
    }

    private data class ProjectContent(
        val files: List<ProjectFile>,
        val directories: List<String>,
        val worlds: List<String>,
        val initial: Pair<ProjectFile, String>?,
    )

    private data class LoadedState(
        val projects: List<ProjectInfo>,
        val project: ProjectInfo?,
        val files: List<ProjectFile>,
        val directories: List<String>,
        val worlds: List<String>,
        val initial: Pair<ProjectFile, String>?,
    )
}
