package com.abuki.pyMob.ui.editor

/**
 * A lightweight Python token scanner.
 *
 * The previous implementation highlighted the file through a Compose
 * [androidx.compose.ui.text.input.VisualTransformation], which rebuilt the
 * complete AnnotatedString on every keystroke and made 1500-line files freeze.
 * This scanner returns plain offsets once, on a background thread, and the
 * native editor applies lightweight colour spans to them.
 *
 * Files above [MAX_HIGHLIGHT_CHARS] are intentionally left unhighlighted:
 * a 2 MB script stays fully editable and scrolls smoothly, while ordinary CS1
 * files (a 1500-line assignment is usually 40-60 KB) keep full colouring.
 */
enum class TokenKind {
    KEYWORD,
    STRING,
    COMMENT,
    NUMBER,
    BUILTIN,
    FUNCTION,
    CLASS,
    DECORATOR,
}

data class HighlightSpan(
    val start: Int,
    val end: Int,
    val kind: TokenKind,
)

object PythonHighlighter {
    const val MAX_HIGHLIGHT_CHARS = 400_000

    private val keywords = setOf(
        "False", "None", "True", "and", "as", "assert", "async", "await", "break",
        "class", "continue", "def", "del", "elif", "else", "except", "finally", "for",
        "from", "global", "if", "import", "in", "is", "lambda", "nonlocal", "not",
        "or", "pass", "raise", "return", "try", "while", "with", "yield", "match", "case",
    )

    private val builtins = setOf(
        "abs", "all", "any", "bin", "bool", "chr", "dict", "dir", "enumerate", "eval",
        "exec", "filter", "float", "format", "getattr", "globals", "hasattr", "hash",
        "help", "hex", "id", "input", "int", "isinstance", "issubclass", "iter", "len",
        "list", "locals", "map", "max", "min", "next", "object", "oct", "open", "ord",
        "pow", "print", "range", "repr", "reversed", "round", "set", "setattr", "sorted",
        "str", "sum", "super", "tuple", "type", "vars", "zip", "Exception", "ValueError",
        "TypeError", "RuntimeError", "ImportError", "IndexError", "KeyError",
        // Public names from the bundled CS1 teaching libraries.
        "Robot", "Robots", "load_world", "create_world", "Canvas", "Circle", "Ellipse",
        "Rectangle", "Square", "Polygon", "Path", "Point", "Text", "Layer", "Color",
        "Picture", "create_picture", "load_picture", "easygui",
    )

    fun spans(source: String): List<HighlightSpan> {
        if (source.isEmpty() || source.length > MAX_HIGHLIGHT_CHARS) return emptyList()
        val result = ArrayList<HighlightSpan>(source.length / 12)
        var index = 0
        var expectName: String? = null

        fun emit(start: Int, end: Int, kind: TokenKind) {
            if (end > start) result += HighlightSpan(start, end, kind)
        }

        while (index < source.length) {
            val char = source[index]
            when {
                char == '#' -> {
                    val end = source.indexOf('\n', index).let { if (it < 0) source.length else it }
                    emit(index, end, TokenKind.COMMENT)
                    index = end
                }

                char == '"' || char == '\'' -> {
                    val triple = source.startsWith("$char$char$char", index)
                    val end = findStringEnd(source, index, char, triple)
                    emit(index, end, TokenKind.STRING)
                    index = end
                    expectName = null
                }

                char.isDigit() ||
                    (char == '.' && index + 1 < source.length && source[index + 1].isDigit()) -> {
                    val end = findNumberEnd(source, index)
                    emit(index, end, TokenKind.NUMBER)
                    index = end
                }

                char.isLetter() || char == '_' -> {
                    val end = findIdentifierEnd(source, index)
                    val word = source.substring(index, end)
                    val kind = when {
                        expectName == "def" -> TokenKind.FUNCTION
                        expectName == "class" -> TokenKind.CLASS
                        word in keywords -> TokenKind.KEYWORD
                        word in builtins -> TokenKind.BUILTIN
                        else -> null
                    }
                    if (kind != null) emit(index, end, kind)
                    expectName = when (word) {
                        "def", "class" -> word
                        else -> null
                    }
                    index = end
                }

                char == '@' -> {
                    val end = if (
                        index + 1 < source.length &&
                        (source[index + 1].isLetter() || source[index + 1] == '_')
                    ) {
                        findIdentifierEnd(source, index + 1)
                    } else {
                        index + 1
                    }
                    emit(index, end, TokenKind.DECORATOR)
                    index = end
                }

                char == '\n' -> {
                    index += 1
                    expectName = null
                }

                else -> {
                    index += 1
                    if (!char.isWhitespace()) expectName = null
                }
            }
        }
        return result
    }

    private fun findStringEnd(source: String, start: Int, quote: Char, triple: Boolean): Int {
        var index = start + if (triple) 3 else 1
        while (index < source.length) {
            val char = source[index]
            if (char == '\\') {
                index += 2
                continue
            }
            if (triple) {
                if (source.startsWith("$quote$quote$quote", index)) return index + 3
            } else if (char == quote) {
                return index + 1
            } else if (char == '\n') {
                return index
            }
            index += 1
        }
        return source.length
    }

    private fun findNumberEnd(source: String, start: Int): Int {
        var index = start
        if (source[index] == '0' && index + 1 < source.length) {
            val prefix = source[index + 1].lowercaseChar()
            if (prefix == 'x' || prefix == 'b' || prefix == 'o') {
                index += 2
                while (index < source.length && (source[index].isLetterOrDigit() || source[index] == '_')) {
                    index += 1
                }
                return index
            }
        }
        var seenDot = false
        while (index < source.length) {
            val char = source[index]
            when {
                char.isDigit() || char == '_' -> index += 1
                char == '.' && !seenDot -> {
                    seenDot = true
                    index += 1
                }
                char == 'e' || char == 'E' -> {
                    index += 1
                    if (index < source.length && (source[index] == '+' || source[index] == '-')) index += 1
                }
                else -> return index
            }
        }
        return index
    }

    private fun findIdentifierEnd(source: String, start: Int): Int {
        var index = start
        while (index < source.length && (source[index].isLetterOrDigit() || source[index] == '_')) {
            index += 1
        }
        return index
    }
}
