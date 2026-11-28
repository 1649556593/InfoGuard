package com.infoguard.app.core.ai.pii

object PiiDetector {

    enum class PiiType { ID_CARD, BANK_CARD, PHONE }

    data class Hit(val type: PiiType, val original: String, val masked: String)

    data class Result(val text: String, val hits: List<Hit>) {
        val hasPii: Boolean get() = hits.isNotEmpty()
    }

    private val idRegex = Regex("""(?<!\d)(\d{17}[\dXx])(?!\d)""")
    private val bankRegex = Regex("""(?<!\d)(\d{16,19})(?!\d)""")
    private val phoneRegex = Regex("""(?<!\d)(1[3-9]\d{9})(?!\d)""")

    fun scan(text: String): Result {
        val hits = mutableListOf<Hit>()
        var out = text
        out = replace(out, idRegex, PiiType.ID_CARD, 3, 4, hits)
        out = replace(out, bankRegex, PiiType.BANK_CARD, 4, 4, hits)
        out = replace(out, phoneRegex, PiiType.PHONE, 3, 4, hits)
        return Result(out, hits)
    }

    private fun replace(
        input: String,
        regex: Regex,
        type: PiiType,
        prefix: Int,
        suffix: Int,
        hits: MutableList<Hit>
    ): String = regex.replace(input) { match ->
        val value = match.value
        val stars = (value.length - prefix - suffix).coerceAtLeast(0)
        val masked = value.take(prefix) + "*".repeat(stars) + value.takeLast(suffix)
        hits += Hit(type, value, masked)
        masked
    }
}
