package com.example.pyMob.model

import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject

object SceneParser {
    fun parse(json: String): SceneSnapshot? {
        val root = JSONObject(json)
        val array = root.optJSONArray("scenes") ?: return null
        val scenes = ArrayList<Scene>(array.length())
        for (index in 0 until array.length()) {
            val raw = array.optJSONObject(index) ?: continue
            scenes += parseScene(raw)
        }
        return SceneSnapshot(scenes)
    }

    private fun parseScene(raw: JSONObject): Scene {
        val width = raw.optDouble("width", 200.0).toFloat().coerceAtLeast(1f)
        val height = raw.optDouble("height", 200.0).toFloat().coerceAtLeast(1f)
        val itemsRaw = raw.optJSONArray("items") ?: JSONArray()
        val items = ArrayList<SceneItem>(itemsRaw.length())
        for (index in 0 until itemsRaw.length()) {
            val item = itemsRaw.optJSONObject(index) ?: continue
            parseItem(item)?.let(items::add)
        }
        return Scene(
            title = raw.optString("title", "Canvas"),
            width = width,
            height = height,
            background = TkColors.parse(raw.optString("background", "#ffffff")) ?: EmptySceneBackground,
            items = items,
        )
    }

    private fun parseItem(item: JSONObject): SceneItem? {
        return when (item.optString("type")) {
            "polygon", "line", "rectangle", "oval" -> parseShape(item)
            "text" -> parseText(item)
            "image" -> parseImage(item)
            else -> null
        }
    }

    private fun parseShape(item: JSONObject): SceneItem.Shape? {
        val coordsRaw = item.optJSONArray("coords") ?: return null
        if (coordsRaw.length() < 2) return null
        val coords = ArrayList<Float>(coordsRaw.length())
        for (index in 0 until coordsRaw.length()) {
            coords += coordsRaw.optDouble(index, 0.0).toFloat()
        }
        val kind = when (item.optString("type")) {
            "line" -> ShapeKind.LINE
            "rectangle" -> ShapeKind.RECTANGLE
            "oval" -> ShapeKind.OVAL
            else -> ShapeKind.POLYGON
        }
        return SceneItem.Shape(
            kind = kind,
            coords = coords,
            fill = parseColor(item, "fill"),
            outline = parseColor(item, "outline"),
            strokeWidth = item.optDouble("width", 1.0).toFloat().coerceAtLeast(0f),
            smooth = item.optBoolean("smooth", false),
            arrow = item.optString("arrow", "").ifEmpty { null },
        )
    }

    /**
     * Optional colour fields arrive as JSON null when Tk has no colour
     * configured. Android's org.json turns that into the literal string
     * "null" through optString(), so guard against it explicitly instead of
     * painting a bogus grey fill over the scene.
     */
    private fun parseColor(item: JSONObject, key: String): Color? {
        if (!item.has(key) || item.isNull(key)) return null
        val raw = item.optString(key, "")
        if (raw.isBlank() || raw == "null") return null
        return TkColors.parse(raw)
    }

    private fun parseText(item: JSONObject): SceneItem.Text? {
        val text = item.optString("text", "")
        if (text.isEmpty() && !item.has("x")) return null
        return SceneItem.Text(
            x = item.optDouble("x", 0.0).toFloat(),
            y = item.optDouble("y", 0.0).toFloat(),
            text = text,
            fill = TkColors.parse(item.optString("fill", "#000000")) ?: androidx.compose.ui.graphics.Color.Black,
            fontSize = item.optDouble("fontSize", 12.0).toFloat().coerceIn(1f, 512f),
            anchor = item.optString("anchor", "center"),
            justify = item.optString("justify", "left"),
        )
    }

    private fun parseImage(item: JSONObject): SceneItem.Image? {
        val data = item.optString("data", "")
        if (data.isEmpty()) return null
        return SceneItem.Image(
            x = item.optDouble("x", 0.0).toFloat(),
            y = item.optDouble("y", 0.0).toFloat(),
            dataUrl = data,
            width = item.optInt("width", 0).coerceAtLeast(1),
            height = item.optInt("height", 0).coerceAtLeast(1),
            anchor = item.optString("anchor", "center"),
        )
    }
}
