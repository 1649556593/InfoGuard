package com.infoguard.app.core.ai.fake

import com.infoguard.app.core.ai.Engine
import com.infoguard.app.core.ai.ErrorCode
import com.infoguard.app.core.ai.ExtractInput
import com.infoguard.app.core.ai.ExtractResult
import com.infoguard.app.core.ai.Extraction
import com.infoguard.app.core.ai.Extractor
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json

class FakeExtractor(
    private val json: String = SAMPLE_CONTRACT,
    private val latencyMs: Long = 800L
) : Extractor {

    private val parser = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    override suspend fun extract(input: ExtractInput): ExtractResult {
        delay(latencyMs)
        return try {
            ExtractResult.Success(
                extraction = parser.decodeFromString<Extraction>(json),
                engine = Engine.FAKE,
                latencyMs = latencyMs
            )
        } catch (e: Exception) {
            ExtractResult.Failure(ErrorCode.E_PARSE, "fixture 解析失败", e)
        }
    }

    companion object {
        val SAMPLE_CONTRACT = """
            {
              "schemaVersion": "1.0",
              "docType": "CONTRACT",
              "title": "房屋租赁合同",
              "confidence": 0.86,
              "fields": [
                { "key": "partyA", "label": "甲方", "value": "李某某", "confidence": 0.9 },
                { "key": "partyB", "label": "乙方", "value": "王某某", "confidence": 0.9 },
                { "key": "startDate", "label": "起租日", "value": "2026-12-01", "confidence": 0.95 },
                { "key": "endDate", "label": "到期日", "value": "2027-11-30", "confidence": 0.93 },
                { "key": "rentAmount", "label": "月租金", "value": "3000", "confidence": 0.92 },
                { "key": "currency", "label": "币种", "value": "CNY", "confidence": 0.99 },
                { "key": "deposit", "label": "押金", "value": "3000", "confidence": 0.88 },
                { "key": "paymentCycle", "label": "付款周期", "value": "押一付三", "confidence": 0.85 },
                { "key": "breachClause", "label": "违约责任", "value": "提前退租需支付一个月租金作为违约金", "confidence": 0.8 }
              ],
              "summary": [
                "租期一年，押一付三",
                "月租 3000 元，提前 30 天通知可续租",
                "提前退租需支付一个月违约金"
              ],
              "suggestedReminders": [
                {
                  "type": "TIME",
                  "title": "租房合同到期前 30 天",
                  "triggerDate": "2027-10-31",
                  "reason": "合同即将到期，需确认是否续租"
                }
              ],
              "privacyLevel": "IMPORTANT",
              "warnings": []
            }
        """.trimIndent()
    }
}
