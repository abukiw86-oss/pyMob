package com.example.pyMob.ui.scene

import android.graphics.BitmapFactory
import android.util.Base64
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

object DataUrlImages {
    private val cache = object : LruCache<String, ImageBitmap>(48) {}

    fun decode(dataUrl: String): ImageBitmap? {
        cache.get(dataUrl)?.let { return it }
        val comma = dataUrl.indexOf(',')
        if (comma < 0) return null
        val header = dataUrl.substring(0, comma)
        if (!header.startsWith("data:image/")) return null
        val bytes = try {
            Base64.decode(dataUrl.substring(comma + 1), Base64.DEFAULT)
        } catch (_: IllegalArgumentException) {
            return null
        }
        val bitmap = try {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Throwable) {
            null
        } ?: return null
        val image = bitmap.asImageBitmap()
        cache.put(dataUrl, image)
        return image
    }
}
