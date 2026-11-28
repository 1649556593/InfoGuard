package com.infoguard.app.core.field

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.util.Locale

enum class FieldType {
    TEXT, DATE, MONEY, ENUM, BOOL, LIST;

    companion object {
        fun fromName(name: String?): FieldType =
            entries.firstOrNull { it.name == name } ?: TEXT
    }
}

data class NormalizedField(
    val value: String,
    val display: String,
    val error: String? = null
)

object FieldNormalizer {

    private val datePattern = Regex("(\\d{4})\\s*[-/.年]\\s*(\\d{1,2})\\s*[-/.月]\\s*(\\d{1,2})")

    fun normalize(type: FieldType, raw: String): NormalizedField {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return NormalizedField("", "")

        return when (type) {
            FieldType.DATE -> normalizeDate(trimmed)
            FieldType.MONEY -> normalizeMoney(trimmed)
            FieldType.ENUM -> NormalizedField(trimmed, trimmed)
            FieldType.BOOL -> normalizeBool(trimmed)
            FieldType.LIST -> normalizeList(trimmed)
            FieldType.TEXT -> NormalizedField(trimmed, trimmed)
        }
    }

    fun normalizeEnum(raw: String, options: List<String>): NormalizedField {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return NormalizedField("", "")
        if (options.isEmpty()) return NormalizedField(trimmed, trimmed)
        val match = options.firstOrNull {
            it.replace(" ", "") == trimmed.replace(" ", "")
        }
        return if (match != null) {
            NormalizedField(match, match)
        } else {
            NormalizedField(trimmed, trimmed, "只能是：${options.joinToString(" / ")}")
        }
    }

    private fun normalizeDate(raw: String): NormalizedField {
        val match = datePattern.find(raw)
            ?: return NormalizedField(raw, raw, "日期格式应为 YYYY-MM-DD")
        return try {
            val date = LocalDate.of(
                match.groupValues[1].toInt(),
                match.groupValues[2].toInt(),
                match.groupValues[3].toInt()
            )
            val iso = date.toString()
            NormalizedField(iso, iso)
        } catch (e: Exception) {
            NormalizedField(raw, raw, "日期不存在")
        }
    }

    private fun normalizeMoney(raw: String): NormalizedField {
        val currency = when {
            raw.contains("USD") || raw.contains("$") -> "USD"
            raw.contains("EUR") || raw.contains("€") -> "EUR"
            else -> "CNY"
        }
        val number = Regex("-?\\d+(?:\\.\\d+)?").find(
            raw.replace(",", "").replace("，", "")
        )?.value ?: return NormalizedField(raw, raw, "金额应为数字")

        val multiplier = when {
            raw.contains("万") -> BigDecimal(10_000)
            raw.contains("千") -> BigDecimal(1_000)
            else -> BigDecimal.ONE
        }
        val amount = number.toBigDecimal().multiply(multiplier)
            .setScale(2, RoundingMode.HALF_UP)
        val value = "$currency ${amount.toPlainString()}"
        val grouped = String.format(Locale.CHINA, "%,.2f", amount)
        val display = when (currency) {
            "CNY" -> "¥$grouped"
            "USD" -> "\$$grouped"
            "EUR" -> "€$grouped"
            else -> value
        }
        return NormalizedField(value, display)
    }

    private fun normalizeBool(raw: String): NormalizedField {
        val trueValues = setOf("是", "有", "true", "yes", "1", "开", "已", "需要")
        val falseValues = setOf("否", "无", "false", "no", "0", "关", "未", "不需要")
        val lower = raw.lowercase()
        return when (lower) {
            in trueValues -> NormalizedField("true", "是")
            in falseValues -> NormalizedField("false", "否")
            else -> NormalizedField(raw, raw, "布尔值应为 是/否")
        }
    }

    private fun normalizeList(raw: String): NormalizedField {
        val values = raw.split('\n', '、', '；', ';')
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
        return NormalizedField(values.joinToString("\n"), values.joinToString("、"))
    }
}
