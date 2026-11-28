package com.infoguard.app.core.search

object QueryNormalizer {

    private val stopWords = listOf(
        "放在哪里", "放在哪儿", "放在哪", "放哪里", "放哪儿", "放哪",
        "在哪里", "在哪儿", "在哪", "哪里", "哪儿"
    )

    private val aliases = mapOf(
        "软创" to listOf("软件创新"),
        "大创" to listOf("大学生创新创业"),
        "四六级" to listOf("英语四级", "英语六级"),
        "教资" to listOf("教师资格"),
        "保研" to listOf("推荐免试"),
        "考研" to listOf("研究生")
    )

    fun normalize(raw: String): String {
        var query = raw.trim()
        stopWords.forEach { word ->
            query = query.replace(word, "")
        }
        query = query.trim()
        return query.ifBlank { raw.trim() }
    }

    fun expand(raw: String): List<String> {
        val normalized = normalize(raw)
        val terms = linkedSetOf(normalized)
        aliases.forEach { (key, values) ->
            if (normalized.contains(key)) {
                terms.addAll(values)
            }
        }
        return terms.filter { it.isNotBlank() }
    }

    fun isSubsequence(query: String, text: String): Boolean {
        if (query.isEmpty()) return true
        var index = 0
        for (ch in text) {
            if (index < query.length && ch == query[index]) {
                index++
                if (index == query.length) return true
            }
        }
        return index == query.length
    }
}
