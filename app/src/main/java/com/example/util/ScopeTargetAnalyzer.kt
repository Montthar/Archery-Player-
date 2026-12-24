package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.ArrowShot
import com.example.data.TargetFaceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class ScopeTargetOverlay(
    val cxNorm: Float,
    val cyNorm: Float,
    val rxNorm: Float,
    val ryNorm: Float,
    val isInnerFace: Boolean
)

data class ScopeArrowOverlay(
    val token: String,
    val normX: Float,
    val normY: Float,
    val targetIndex: Int = 0
)

data class ScopeDetectedEnd(
    val arrows: List<ArrowShot>,
    val targetFace: TargetFaceType,
    val summaryNote: String = "",
    val targetOverlays: List<ScopeTargetOverlay> = emptyList(),
    val arrowOverlays: List<ScopeArrowOverlay> = emptyList()
)

interface ScopeTargetAnalyzer {
    val isAiConfigured: Boolean

    suspend fun analyzePhoto(
        context: Context,
        uri: Uri,
        expectedArrowCount: Int? = null
    ): Result<ScopeDetectedEnd>
}

class UnconfiguredScopeTargetAnalyzer : ScopeTargetAnalyzer {
    override val isAiConfigured: Boolean = false

    override suspend fun analyzePhoto(
        context: Context,
        uri: Uri,
        expectedArrowCount: Int?
    ): Result<ScopeDetectedEnd> = Result.failure(
        IllegalStateException(
            "القراءة التلقائية بالذكاء الاصطناعي تحتاج تفعيل Firebase AI Logic أولاً."
        )
    )
}

object ScopeMediaHelper {

    fun createTempPhotoUri(context: Context): Uri {
        val dir = File(context.cacheDir, "scope").apply { mkdirs() }
        // Clean up captures older than 24 hours
        val cutoff = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
        dir.listFiles()?.forEach { file ->
            if (file.lastModified() < cutoff) file.delete()
        }
        val file = File(dir, "scope_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    suspend fun loadPhotoBitmap(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1280
    ): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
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
