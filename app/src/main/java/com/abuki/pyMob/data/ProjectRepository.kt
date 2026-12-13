package com.abuki.pyMob.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.documentfile.provider.DocumentFile
import com.abuki.pyMob.model.FileNode
import com.abuki.pyMob.model.ProjectFile
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream

data class ProjectInfo(
    val name: String,
    val directory: File,
) {
    val path: String get() = directory.absolutePath
}

data class ExternalFileOpen(
    val project: ProjectInfo,
    val file: ProjectFile,
    val text: String,
)

class ProjectRepository(private val context: Context) {
    private val projectsRoot = File(context.filesDir, "projects")
    val worldsDir = File(context.filesDir, "worlds")
    private val prefs = context.getSharedPreferences("pymob", Context.MODE_PRIVATE)

    fun ensureInitialized() {
        projectsRoot.mkdirs()
        worldsDir.mkdirs()
        extractBundledWorlds()
        if (listProjects().isEmpty()) {
            val welcome = createProjectDirectory("Welcome")
            Samples.welcome.forEach { (path, text) ->
                writeTextTo(welcome.directory, path, text)
            }
        }
    }

    fun listProjects(): List<ProjectInfo> {
        val directories = projectsRoot.listFiles { file -> file.isDirectory && !file.name.startsWith(".") }
            ?: return emptyList()
        return directories
            .sortedWith(compareByDescending<File> { it.lastModified() }.thenBy { it.name.lowercase() })
            .map { ProjectInfo(it.name, it) }
    }

    fun lastProjectName(): String? = prefs.getString(KEY_LAST_PROJECT, null)

    fun rememberProject(project: ProjectInfo) {
        prefs.edit().putString(KEY_LAST_PROJECT, project.name).apply()
    }

    fun createProject(name: String, files: Map<String, String> = Samples.blank): ProjectInfo {
        val project = createProjectDirectory(name)
        files.forEach { (path, text) -> writeTextTo(project.directory, path, text) }
        project.directory.setLastModified(System.currentTimeMillis())
        return project
    }

    fun deleteProject(project: ProjectInfo): Boolean {
        val ok = project.directory.deleteRecursively()
        if (ok && prefs.getString(KEY_LAST_PROJECT, null) == project.name) {
            prefs.edit().remove(KEY_LAST_PROJECT).apply()
        }
        return ok
    }

    fun listFiles(project: ProjectInfo): List<ProjectFile> {
        val root = project.directory
        if (!root.isDirectory) return emptyList()
        val files = ArrayList<ProjectFile>()
        root.walkTopDown()
            .onEnter { dir ->
                dir == root || !SKIPPED_DIRECTORIES.any { it.equals(dir.name, ignoreCase = true) }
            }
            .filter { it.isFile }
            .forEach { file ->
                val relative = file.relativeTo(root).invariantSeparatorsPath
                if (relative.isNotBlank()) {
                    files += ProjectFile(relativePath = relative, name = file.name)
                }
            }
        return files.sortedWith(
            compareBy<ProjectFile> { it.relativePath.count { char -> char == '/' } }
                .thenBy { it.relativePath.lowercase() }
        )
    }

    fun listDirectories(project: ProjectInfo): List<String> {
        val root = project.directory
        if (!root.isDirectory) return emptyList()
        val directories = ArrayList<String>()
        root.walkTopDown()
            .onEnter { dir ->
                dir == root || !SKIPPED_DIRECTORIES.any { it.equals(dir.name, ignoreCase = true) }
            }
            .filter { it.isDirectory && it != root }
            .forEach { dir ->
                val relative = dir.relativeTo(root).invariantSeparatorsPath
                if (relative.isNotBlank()) {
                    directories += relative
                }
            }
        return directories.sortedWith(compareBy(String::lowercase))
    }

