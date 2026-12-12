package com.example.pyMob.model

import androidx.compose.ui.graphics.Color
import com.example.pyMob.ui.theme.BlueprintBackground

data class SceneSnapshot(
    val scenes: List<Scene>,
)

data class Scene(
    val title: String,
    val width: Float,
    val height: Float,
    val background: Color,
    val items: List<SceneItem>,
)

enum class ShapeKind {
    POLYGON,
    LINE,
    RECTANGLE,
    OVAL,
}

sealed interface SceneItem {
    data class Shape(
        val kind: ShapeKind,
        val coords: List<Float>,
        val fill: Color?,
        val outline: Color?,
        val strokeWidth: Float,
        val smooth: Boolean,
        val arrow: String?,
    ) : SceneItem

    data class Text(
        val x: Float,
        val y: Float,
        val text: String,
        val fill: Color,
        val fontSize: Float,
        val anchor: String,
        val justify: String,
    ) : SceneItem

    data class Image(
        val x: Float,
        val y: Float,
        val dataUrl: String,
        val width: Int,
        val height: Int,
        val anchor: String,
    ) : SceneItem
}

val EmptySceneBackground = BlueprintBackground
