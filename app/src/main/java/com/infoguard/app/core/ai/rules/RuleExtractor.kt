package com.infoguard.app.core.ai.rules

import com.infoguard.app.core.ai.ExtractedField
import com.infoguard.app.core.ai.Extraction
import com.infoguard.app.core.ai.SuggestedReminder
import com.infoguard.app.core.ai.pii.PiiDetector
import com.infoguard.app.core.model.ArchiveCategories
import com.infoguard.app.core.model.DocType
import com.infoguard.app.core.model.PrivacyLevel
import com.infoguard.app.core.model.ReminderType
import java.time.LocalDate
import java.time.format.DateTimeFormatter

object RuleExtractor {

    private const val CN_NUMBERS = "零〇一二三四五六七八九十百千万亿两壹贰叁肆伍陆柒捌玖拾佰仟萬億"

    private val dateRegex = Regex("""(\d{4})\s*[年./\-]\s*(\d{1,2})\s*[月./\-]\s*(\d{1,2})\s*日?""")
    private val compactDateRegex = Regex("""(?<!\d)(\d{4})(\d{2})(\d{2})(?!\d)""")
    private val cnDateRegex = Regex("""([〇零一二三四五六七八九壹贰叁肆伍陆柒捌玖]{4})\s*年\s*([一二三四五六七八九十壹贰叁肆伍陆柒捌玖拾]{1,3})\s*月\s*([一二三四五六七八九十壹贰叁肆伍陆柒捌玖拾]{1,3})\s*日""")
    private val amountToken = """([0-9][0-9,]*(?:\.[0-9]+)?|[$CN_NUMBERS]+)"""
    private val rentRegex = Regex("""(?:月租金|租金|房租|月租)[^0-9$CN_NUMBERS]{0,10}$amountToken""")
    private val depositRegex = Regex("""押金[^0-9$CN_NUMBERS]{0,10}$amountToken""")
    private val perMonthRegex = Regex("""([0-9][0-9,]*(?:\.[0-9]+)?)\s*元\s*/\s*月""")
    private val partyARegex = Regex("""(?:甲方|出租方|出租人)\s*[（(]?[^)）\n]*[)）]?\s*[：:]\s*([^\s，,。；;\n]{1,25})""")
    private val partyBRegex = Regex("""(?:乙方|承租方|承租人)\s*[（(]?[^)）\n]*[)）]?\s*[：:]\s*([^\s，,。；;\n]{1,25})""")
    private val paymentRegex = Regex("""押[一二三四五六七八九十0-9]+付[一二三四五六七八九十0-9]+""")
    private val addressRegex = Regex("""(?:房屋地址|租赁房屋地址|地址)\s*[：:]\s*([^\n]{5,60})""")

    private val dateFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun extract(rawText: String): Extraction {
        val text = rawText.replace('\u00A0', ' ')
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }

        val title = lines.firstOrNull { it.contains("合同") || it.contains("协议") }
            ?.take(30)
            ?: "合同"

        val dates = collectDates(text)

        val fields = mutableListOf<ExtractedField>()
        fun add(key: String, label: String, value: String?, confidence: Float = 0.7f) {
            if (!value.isNullOrBlank()) {
                fields += ExtractedField(key = key, label = label, value = value.trim(), confidence = confidence)
            }
        }

        val start = dates.minOrNull()
        val end = if (dates.size >= 2) dates.maxOrNull() else null
        val rent = extractAmount(rentRegex, text) ?: perMonthRegex.find(text)?.groupValues?.get(1)?.replace(",", "")
        val deposit = extractAmount(depositRegex, text)

        add("partyA", "甲方", partyARegex.find(text)?.groupValues?.get(1))
        add("partyB", "乙方", partyBRegex.find(text)?.groupValues?.get(1))
        add("address", "房屋地址", addressRegex.find(text)?.groupValues?.get(1))
        add("startDate", "起租日", start?.format(dateFormatter), 0.75f)
        add("endDate", "到期日", end?.format(dateFormatter), 0.75f)
        add("rentAmount", "月租金", rent, if (rent != null) 0.8f else 0.5f)
        add("currency", "币种", "CNY", 0.99f)
        add("deposit", "押金", deposit, if (deposit != null) 0.8f else 0.5f)
        add("paymentCycle", "付款周期", paymentRegex.find(text)?.value)
        add("breachClause", "违约责任", lineWith(lines, "违约")?.take(80))
        add("renewalClause", "续租条款", lineWith(lines, "续租")?.take(80))

