package com.example.pyMob.model

import org.json.JSONArray
import org.json.JSONObject

data class BridgeDialogSpec(
    val kind: String,
    val title: String,
    val message: String,
    val buttons: List<String>,
    val choices: List<String>,
    val default: String,
    val password: Boolean,
    val multiple: Boolean,
    val image: String?,
) {
    companion object {
        fun fromJson(json: String): BridgeDialogSpec {
            val root = JSONObject(json)
            return BridgeDialogSpec(
                kind = root.optString("kind", "message"),
                title = root.optString("title", "PyMob").ifBlank { "PyMob" },
                message = root.optString("message", ""),
                buttons = root.optJSONArray("buttons").toStringList().ifEmpty { listOf("OK") },
                choices = root.optJSONArray("choices").toStringList(),
                default = root.optString("default", ""),
                password = root.optBoolean("password", false),
                multiple = root.optBoolean("multiple", false),
                image = root.optString("image", "").ifEmpty { null },
            )
        }

        private fun JSONArray?.toStringList(): List<String> {
            if (this == null) return emptyList()
            val result = ArrayList<String>(length())
            for (index in 0 until length()) {
                result += optString(index, "")
            }
            return result
        }
    }
}

data class BridgeDialogRequest(
    val id: Long,
    val spec: BridgeDialogSpec,
)

sealed interface BridgeDialogResult {
    data class Choice(
        val button: String,
        val value: String? = null,
        val values: List<String>? = null,
    ) : BridgeDialogResult

    data object Cancelled : BridgeDialogResult

    fun toJson(): String {
        return when (this) {
            Cancelled -> "{\"cancelled\":true}"
            is Choice -> {
                val json = JSONObject()
                json.put("cancelled", false)
                json.put("button", button)
                value?.let { json.put("value", it) }
                values?.let { list ->
                    val array = JSONArray()
                    list.forEach(array::put)
                    json.put("values", array)
                }
                json.toString()
            }
        }
    }
}

data class ImageViewerState(
    val title: String,
    val dataUrl: String,
)
