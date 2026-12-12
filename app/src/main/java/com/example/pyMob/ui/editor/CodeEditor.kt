package com.example.pyMob.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pyMob.ui.theme.Amber
import com.example.pyMob.ui.theme.BlueprintBackground
import com.example.pyMob.ui.theme.InkFaint
import com.example.pyMob.ui.theme.PlexMono
import com.example.pyMob.ui.theme.TokenPlain
import kotlin.math.roundToInt

@Composable
fun CodeEditor(
    path: String,
    initialText: String,
    onTextChange: (String) -> Unit,
    onCursorChange: (line: Int, column: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var field by remember(path) {
        mutableStateOf(TextFieldValue(initialText, TextRange(initialText.length)))
    }
    LaunchedEffect(initialText) {
        if (initialText != field.text) {
            field = TextFieldValue(initialText, TextRange(initialText.length))
        }
    }

    val style = remember {
        TextStyle(
            fontFamily = PlexMono,
            fontSize = 13.sp,
            lineHeight = 21.sp,
            color = TokenPlain,
        )
    }
    val highlight = remember { PythonHighlightTransformation() }
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val lineHeightPx = with(density) { 21.sp.toPx() }
    val charWidthPx = remember(style) {
        textMeasurer.measure("0000", style).size.width / 4f
    }
    val lineNumbers = remember(field.text) {
        val count = field.text.count { it == '\n' } + 1
        (1..count).joinToString("\n")
    }
    val lineCount = remember(field.text) { field.text.count { it == '\n' } + 1 }
    val gutterWidth = with(density) {
        (charWidthPx * lineCount.toString().length + 30.dp.toPx()).toDp()
    }
    val maxLineLength = remember(field.text) {
        field.text.lineSequence().maxOfOrNull { it.length } ?: 0
    }
    val contentWidth = with(density) {
        (charWidthPx * maxLineLength.coerceAtLeast(20) + 28.dp.toPx()).toDp()
    }

    LaunchedEffect(field.selection.start, field.text) {
        val start = field.selection.start.coerceIn(0, field.text.length)
        val line = field.text.take(start).count { it == '\n' }
        val lineStart = field.text.lastIndexOf('\n', (start - 1).coerceAtLeast(0)).let {
            if (it < 0) 0 else it + 1
        }
        onCursorChange(line + 1, start - lineStart + 1)
    }

    BoxWithConstraints(
        modifier = modifier.background(BlueprintBackground),
    ) {
        val viewportHeight = constraints.maxHeight.toFloat()
        val availableTextWidth = maxWidth - gutterWidth
        val textWidth = maxOf(contentWidth, availableTextWidth)
        val verticalScroll = rememberScrollState()
        val horizontalScroll = rememberScrollState()

        LaunchedEffect(field.selection.start) {
            val start = field.selection.start.coerceIn(0, field.text.length)
            val line = field.text.take(start).count { it == '\n' }
            val y = line * lineHeightPx
            if (y < verticalScroll.value || y + lineHeightPx > verticalScroll.value + viewportHeight) {
                val target = (y - viewportHeight / 2f).roundToInt()
                    .coerceIn(0, verticalScroll.maxValue.coerceAtLeast(0))
                verticalScroll.animateScrollTo(target)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = maxHeight)
                .verticalScroll(verticalScroll),
        ) {
            Text(
                text = lineNumbers,
                style = style.copy(
                    color = InkFaint,
                    textAlign = TextAlign.End,
                    lineHeight = 21.sp,
                ),
                modifier = Modifier
                    .width(gutterWidth)
                    .padding(start = 6.dp, end = 10.dp, top = 12.dp, bottom = 24.dp),
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(horizontalScroll),
            ) {
                BasicTextField(
                    value = field,
                    onValueChange = { next ->
                        val adjusted = autoIndent(field, next)
                        field = adjusted
                        onTextChange(adjusted.text)
                    },
                    modifier = Modifier
                        .padding(start = 8.dp, end = 24.dp, top = 12.dp, bottom = 24.dp)
                        .width(textWidth),
                    textStyle = style,
                    cursorBrush = SolidColor(Amber),
                    visualTransformation = highlight,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Ascii,
                        capitalization = KeyboardCapitalization.None,
                    ),
                    decorationBox = { inner ->
                        Box {
                            if (field.text.isEmpty()) {
                                Text(
                                    text = "# Write your Python here…",
                                    style = style.copy(color = InkFaint),
                                )
                            }
                            inner()
                        }
                    },
                )
            }
        }
    }
}

private fun autoIndent(old: TextFieldValue, new: TextFieldValue): TextFieldValue {
    if (!new.selection.collapsed || new.text.length != old.text.length + 1) return new
    val position = new.selection.start
    if (position <= 0 || new.text[position - 1] != '\n') return new
    val previousLineStart = new.text.lastIndexOf('\n', (position - 2).coerceAtLeast(0))
        .let { if (it < 0) 0 else it + 1 }
    if (previousLineStart >= position - 1) return new
    val previousLine = new.text.substring(previousLineStart, position - 1)
    val indent = previousLine.takeWhile { it == ' ' || it == '\t' }
    if (indent.isEmpty()) return new
    val updated = buildString(new.text.length + indent.length) {
        append(new.text, 0, position)
        append(indent)
        append(new.text, position, new.text.length)
    }
    return TextFieldValue(updated, TextRange(position + indent.length))
}
