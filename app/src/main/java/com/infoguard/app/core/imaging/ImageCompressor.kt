package com.infoguard.app.core.imaging

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.math.max

object ImageCompressor {

    fun compress(
        source: ByteArray,
        maxEdge: Int = 1600,
        maxBytes: Int = 500 * 1024,
        rotationDegrees: Int = 0
    ): ByteArray {
        val decoded = decodeSampled(source, maxEdge * 2)
        val oriented = orient(decoded, readOrientation(source), rotationDegrees)
        val scaled = scaleTo(oriented, maxEdge)

        var quality = 85
        var output = encode(scaled, quality)
        while (output.size > maxBytes && quality > 40) {
            quality -= 10
            output = encode(scaled, quality)
        }
        return output
    }

    fun decodeForOcr(
        source: ByteArray,
        maxEdge: Int = 2048,
        rotationDegrees: Int = 0
    ): Bitmap {
        val decoded = decodeSampled(source, maxEdge)
        val oriented = orient(decoded, readOrientation(source), rotationDegrees)
        return scaleTo(oriented, maxEdge)
    }

    fun enhanceForOcr(bitmap: Bitmap): Bitmap {
        val matrix = ColorMatrix().apply { setSaturation(0f) }
        val contrast = 1.25f
        val translate = (-0.5f * contrast + 0.5f) * 255f
        matrix.postConcat(
            ColorMatrix(
                floatArrayOf(
                    contrast, 0f, 0f, 0f, translate,
                    0f, contrast, 0f, 0f, translate,
                    0f, 0f, contrast, 0f, translate,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(matrix)
        }
        val output = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        Canvas(output).drawBitmap(bitmap, 0f, 0f, paint)
        return output
    }

    private fun decodeSampled(source: ByteArray, target: Int): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(source, 0, source.size, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "无法解码图片" }

        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= target) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeByteArray(source, 0, source.size, options)
            ?: throw IllegalArgumentException("无法解码图片")
    }

    private fun scaleTo(bitmap: Bitmap, maxEdge: Int): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxEdge) return bitmap
        val scale = maxEdge.toFloat() / longest
        val width = max(1, (bitmap.width * scale).toInt())
        val height = max(1, (bitmap.height * scale).toInt())
        return Bitmap.createScaledBitmap(bitmap, width, height, true)
    }

    private fun orient(bitmap: Bitmap, exifOrientation: Int, userRotation: Int): Bitmap {
        val matrix = Matrix()
        when (exifOrientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        }
        val normalizedRotation = ((userRotation % 360) + 360) % 360
        if (normalizedRotation != 0) {
            matrix.postRotate(normalizedRotation.toFloat())
        }
        if (matrix.isIdentity) return bitmap
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun readOrientation(source: ByteArray): Int = runCatching {
        ExifInterface(ByteArrayInputStream(source))
            .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    private fun encode(bitmap: Bitmap, quality: Int): ByteArray {
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)
        return stream.toByteArray()
    }
}
