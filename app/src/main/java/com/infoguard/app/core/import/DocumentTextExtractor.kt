package com.infoguard.app.core.import

import java.io.ByteArrayInputStream
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import java.util.zip.ZipInputStream

object DocumentTextExtractor {

    fun fromText(bytes: ByteArray): String {
        val utf8 = String(bytes, StandardCharsets.UTF_8)
        if ('\uFFFD' !in utf8) return utf8
        return runCatching { String(bytes, Charset.forName("GBK")) }.getOrDefault(utf8)
    }

    fun fromDocx(bytes: ByteArray): String {
        val xml = StringBuilder()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (entry.name == "word/document.xml") {
                    xml.append(String(zip.readBytes(), StandardCharsets.UTF_8))
                    break
                }
                entry = zip.nextEntry
            }
        }
        if (xml.isEmpty()) {
            throw IllegalArgumentException("DOCX 里没有找到正文")
        }

        val paragraphs = xml.toString().split("</w:p>")
        return paragraphs.map { paragraph ->
            Regex("<w:t[^>]*>(.*?)</w:t>", RegexOption.DOT_MATCHES_ALL)
                .findAll(paragraph)
                .joinToString("") { unescape(it.groupValues[1]) }
        }
            .filter { it.isNotBlank() }
            .joinToString("\n")
    }

    private fun unescape(value: String): String = value
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&amp;", "&")
}
