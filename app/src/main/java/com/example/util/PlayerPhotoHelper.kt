package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Shader
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

object PlayerPhotoHelper {
    private const val PHOTOS_DIR = "player_photos"
    private const val MAX_DIM = 512

    suspend fun savePickedPhoto(context: Context, sourceUri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val input = context.contentResolver.openInputStream(sourceUri)
                    ?: throw IllegalStateException("Could not read selected image")
                val rawBitmap = input.use { BitmapFactory.decodeStream(it) }
                    ?: throw IllegalStateException("Unsupported image format")

                val maxSide = max(rawBitmap.width, rawBitmap.height).coerceAtLeast(1)
                val scale = (MAX_DIM.toFloat() / maxSide.toFloat()).coerceAtMost(1f)
                val targetW = (rawBitmap.width * scale).toInt().coerceAtLeast(1)
                val targetH = (rawBitmap.height * scale).toInt().coerceAtLeast(1)
                val scaled = if (scale < 1f) {
                    Bitmap.createScaledBitmap(rawBitmap, targetW, targetH, true)
                } else rawBitmap

                val dir = File(context.filesDir, PHOTOS_DIR).apply { mkdirs() }
                val dest = File(dir, "player_${UUID.randomUUID()}.jpg")
                FileOutputStream(dest).use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
                }
                if (scaled !== rawBitmap) scaled.recycle()
                rawBitmap.recycle()
                dest.absolutePath
            }
        }

    fun loadBitmap(path: String): Bitmap? {
        if (path.isBlank()) return null
        val file = File(path)
        if (!file.exists() || !file.isFile) return null
        return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
    }

    fun loadCircularBitmap(path: String, sizePx: Int): Bitmap? {
        val src = loadBitmap(path) ?: return null
        return try {
            val side = min(src.width, src.height)
            val cropX = (src.width - side) / 2
            val cropY = (src.height - side) / 2
            val square = Bitmap.createBitmap(src, cropX, cropY, side, side)
            val scaled = Bitmap.createScaledBitmap(square, sizePx, sizePx, true)
            val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            }
            val r = sizePx / 2f
            canvas.drawCircle(r, r, r, paint)
            if (square !== src) square.recycle()
            if (scaled !== square) scaled.recycle()
            out
        } catch (_: Exception) {
            null
        } finally {
            src.recycle()
        }
    }

    fun deletePhotoFile(path: String) {
        if (path.isBlank()) return
        runCatching {
            val file = File(path)
            if (file.exists() && file.parentFile?.name == PHOTOS_DIR) {
                file.delete()
            }
        }
    }
}
