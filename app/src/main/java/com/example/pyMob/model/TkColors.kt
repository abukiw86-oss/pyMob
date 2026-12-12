package com.example.pyMob.model

import androidx.compose.ui.graphics.Color

/**
 * Tk colours can arrive as #RGB, #RRGGBB, #RRRGGGBBB or #RRRRGGGGBBBB.
 * cs1graphics uses the 12-digit form for every colour, so this conversion is
 * on the hot path for every scene snapshot.
 */
object TkColors {
    private val named: Map<String, Color> = mapOf(
        "white" to Color(0xFFFFFFFF),
        "black" to Color(0xFF000000),
        "red" to Color(0xFFFF0000),
        "green" to Color(0xFF00FF00),
        "blue" to Color(0xFF0000FF),
        "cyan" to Color(0xFF00FFFF),
        "aqua" to Color(0xFF00FFFF),
        "magenta" to Color(0xFFFF00FF),
        "fuchsia" to Color(0xFFFF00FF),
        "yellow" to Color(0xFFFFFF00),
        "gray" to Color(0xFFBEBEBE),
        "grey" to Color(0xFFBEBEBE),
        "light gray" to Color(0xFFD3D3D3),
        "light grey" to Color(0xFFD3D3D3),
        "dark gray" to Color(0xFFA9A9A9),
        "dark grey" to Color(0xFFA9A9A9),
        "orange" to Color(0xFFFFA500),
        "gold" to Color(0xFFFFD700),
        "purple" to Color(0xFFA020F0),
        "violet" to Color(0xFFEE82EE),
        "pink" to Color(0xFFFFC0CB),
        "brown" to Color(0xFFA52A2A),
        "navy" to Color(0xFF000080),
        "teal" to Color(0xFF008080),
        "olive" to Color(0xFF808000),
        "maroon" to Color(0xFF800000),
        "silver" to Color(0xFFC0C0C0),
        "lime" to Color(0xFF00FF00),
        "transparent" to Color.Transparent,
    )

    fun parse(value: String?): Color? {
        if (value == null) return null
        val text = value.trim()
        if (text.isEmpty()) return Color.Transparent
        if (text.startsWith("#")) return parseHex(text.substring(1))
        return named[text.lowercase()]
    }

    private fun parseHex(digits: String): Color? {
        if (digits.isEmpty() || digits.any { !it.isHexDigit() }) return null
        return when (digits.length) {
            3 -> {
                val r = digits[0].hexValue() * 17
                val g = digits[1].hexValue() * 17
                val b = digits[2].hexValue() * 17
                Color(0xFF000000L or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong())
            }
            6 -> Color(0xFF000000L or digits.toLong(16))
            8 -> Color(digits.toLong(16))
            9 -> {
                val r = digits.substring(0, 3).toInt(16) shr 4
                val g = digits.substring(3, 6).toInt(16) shr 4
                val b = digits.substring(6, 9).toInt(16) shr 4
                Color(0xFF000000L or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong())
            }
            12 -> {
                val r = digits.substring(0, 4).toInt(16) shr 8
                val g = digits.substring(4, 8).toInt(16) shr 8
                val b = digits.substring(8, 12).toInt(16) shr 8
                Color(0xFF000000L or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong())
            }
            else -> null
        }
    }

    private fun Char.isHexDigit(): Boolean =
        this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'

    private fun Char.hexValue(): Int = when (this) {
        in '0'..'9' -> this - '0'
        in 'a'..'f' -> this - 'a' + 10
        else -> this - 'A' + 10
    }
}