        val summary = buildList {
            if (start != null || end != null) {
                add("租期 ${start?.format(dateFormatter) ?: "?"} 至 ${end?.format(dateFormatter) ?: "?"}")
            }
            rent?.let { add("月租金 $it 元") }
            deposit?.let { add("押金 $it 元") }
            if (isEmpty()) {
                addAll(lines.take(3).map { it.take(40) })
            }
        }.take(5)

        val reminders = if (end != null) {
            listOf(
                SuggestedReminder(
                    type = ReminderType.TIME,
                    title = "合同到期前 30 天",
                    triggerDate = end.minusDays(30).format(dateFormatter),
                    reason = "合同即将到期，需确认是否续租"
                )
            )
        } else {
            emptyList()
        }

        val sensitive = PiiDetector.scan(rawText).hasPii
        val isContract = text.contains("合同") || text.contains("协议") || text.contains("租赁")
        val docType = if (isContract) DocType.CONTRACT else DocType.OTHER

        return Extraction(
            docType = docType,
            category = ArchiveCategories.classify(text, docType),
            title = title,
            confidence = if (fields.size >= 3) 0.7f else 0.5f,
            fields = fields,
            summary = summary,
            suggestedReminders = reminders,
            privacyLevel = if (sensitive) PrivacyLevel.SENSITIVE else PrivacyLevel.IMPORTANT
        )
    }

    private fun collectDates(text: String): List<LocalDate> {
        val dates = mutableListOf<LocalDate>()
        dateRegex.findAll(text).forEach { match ->
            runCatching {
                LocalDate.of(
                    match.groupValues[1].toInt(),
                    match.groupValues[2].toInt(),
                    match.groupValues[3].toInt()
                )
            }.getOrNull()?.let { dates += it }
        }
        compactDateRegex.findAll(text).forEach { match ->
            runCatching {
                LocalDate.of(
                    match.groupValues[1].toInt(),
                    match.groupValues[2].toInt(),
                    match.groupValues[3].toInt()
                )
            }.getOrNull()?.let { dates += it }
        }
        cnDateRegex.findAll(text).forEach { match ->
            val year = parseChineseYear(match.groupValues[1])
            val month = parseChineseNumber(match.groupValues[2])?.toInt()
            val day = parseChineseNumber(match.groupValues[3])?.toInt()
            if (year != null && month != null && day != null &&
                month in 1..12 && day in 1..31
            ) {
                runCatching { LocalDate.of(year, month, day) }.getOrNull()?.let { dates += it }
            }
        }
        return dates.distinct().sorted()
    }

    private fun parseChineseYear(input: String): Int? {
        if (input.length != 4) return null
        val digits = input.map { ch ->
            when (ch) {
                '〇', '零' -> 0
                '一', '壹' -> 1
                '二', '贰' -> 2
                '三', '叁' -> 3
                '四', '肆' -> 4
                '五', '伍' -> 5
                '六', '陆' -> 6
                '七', '柒' -> 7
                '八', '捌' -> 8
                '九', '玖' -> 9
                else -> return null
            }
        }
        return digits.joinToString("").toIntOrNull()
    }

    private fun extractAmount(regex: Regex, text: String): String? {
        val token = regex.find(text)?.groupValues?.get(1)?.trim() ?: return null
        return if (token.first().isDigit()) {
            token.replace(",", "")
        } else {
            parseChineseNumber(token)?.toString()
        }
    }

    private fun parseChineseNumber(input: String): Long? {
        if (input.isBlank()) return null
        var total = 0L
        var section = 0L
        var number = 0L
        for (ch in input) {
            when {
                ch in "零〇" -> number = 0
                ch in "一壹" -> number = 1
                ch in "二贰两" -> number = 2
                ch in "三叁" -> number = 3
                ch in "四肆" -> number = 4
                ch in "五伍" -> number = 5
                ch in "六陆" -> number = 6
                ch in "七柒" -> number = 7
                ch in "八捌" -> number = 8
                ch in "九玖" -> number = 9
                ch in "十拾" -> {
                    if (number == 0L) number = 1
                    section += number * 10
                    number = 0
                }
                ch in "百佰" -> {
                    if (number == 0L) number = 1
                    section += number * 100
                    number = 0
                }
                ch in "千仟" -> {
                    if (number == 0L) number = 1
                    section += number * 1000
                    number = 0
                }
                ch in "万萬" -> {
                    total += (section + number) * 10000
                    section = 0
                    number = 0
                }
                ch in "亿億" -> {
                    total = (total + section + number) * 100000000
                    section = 0
                    number = 0
                }
                else -> return null
            }
        }
        return total + section + number
    }

    private fun lineWith(lines: List<String>, keyword: String): String? =
        lines.firstOrNull { it.contains(keyword) }
}
