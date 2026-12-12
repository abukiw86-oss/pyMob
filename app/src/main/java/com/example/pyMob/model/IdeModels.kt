package com.example.pyMob.model

enum class ConsoleKind {
    INFO,
    STDOUT,
    STDERR,
}

data class ConsoleChunk(
    val id: Long,
    val text: String,
    val kind: ConsoleKind,
)

enum class OutputTab {
    CONSOLE,
    WORLD,
}

data class OpenFile(
    val relativePath: String,
    val name: String,
    val content: String,
    val savedContent: String,
) {
    val isDirty: Boolean get() = content != savedContent

    val extension: String
        get() = name.substringAfterLast('.', "").lowercase()

    val isPython: Boolean get() = extension == "py" || extension == "pyw"
}

data class ProjectFile(
    val relativePath: String,
    val name: String,
) {
    val extension: String
        get() = name.substringAfterLast('.', "").lowercase()

    val isPython: Boolean get() = extension == "py" || extension == "pyw"
}

data class FileNode(
    val name: String,
    val relativePath: String,
    val isDirectory: Boolean,
    val children: List<FileNode> = emptyList(),
)