    fun buildFileTree(
        files: List<ProjectFile>,
        directories: List<String> = emptyList(),
    ): List<FileNode> {
        val root = MutableNode("", "", true)
        // Empty folders still have to appear in the tree so a student can
        // select one and create a file inside it.
        for (directory in directories) {
            val parts = directory.split('/')
            var current = root
            for (index in parts.indices) {
                val relative = parts.subList(0, index + 1).joinToString("/")
                current = current.children.getOrPut(relative) {
                    MutableNode(parts[index], relative, true)
                }
            }
        }
        for (file in files) {
            val parts = file.relativePath.split('/')
            var current = root
            for (index in parts.indices) {
                val isDirectory = index < parts.lastIndex
                val relative = parts.subList(0, index + 1).joinToString("/")
                current = current.children.getOrPut(relative) {
                    MutableNode(parts[index], relative, isDirectory)
                }
            }
        }
        return root.toImmutable().children
    }

    fun readText(project: ProjectInfo, relativePath: String): String? {
        val file = resolveSafe(project, relativePath)
        if (!file.isFile || file.length() > MAX_TEXT_BYTES) return null
        if (isProbablyBinary(file)) return null
        return try {
            file.readText(Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    fun writeText(project: ProjectInfo, relativePath: String, text: String) {
        writeTextTo(project.directory, relativePath, text)
    }

    fun createFile(project: ProjectInfo, relativePath: String, initialText: String): ProjectFile {
        val cleaned = cleanRelativePath(relativePath)
        require(cleaned.isNotBlank()) { "Enter a file name." }
        val file = resolveSafe(project, cleaned)
        require(!file.exists()) { "A file with that name already exists." }
        file.parentFile?.mkdirs()
        if (!file.createNewFile()) throw IOException("Could not create the file.")
        if (initialText.isNotEmpty()) file.writeText(initialText, Charsets.UTF_8)
        return ProjectFile(cleaned, file.name)
    }

    fun renameFile(project: ProjectInfo, file: ProjectFile, newRelativePath: String): ProjectFile {
        val cleaned = cleanRelativePath(newRelativePath)
        require(cleaned.isNotBlank()) { "Enter a new name." }
        val source = resolveSafe(project, file.relativePath)
        val target = resolveSafe(project, cleaned)
        require(source.isFile) { "The file no longer exists." }
        require(!target.exists()) { "A file with that name already exists." }
        target.parentFile?.mkdirs()
        if (!source.renameTo(target)) throw IOException("Could not rename the file.")
        return ProjectFile(cleaned, target.name)
    }

    fun deleteFile(project: ProjectInfo, file: ProjectFile) {
        val target = resolveSafe(project, file.relativePath)
        if (target.isFile) {
            target.delete()
        }
    }

    fun importProject(uri: Uri, suggestedName: String?): ProjectInfo {
        val document = DocumentFile.fromTreeUri(context, uri)
            ?: throw IOException("That folder could not be opened.")
        val project = createProjectDirectory(sanitizeName(suggestedName ?: document.name ?: "Imported Project"))
        val stats = CopyStats()
        try {
            copyDocument(document, project.directory, stats, depth = 0)
            if (stats.files == 0) {
                throw IOException("The selected folder did not contain any files.")
            }
            project.directory.setLastModified(System.currentTimeMillis())
            return project
        } catch (error: Throwable) {
            project.directory.deleteRecursively()
            throw error
        }
    }

    fun exportProject(project: ProjectInfo, treeUri: Uri): String {
        val tree = DocumentFile.fromTreeUri(context, treeUri)
            ?: throw IOException("That folder could not be opened.")
        var candidate = sanitizeName(project.name)
        var destination = tree.createDirectory(candidate)
        var suffix = 2
        while (destination == null) {
            candidate = "${sanitizeName(project.name)} ($suffix)"
            destination = tree.createDirectory(candidate)
            suffix += 1
        }
        copyTreeToDocument(project.directory, destination)
        return destination.name ?: candidate
    }

    fun worldNames(): List<String> {
        return worldsDir.listFiles { file -> file.isFile && file.extension.equals("wld", true) }
            ?.map { it.name }
            ?.sortedBy { it.lowercase() }
            ?: emptyList()
    }

    fun copyWorld(project: ProjectInfo, worldName: String): ProjectFile {
        val source = File(worldsDir, worldName)
        require(source.isFile && source.parentFile?.canonicalFile == worldsDir.canonicalFile) {
            "That world is not available."
        }
        val target = File(project.directory, "worlds/$worldName")
        target.parentFile?.mkdirs()
        source.copyTo(target, overwrite = true)
        return ProjectFile("worlds/$worldName", worldName)
    }

    /**
     * Copies a `.py` file opened from a file manager or another app into a
     * dedicated local project. Android gives us a one-shot read grant for the
     * content URI, so the bytes are copied immediately and the student keeps
     * editing a normal project file afterwards.
     */
    fun importExternalFile(uri: Uri): ExternalFileOpen {
        val displayName = queryDisplayName(uri) ?: "opened.py"
        val text = readExternalText(uri)
        val project = listProjects().firstOrNull { it.name == EXTERNAL_PROJECT_NAME }
            ?: createProjectDirectory(EXTERNAL_PROJECT_NAME)
        val fileName = uniqueFileName(project.directory, sanitizeFileName(displayName))
        val target = File(project.directory, fileName)
        target.writeText(text, Charsets.UTF_8)
        project.directory.setLastModified(System.currentTimeMillis())
        return ExternalFileOpen(project, ProjectFile(fileName, target.name), text)
    }

    private fun queryDisplayName(uri: Uri): String? {
        if (uri.scheme == "file") return uri.lastPathSegment
        return try {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) cursor.getString(index) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun readExternalText(uri: Uri): String {
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IOException("That file could not be opened.")
        stream.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > MAX_TEXT_BYTES) {
                    throw IOException("That file is larger than the 2 MB editor limit.")
                }
                output.write(buffer, 0, read)
            }
            val bytes = output.toByteArray()
            if (bytes.any { it == 0.toByte() }) {
                throw IOException("That file is not a text file.")
            }
            return bytes.toString(Charsets.UTF_8)
        }
    }

    private fun sanitizeFileName(raw: String): String {
        val cleaned = raw.trim()
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace(Regex("[\\\\/:*?\"<>|]"), "-")
            .trim('.', ' ')
            .ifBlank { "opened.py" }
        val withExtension = if (cleaned.contains('.')) cleaned else "$cleaned.py"
        return withExtension.take(96)
    }

    private fun uniqueFileName(root: File, name: String): String {
        if (!File(root, name).exists()) return name
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val extension = if (dot > 0) name.substring(dot) else ""
        var suffix = 2
        while (true) {
            val candidate = "$base $suffix$extension"
            if (!File(root, candidate).exists()) return candidate
            suffix += 1
        }
    }

    private fun extractBundledWorlds() {
        val names = try {
            context.assets.list("worlds") ?: emptyArray()
        } catch (_: IOException) {
            emptyArray()
        }
        for (name in names) {
            if (!name.endsWith(".wld", ignoreCase = true)) continue
            val destination = File(worldsDir, name)
            try {
                context.assets.open("worlds/$name").use { input ->
                    val shouldCopy = !destination.isFile || destination.length() != input.available().toLong()
                    if (shouldCopy) {
                        destination.outputStream().use { output -> input.copyTo(output) }
                    }
                }
            } catch (_: IOException) {
                // A missing world must not prevent the editor from opening.
            }
        }
    }

    private fun createProjectDirectory(rawName: String): ProjectInfo {
        projectsRoot.mkdirs()
        val base = sanitizeName(rawName)
        var name = base
        var suffix = 2
        while (File(projectsRoot, name).exists()) {
            name = "$base $suffix"
            suffix += 1
        }
        val directory = File(projectsRoot, name)
        if (!directory.mkdirs() && !directory.isDirectory) {
            throw IOException("Could not create the project folder.")
        }
        return ProjectInfo(name, directory)
    }

    private fun writeTextTo(root: File, relativePath: String, text: String) {
        val file = resolveSafe(root, cleanRelativePath(relativePath))
        file.parentFile?.mkdirs()
        file.writeText(text, Charsets.UTF_8)
    }

    private fun resolveSafe(project: ProjectInfo, relativePath: String): File =
        resolveSafe(project.directory, relativePath)

    private fun resolveSafe(root: File, relativePath: String): File {
        val canonicalRoot = root.canonicalFile
        val target = File(canonicalRoot, cleanRelativePath(relativePath)).canonicalFile
        if (target != canonicalRoot && !target.path.startsWith(canonicalRoot.path + File.separator)) {
            throw SecurityException("That path leaves the project folder.")
        }
        return target
    }

    private fun cleanRelativePath(path: String): String {
        val normalized = path.replace('\\', '/').trim().trimStart('/')
        if (normalized.isEmpty()) return ""
        val parts = normalized.split('/').filter { it.isNotEmpty() }
        require(parts.none { it == "." || it == ".." }) { "That path is not allowed." }
        require(parts.none { it == "__pycache__" }) { "That folder is managed by Python." }
        return parts.joinToString("/")
    }

    private fun sanitizeName(raw: String): String {
        val cleaned = raw.trim()
            .replace(Regex("[\\\\/:*?\"<>|]"), "-")
            .replace(Regex("\\s+"), " ")
            .trim('.', ' ')
        return cleaned.ifBlank { "Project" }.take(64)
    }

    private fun isProbablyBinary(file: File): Boolean {
        if (file.extension.lowercase() in BINARY_EXTENSIONS) return true
        return try {
            file.inputStream().use { stream ->
                val buffer = ByteArray(4096)
                val count = stream.read(buffer)
                count > 0 && buffer.copyOf(count).any { it == 0.toByte() }
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun copyDocument(
        document: DocumentFile,
        destination: File,
        stats: CopyStats,
        depth: Int,
    ) {
        if (depth > MAX_DEPTH) return
        if (document.isDirectory) {
            if (!destination.exists() && !destination.mkdirs()) {
                throw IOException("Could not create ${destination.name}.")
            }
            for (child in document.listFiles()) {
                val name = child.name ?: continue
                if (name.startsWith(".")) continue
                if (child.isDirectory && SKIPPED_DIRECTORIES.any { it.equals(name, ignoreCase = true) }) {
                    continue
                }
                val safeName = name.replace('/', '-').replace('\\', '-')
                copyDocument(child, File(destination, safeName), stats, depth + 1)
            }
            return
        }
        if (!document.isFile) return
        stats.files += 1
        if (stats.files > MAX_IMPORTED_FILES) {
            throw IOException("This folder has too many files to import.")
        }
        val length = document.length()
        if (length > MAX_IMPORTED_FILE_BYTES) {
            throw IOException("${document.name ?: "A file"} is too large to import.")
        }
        stats.bytes += length
        if (stats.bytes > MAX_IMPORTED_TOTAL_BYTES) {
            throw IOException("This folder is too large to import (limit 80 MB).")
        }
        val input = context.contentResolver.openInputStream(document.uri)
            ?: throw IOException("Could not read ${document.name ?: "a file"}.")
        input.use { source ->
            destination.parentFile?.mkdirs()
            destination.outputStream().use { target -> source.copyTo(target) }
        }
    }

    private fun copyTreeToDocument(source: File, destination: DocumentFile) {
        val children = source.listFiles() ?: return
        for (child in children.sortedBy { it.name.lowercase() }) {
            if (child.name.startsWith(".")) continue
            if (child.isDirectory) {
                if (SKIPPED_DIRECTORIES.any { it.equals(child.name, ignoreCase = true) }) continue
                val subdirectory = destination.createDirectory(child.name) ?: continue
                copyTreeToDocument(child, subdirectory)
            } else if (child.isFile) {
                val mime = mimeTypeFor(child) ?: "application/octet-stream"
                val document = destination.createFile(mime, child.name) ?: continue
                try {
                    openOutput(document, child)?.use { output ->
                        child.inputStream().use { input -> input.copyTo(output) }
                    }
                } catch (_: IOException) {
                    // Keep exporting the rest of the project.
                }
            }
        }
    }

    private fun openOutput(document: DocumentFile, source: File) =
        try {
            context.contentResolver.openOutputStream(document.uri)
        } catch (_: Exception) {
            null
        }

    private fun mimeTypeFor(file: File): String? {
        val extension = file.extension.lowercase()
        return when (extension) {
            "py", "pyw" -> "text/x-python"
            "wld", "txt", "md", "csv" -> "text/plain"
            "json" -> "application/json"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
        }
    }

    private class MutableNode(
        val name: String,
        val relativePath: String,
        val isDirectory: Boolean,
    ) {
        val children = LinkedHashMap<String, MutableNode>()

        fun toImmutable(): FileNode {
            val sorted = children.values
                .sortedWith(compareByDescending<MutableNode> { it.isDirectory }.thenBy { it.name.lowercase() })
                .map { it.toImmutable() }
            return FileNode(name, relativePath, isDirectory, sorted)
        }
    }

    private class CopyStats {
        var files = 0
        var bytes = 0L
    }

    companion object {
        private const val KEY_LAST_PROJECT = "last_project"
        private const val EXTERNAL_PROJECT_NAME = "Opened Files"
        private const val MAX_TEXT_BYTES = 2L * 1024 * 1024
        private const val MAX_IMPORTED_FILES = 3000
        private const val MAX_IMPORTED_FILE_BYTES = 20L * 1024 * 1024
        private const val MAX_IMPORTED_TOTAL_BYTES = 80L * 1024 * 1024
        private const val MAX_DEPTH = 24
        private val SKIPPED_DIRECTORIES = setOf(
            ".git", ".idea", ".gradle", "__pycache__", "build", "venv", ".venv", "node_modules"
        )
        private val BINARY_EXTENSIONS = setOf(
            "png", "jpg", "jpeg", "gif", "bmp", "webp", "ico", "pdf", "zip", "gz", "jar",
            "pyc", "so", "dll", "exe", "ttf", "otf", "woff", "woff2", "mp3", "mp4", "wav",
        )
    }
}

private object Samples {
    val blank = mapOf(
        "main.py" to """
            # Welcome to PyMob.
            # Write your first program below, then tap Run.
            print("Hello, PyMob!")
        """.trimIndent() + "\n",
    )

    val welcome = mapOf(
        "hello.py" to """
            # Welcome to PyMob, a local Python studio for CS1.
            # Tap Run to execute this file, then edit it and run again.

            for name in ["CS1", "robot", "PyMob"]:
                print("Hello,", name + "!")

            print("The square of 12 is", 12 * 12)
            print("Python is running on this device.")
        """.trimIndent() + "\n",
        "robot.py" to """
            from cs1robots import *

            # The complete teaching world library is bundled with PyMob.
            # Bare world names are found automatically.
            load_world("harvest1.wld")

            hubo = Robot(beepers=0, avenue=1, street=1)
            hubo.set_trace("blue")
            hubo.set_pause(0.12)

            for _ in range(6):
                hubo.move()
                hubo.pick_beeper()

            print("Beepers collected:", hubo.carries_beepers())
            print("Robot position:", hubo.get_pos())
        """.trimIndent() + "\n",
        "graphics.py" to """
            from cs1graphics import *

            canvas = Canvas(420, 300, (11, 18, 32), "Blueprint")

            for i in range(7):
                x = 45 + i * 55
                y = 160 + (i % 2) * 35
                circle = Circle(16, Point(x, y))
                circle.setFillColor((255, 180, 84))
                circle.setBorderColor((215, 226, 240))
                canvas.add(circle)

            label = Text("PyMob", 30, Point(210, 55))
            label.setFontColor((215, 226, 240))
            canvas.add(label)

            caption = Text("a local Python studio for CS1", 13, Point(210, 90))
            caption.setFontColor((127, 148, 173))
            canvas.add(caption)

            path = Path([
                Point(45, 160), Point(100, 195), Point(155, 160),
                Point(210, 195), Point(265, 160), Point(320, 195),
                Point(375, 160),
            ])
            path.setBorderColor((79, 209, 161))
            path.setBorderWidth(3)
            canvas.add(path)

            print("Draw with cs1graphics, then look at the World tab.")
        """.trimIndent() + "\n",
        "media.py" to """
            from cs1media import *

            width, height = 240, 160
            picture = create_picture(width, height, (11, 18, 32))

            for x in range(width):
                for y in range(height):
                    picture.set(x, y, (x, y, 160 - y // 3))

            picture.set_title("PyMob gradient")
            print("Opening the picture viewer...")
            picture.show()
            print("Picture closed.")
        """.trimIndent() + "\n",
        "dialogs.py" to """
            import easygui

            name = easygui.enterbox("What is your name?", "Hello", "Ada")
            if name:
                easygui.msgbox("Nice to meet you, " + name + "!", "PyMob")
            else:
                print("The dialog was cancelled.")
        """.trimIndent() + "\n",
    )
}
