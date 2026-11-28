package com.infoguard.app.core.ai.cloud

import com.infoguard.app.core.ai.Extraction
import kotlinx.serialization.json.Json
import org.json.JSONObject

object CloudResponseParser {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun parseResponseBody(body: String): Extraction {
        val root = JSONObject(body)
        val choices = root.optJSONArray("choices") ?: error("返回中缺少 choices")
        if (choices.length() == 0) error("返回中 choices 为空")
        val content = choices.getJSONObject(0)
            .getJSONObject("message")
            .getString("content")
        return parseContent(content)
    }

    fun parseContent(content: String): Extraction {
        val start = content.indexOf('{')
        val end = content.lastIndexOf('}')
        require(start >= 0 && end > start) { "模型返回内容不含 JSON 对象" }
        return json.decodeFromString(content.substring(start, end + 1))
    }
}
