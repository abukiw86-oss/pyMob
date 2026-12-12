package com.example.pyMob.ui.editor

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle
import com.example.pyMob.ui.theme.TokenBuiltin
import com.example.pyMob.ui.theme.TokenClass
import com.example.pyMob.ui.theme.TokenComment
import com.example.pyMob.ui.theme.TokenDecorator
import com.example.pyMob.ui.theme.TokenFunction
import com.example.pyMob.ui.theme.TokenKeyword
import com.example.pyMob.ui.theme.TokenNumber
import com.example.pyMob.ui.theme.TokenPlain
import com.example.pyMob.ui.theme.TokenString

class PythonHighlightTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        return TransformedText(highlightPython(text.text), OffsetMapping.Identity)
    }
}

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
    // The CS1 teaching library reads best when its public names are visible too.
    "Robot", "Robots", "load_world", "create_world", "Canvas", "Circle", "Ellipse",
    "Rectangle", "Square", "Polygon", "Path", "Point", "Text", "Layer", "Color",
    "Picture", "create_picture", "load_picture", "easygui",
)

private fun highlightPython(source: String): AnnotatedString {
    return buildAnnotatedString {
        var index = 0
        var expectName: String? = null
        while (index < source.length) {
            val char = source[index]
            when {
                char == '#' -> {
                    val end = source.indexOf('\n', index).let { if (it < 0) source.length else it }
                    withStyle(SpanStyle(color = TokenComment, fontStyle = FontStyle.Italic)) {
                        append(source.substring(index, end))
                    }
                    index = end
                }

                char == '"' || char == '\'' -> {
                    val triple = source.startsWith("$char$char$char", index)
                    val end = findStringEnd(source, index, char, triple)
                    withStyle(SpanStyle(color = TokenString)) {
                        append(source.substring(index, end))
                    }
                    index = end
                    expectName = null
                }

                char.isDigit() || (char == '.' && index + 1 < source.length && source[index + 1].isDigit()) -> {
                    val end = findNumberEnd(source, index)
                    withStyle(SpanStyle(color = TokenNumber)) {
                        append(source.substring(index, end))
                    }
                    index = end
                }

                char.isLetter() || char == '_' -> {
                    val end = findIdentifierEnd(source, index)
                    val word = source.substring(index, end)
                    val color = when {
                        expectName == "def" -> TokenFunction
                        expectName == "class" -> TokenClass
                        word in keywords -> TokenKeyword
                        word in builtins -> TokenBuiltin
                        else -> TokenPlain
                    }
                    val weight = if (word in keywords) FontWeight.Medium else FontWeight.Normal
                    withStyle(SpanStyle(color = color, fontWeight = weight)) {
                        append(word)
                    }
                    expectName = when (word) {
                        "def", "class" -> word
                        else -> null
                    }
                    index = end
                }

                char == '@' -> {
                    val end = if (index + 1 < source.length && (source[index + 1].isLetter() || source[index + 1] == '_')) {
                        findIdentifierEnd(source, index + 1)
                    } else {
                        index + 1
                    }
                    withStyle(SpanStyle(color = TokenDecorator)) {
                        append(source.substring(index, end))
                    }
                    index = end
                }

                char == '\n' -> {
                    append('\n')
                    index += 1
                    expectName = null
                }

                else -> {
                    append(char)
                    index += 1
                    if (!char.isWhitespace()) expectName = null
                }
            }
        }
    }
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
            if (source.startsWith("$quote$quote$quote", index)) {
                return index + 3
            }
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
