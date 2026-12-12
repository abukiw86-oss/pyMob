package com.example.pyMob.ui.scene

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.pyMob.model.Scene
import com.example.pyMob.model.SceneItem
import com.example.pyMob.model.ShapeKind
import com.example.pyMob.ui.theme.BlueprintGrid
import com.example.pyMob.ui.theme.BlueprintLine
import com.example.pyMob.ui.theme.BlueprintVoid
import com.example.pyMob.ui.theme.PlexSans
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun SceneCanvas(
    scene: Scene,
    modifier: Modifier = Modifier,
) {
    val images = remember(scene) {
        scene.items.map { item ->
            if (item is SceneItem.Image) DataUrlImages.decode(item.dataUrl) else null
        }
    }
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    Box(modifier = modifier) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(BlueprintVoid)
            drawBlueprintGrid()

            val padding = 22.dp.toPx()
            val availableWidth = (size.width - padding * 2).coerceAtLeast(1f)
            val availableHeight = (size.height - padding * 2).coerceAtLeast(1f)
            val scale = min(availableWidth / scene.width, availableHeight / scene.height)
            val origin = Offset(
                x = (size.width - scene.width * scale) / 2f,
                y = (size.height - scene.height * scale) / 2f,
            )
            val sceneSize = Size(scene.width * scale, scene.height * scale)

            drawRect(
                color = BlueprintLine,
                topLeft = origin - Offset(1f, 1f),
                size = Size(sceneSize.width + 2f, sceneSize.height + 2f),
            )
            drawRect(scene.background, topLeft = origin, size = sceneSize)

            withTransform({
                translate(origin.x, origin.y)
                scale(scale, scale, pivot = Offset.Zero)
            }) {
                scene.items.forEachIndexed { index, item ->
                    when (item) {
                        is SceneItem.Shape -> drawSceneShape(item)
                        is SceneItem.Image -> {
                            val bitmap = images.getOrNull(index) ?: return@forEachIndexed
                            val (hx, vy) = anchorFactors(item.anchor)
                            // This block is inside the scene scale transform, so
                            // the image is positioned in unscaled scene units.
                            val width = item.width.toFloat()
                            val height = item.height.toFloat()
                            val x = item.x - hx * width
                            val y = item.y - vy * height
                            drawImage(
                                image = bitmap,
                                dstOffset = IntOffset(x.roundToInt(), y.roundToInt()),
                                dstSize = IntSize(
                                    width.roundToInt().coerceAtLeast(1),
                                    height.roundToInt().coerceAtLeast(1),
                                ),
                                filterQuality = FilterQuality.Low,
                            )
                        }
                        is SceneItem.Text -> Unit
                    }
                }
            }

            scene.items.forEach { item ->
                if (item is SceneItem.Text) {
                    val fontSizePx = (item.fontSize * scale).coerceAtLeast(1f)
                    val layout = textMeasurer.measure(
                        text = AnnotatedString(item.text),
                        style = TextStyle(
                            color = item.fill,
                            fontFamily = PlexSans,
                            fontSize = with(density) { fontSizePx.toSp() },
                        ),
                    )
                    val (hx, vy) = anchorFactors(item.anchor)
                    val x = origin.x + item.x * scale - layout.size.width * hx
                    val y = origin.y + item.y * scale - layout.size.height * vy
                    drawText(layout, topLeft = Offset(x, y))
                }
            }

            drawRect(
                color = BlueprintLine,
                topLeft = origin,
                size = sceneSize,
                style = Stroke(width = 1.dp.toPx()),
            )
            drawCornerMarks(origin, sceneSize)
        }
    }
}

