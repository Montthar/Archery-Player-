package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.ArrowShot
import com.example.data.TargetFaceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class ScopeDetectedEnd(
    val arrows: List<ArrowShot>,
    val targetFace: TargetFaceType,
    val summaryNote: String = ""
)

interface ScopeTargetAnalyzer {
    val isAiConfigured: Boolean

    suspend fun analyze(
        context: Context,
        uri: Uri,
        isVideo: Boolean,
        targetFace: TargetFaceType,
        expectedArrowCount: Int?
    ): Result<ScopeDetectedEnd>
}

class UnconfiguredScopeTargetAnalyzer : ScopeTargetAnalyzer {
    override val isAiConfigured: Boolean = false

    override suspend fun analyze(
        context: Context,
        uri: Uri,
        isVideo: Boolean,
        targetFace: TargetFaceType,
        expectedArrowCount: Int?
    ): Result<ScopeDetectedEnd> = Result.failure(
        IllegalStateException(
            "القراءة التلقائية بالذكاء الاصطناعي تحتاج تفعيل Firebase AI Logic أولاً. يمكنك الآن تكبير الصورة/الفيديو وتسجيل السهام مباشرة من لوحة الناظور أدناه."
        )
    )
}

object ScopeMediaHelper {

    fun createTempCaptureUri(context: Context, isVideo: Boolean): Uri {
        val dir = File(context.cacheDir, "scope").apply { mkdirs() }
        // Clean up captures older than 24 hours
        val cutoff = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
        dir.listFiles()?.forEach { file ->
            if (file.lastModified() < cutoff) file.delete()
        }
        val ext = if (isVideo) "mp4" else "jpg"
        val file = File(dir, "scope_${System.currentTimeMillis()}.$ext")
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun isVideoUri(context: Context, uri: Uri): Boolean {
        val mime = context.contentResolver.getType(uri).orEmpty()
        if (mime.startsWith("video/")) return true
        val lower = uri.toString().lowercase()
        return lower.endsWith(".mp4") || lower.endsWith(".mov") || lower.endsWith(".mkv") || lower.endsWith(".webm")
    }

    suspend fun loadPreviewBitmap(
        context: Context,
        uri: Uri,
        isVideo: Boolean,
        maxDimension: Int = 1280
    ): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            if (isVideo) {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, uri)
                    val frame = retriever.getFrameAtTime(
                        1_000_000L,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                    ) ?: retriever.frameAtTime
                    frame?.let { scaleDown(it, maxDimension) }
                } finally {
                    retriever.release()
                }
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

                var sample = 1
                while ((bounds.outWidth / sample) > maxDimension * 2 ||
                    (bounds.outHeight / sample) > maxDimension * 2
                ) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                } ?: return@runCatching null

                val rotated = applyExifRotation(context, uri, raw)
                scaleDown(rotated, maxDimension)
            }
        }.getOrNull()
    }

    private fun applyExifRotation(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return bitmap
        val matrix = Matrix().apply { postRotate(degrees) }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }

    private fun scaleDown(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val maxSide = maxOf(bitmap.width, bitmap.height)
        if (maxSide <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / maxSide.toFloat()
        val targetW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        if (scaled !== bitmap) bitmap.recycle()
        return scaled
    }
}
