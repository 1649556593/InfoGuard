package com.infoguard.app.core.ai.cloud

import com.infoguard.app.core.ai.Engine
import com.infoguard.app.core.ai.ErrorCode
import com.infoguard.app.core.ai.ExtractInput
import com.infoguard.app.core.ai.ExtractResult
import com.infoguard.app.core.ai.Extractor
import com.infoguard.app.core.ai.pii.PiiDetector
import com.infoguard.app.core.settings.SecureSettings
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

class CloudExtractor(
    private val settings: SecureSettings,
    private val client: OkHttpClient = defaultClient
) : Extractor {

    override suspend fun extract(input: ExtractInput): ExtractResult = withContext(Dispatchers.IO) {
        val apiKey = settings.apiKey
        if (apiKey.isBlank()) {
            return@withContext ExtractResult.Failure(ErrorCode.E_AUTH, "未配置云端 API Key")
        }

        val masked = PiiDetector.scan(input.ocrText).text
        if (masked.isBlank()) {
            return@withContext ExtractResult.Failure(ErrorCode.E_OCR_EMPTY, "OCR 文本为空")
        }

        val payload = JSONObject().apply {
            put("model", settings.model)
            put("temperature", 0)
            put("max_tokens", 2500)
            put("chat_template_kwargs", JSONObject().put("enable_thinking", false))
            put("messages", JSONArray().apply {
                put(JSONObject().put("role", "system").put("content", SYSTEM_PROMPT))
                put(JSONObject().put("role", "user").put("content", masked))
            })
        }

        val request = Request.Builder()
            .url(settings.baseUrl.trimEnd('/') + "/chat/completions")
            .addHeader("Authorization", "Bearer $apiKey")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val startedAt = System.currentTimeMillis()
        var lastError: Exception? = null

        repeat(2) {
            try {
                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        return@withContext when (response.code) {
                            401, 403 -> ExtractResult.Failure(ErrorCode.E_AUTH, "API Key 无效或无权限")
                            429 -> ExtractResult.Failure(ErrorCode.E_RATE_LIMIT, "请求过于频繁，请稍后重试")
                            else -> ExtractResult.Failure(ErrorCode.E_NETWORK, "云端返回 ${response.code}")
                        }
                    }
                    val extraction = CloudResponseParser.parseResponseBody(body)
                    return@withContext ExtractResult.Success(
                        extraction = extraction,
                        engine = Engine.CLOUD_TEXT,
                        latencyMs = System.currentTimeMillis() - startedAt
                    )
                }
            } catch (e: SocketTimeoutException) {
                lastError = e
            } catch (e: IOException) {
                lastError = e
            } catch (e: Exception) {
                return@withContext ExtractResult.Failure(ErrorCode.E_PARSE, "云端返回格式异常", e)
            }
        }

        ExtractResult.Failure(
            code = if (lastError is SocketTimeoutException) ErrorCode.E_TIMEOUT else ErrorCode.E_NETWORK,
            message = "云端连接失败，已切换端侧识别",
            cause = lastError
        )
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        private val defaultClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .callTimeout(25, TimeUnit.SECONDS)
            .build()

        private val SYSTEM_PROMPT = """
            你是个人信息抽取引擎。输入是一份合同、通知、证件、学习资料等 OCR 文本。
            先判断 category，再只按该类别抽取字段，输出严格 JSON。
            JSON 结构：
            {"schemaVersion":"1.0","docType":"CONTRACT","category":"合同","title":"...","confidence":0.8,
             "fields":[{"key":"endDate","label":"到期日","value":"2027-11-30","confidence":0.9}],
             "summary":["..."],
             "suggestedReminders":[{"type":"TIME","title":"...","triggerDate":"YYYY-MM-DD","reason":"..."}],
             "privacyLevel":"IMPORTANT","warnings":[]}
            category 只能是：合同、设备、权益、通知、证件、财务、学习、其他之一。
            各类别字段 key：
            合同：partyA,partyB,address,startDate,endDate,rentAmount,deposit,paymentCycle,breachClause,renewalClause。
            设备：deviceName,model,serialNumber,purchaseDate,price,warrantyEnd,purchaseChannel,invoiceNumber,note。
            权益：rightType,item,startDate,endDate,conditions,orderNumber,contact。
            通知：issuer,noticeDate,deadline,method,place,contact,link。
            证件：idType,name,idNumber,issuer,validFrom,validTo,address。
            财务：amount,date,invoiceNumber,payer,payee,purpose,tax,paymentMethod。
            学习：courseName,semester,teacher,topic,examDate,score,materialLocation,note。
            其他：subject,date,place,people,nextAction,note。
            规则：只抽当前类别相关的字段；不要把合同字段放进学习/设备/通知等类别；日期写成 YYYY-MM-DD；金额只写数字；OCR 可能有错字，请结合上下文纠正；无法确定就省略该字段；summary 写 3-5 条，每条不超过 40 字；只输出 JSON，不要解释。
        """.trimIndent()
    }
}