private fun DrawScope.drawBlueprintGrid() {
    val step = 28.dp.toPx()
    var x = 0f
    while (x < size.width) {
        drawLine(BlueprintGrid, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
        x += step
    }
    var y = 0f
    while (y < size.height) {
        drawLine(BlueprintGrid, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        y += step
    }
}

private fun DrawScope.drawCornerMarks(origin: Offset, sceneSize: Size) {
    val length = 12.dp.toPx()
    val color = BlueprintLine
    val stroke = 1.5.dp.toPx()
    val left = origin.x
    val top = origin.y
    val right = origin.x + sceneSize.width
    val bottom = origin.y + sceneSize.height
    drawLine(color, Offset(left - 4f, top), Offset(left + length, top), stroke)
    drawLine(color, Offset(left, top - 4f), Offset(left, top + length), stroke)
    drawLine(color, Offset(right - length, top), Offset(right + 4f, top), stroke)
    drawLine(color, Offset(right, top - 4f), Offset(right, top + length), stroke)
    drawLine(color, Offset(left - 4f, bottom), Offset(left + length, bottom), stroke)
    drawLine(color, Offset(left, bottom - length), Offset(left, bottom + 4f), stroke)
    drawLine(color, Offset(right - length, bottom), Offset(right + 4f, bottom), stroke)
    drawLine(color, Offset(right, bottom - length), Offset(right, bottom + 4f), stroke)
}

private fun DrawScope.drawSceneShape(item: SceneItem.Shape) {
    val path = when (item.kind) {
        ShapeKind.RECTANGLE -> rectanglePath(item.coords)
        ShapeKind.OVAL -> ovalPath(item.coords)
        ShapeKind.LINE -> polylinePath(item.coords, item.smooth, closed = false)
        ShapeKind.POLYGON -> polylinePath(item.coords, item.smooth, closed = true)
    } ?: return

    val fill = item.fill
    if (item.kind != ShapeKind.LINE && fill != null && fill.alpha > 0f) {
        drawPath(path, fill)
    }
    val strokeColor = when {
        item.kind == ShapeKind.LINE -> item.outline?.takeIf { it.alpha > 0f } ?: item.fill
        else -> item.outline
    }
    if (strokeColor != null && strokeColor.alpha > 0f && item.strokeWidth > 0f) {
        drawPath(
            path = path,
            color = strokeColor,
            style = Stroke(
                width = max(item.strokeWidth, 0.5f),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

private fun rectanglePath(coords: List<Float>): Path? {
    if (coords.size < 4) return null
    val left = min(coords[0], coords[2])
    val top = min(coords[1], coords[3])
    val right = max(coords[0], coords[2])
    val bottom = max(coords[1], coords[3])
    return Path().apply { addRect(Rect(left, top, right, bottom)) }
}

private fun ovalPath(coords: List<Float>): Path? {
    if (coords.size < 4) return null
    val left = min(coords[0], coords[2])
    val top = min(coords[1], coords[3])
    val right = max(coords[0], coords[2])
    val bottom = max(coords[1], coords[3])
    return Path().apply { addOval(Rect(left, top, right, bottom)) }
}

private fun polylinePath(coords: List<Float>, smooth: Boolean, closed: Boolean): Path? {
    val points = ArrayList<Offset>(coords.size / 2)
    var index = 0
    while (index + 1 < coords.size) {
        points += Offset(coords[index], coords[index + 1])
        index += 2
    }
    if (points.isEmpty()) return null
    val path = Path()
    if (points.size == 1) {
        path.moveTo(points[0].x, points[0].y)
        return path
    }
    if (!smooth) {
        path.moveTo(points[0].x, points[0].y)
        for (i in 1 until points.size) path.lineTo(points[i].x, points[i].y)
        if (closed) path.close()
        return path
    }
    path.moveTo(points[0].x, points[0].y)
    val count = points.size
    val segmentCount = if (closed) count else count - 1
    for (i in 0 until segmentCount) {
        val p0 = points[if (closed) (i - 1 + count) % count else (i - 1).coerceAtLeast(0)]
        val p1 = points[i]
        val p2 = points[(i + 1) % count]
        val p3 = if (closed) points[(i + 2) % count] else points[(i + 2).coerceAtMost(count - 1)]
        val c1 = Offset(
            p1.x + (p2.x - p0.x) / 6f,
            p1.y + (p2.y - p0.y) / 6f,
        )
        val c2 = Offset(
            p2.x - (p3.x - p1.x) / 6f,
            p2.y - (p3.y - p1.y) / 6f,
        )
        path.cubicTo(c1.x, c1.y, c2.x, c2.y, p2.x, p2.y)
    }
    if (closed) path.close()
    return path
}

private fun anchorFactors(anchor: String): Pair<Float, Float> = when (anchor.lowercase()) {
    "n" -> 0.5f to 0f
    "ne" -> 1f to 0f
    "e" -> 1f to 0.5f
    "se" -> 1f to 1f
    "s" -> 0.5f to 1f
    "sw" -> 0f to 1f
    "w" -> 0f to 0.5f
    "nw" -> 0f to 0f
    else -> 0.5f to 0.5f
}
