package com.infoguard.app.core.ai

import com.infoguard.app.core.model.DocType

enum class Engine { FAKE, ON_DEVICE_OCR_ONLY, CLOUD_TEXT, CLOUD_VISION }

enum class ErrorCode {
    E_TIMEOUT,
    E_NETWORK,
    E_AUTH,
    E_RATE_LIMIT,
    E_PARSE,
    E_OCR_EMPTY,
    E_UNSUPPORTED
}

data class ExtractInput(
    val documentId: String,
    val imagePath: String,
    val ocrText: String,
    val docTypeHint: DocType? = null
)

sealed interface ExtractResult {
    data class Success(
        val extraction: Extraction,
        val engine: Engine,
        val latencyMs: Long
    ) : ExtractResult

    data class Failure(
        val code: ErrorCode,
        val message: String,
        val cause: Throwable? = null
    ) : ExtractResult
}

interface Extractor {
    suspend fun extract(input: ExtractInput): ExtractResult
}
