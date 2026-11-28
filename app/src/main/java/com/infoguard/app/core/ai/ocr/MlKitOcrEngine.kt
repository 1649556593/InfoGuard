package com.infoguard.app.core.ai.ocr

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

class MlKitOcrEngine {

    suspend fun recognize(bitmap: Bitmap): String {
        val recognizer = newRecognizer()
        return try {
            process(recognizer, bitmap)
        } finally {
            recognizer.close()
        }
    }

    /**
     * 先整图识别，再按纵向条带识别，取识别字数更多的一份。
     * ML Kit 对大图会整体缩放，条带能显著提升小字召回。
     */
    suspend fun recognizeDocument(bitmap: Bitmap): String {
        val full = recognize(bitmap)
        if (bitmap.height <= 1500) return full

        val bands = verticalBands(bitmap, bandHeight = 1400, overlap = 120)
        if (bands.size <= 1) return full

        val recognizer = newRecognizer()
        val lines = mutableListOf<String>()
        try {
            for (band in bands) {
                appendLines(lines, process(recognizer, band))
                if (band !== bitmap) band.recycle()
            }
        } finally {
            recognizer.close()
        }

        val banded = lines.joinToString("\n")
        return if (banded.length > full.length) banded else full
    }

    private fun newRecognizer(): TextRecognizer =
        TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())

    private suspend fun process(recognizer: TextRecognizer, bitmap: Bitmap): String =
        suspendCancellableCoroutine { continuation ->
            recognizer.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener { text -> continuation.resume(text.text) }
                .addOnFailureListener { error -> continuation.resumeWithException(error) }
        }

    private fun verticalBands(bitmap: Bitmap, bandHeight: Int, overlap: Int): List<Bitmap> {
        if (bitmap.height <= bandHeight) return listOf(bitmap)
        val bands = mutableListOf<Bitmap>()
        var y = 0
        while (y < bitmap.height) {
            val height = minOf(bandHeight, bitmap.height - y)
            bands += Bitmap.createBitmap(bitmap, 0, y, bitmap.width, height)
            if (y + height >= bitmap.height) break
            y += bandHeight - overlap
        }
        return bands
    }

    private fun appendLines(target: MutableList<String>, text: String) {
        text.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .forEach { line ->
                if (target.isEmpty() || target.last() != line) {
                    target += line
                }
            }
    }
}
