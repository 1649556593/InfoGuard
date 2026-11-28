package com.infoguard.app.feature.capture

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.infoguard.app.core.action.ActionSuggestion
import com.infoguard.app.core.ai.ExtractInput
import com.infoguard.app.core.ai.ExtractResult
import com.infoguard.app.core.ai.ExtractedField
import com.infoguard.app.core.ai.Extraction
import com.infoguard.app.core.ai.cloud.CloudExtractor
import com.infoguard.app.core.ai.ocr.MlKitOcrEngine
import com.infoguard.app.core.ai.pii.PiiDetector
import com.infoguard.app.core.ai.rules.RuleExtractor
import com.infoguard.app.core.data.RepositoryProvider
import com.infoguard.app.core.field.FieldNormalizer
import com.infoguard.app.core.field.FieldType
import com.infoguard.app.core.imaging.ImageCompressor
import com.infoguard.app.core.import.DocumentTextExtractor
import com.infoguard.app.core.model.ArchiveCategories
import com.infoguard.app.core.model.CategoryTemplates
import com.infoguard.app.core.model.DocType
import com.infoguard.app.core.model.Source
import com.infoguard.app.core.settings.SecureSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class EditableField(
    val key: String,
    val label: String,
    val value: String,
    val confidence: Float,
    val type: FieldType = FieldType.TEXT,
    val options: List<String> = emptyList(),
    val error: String? = null
)

private data class LocationSeed(
    val room: String,
    val container: String,
    val detail: String
)

data class ClassificationCaseResult(
    val name: String,
    val expected: String,
    val actual: String,
    val chars: Int,
    val excerpt: String,
    val fullText: String
)

sealed interface CaptureState {
    data object Idle : CaptureState

    data class Processing(val message: String) : CaptureState

    data class Preview(
        val title: String,
        val category: String,
        val fields: List<EditableField>,
        val summary: List<String>,
        val imageBytes: ByteArray,
        val rawBytes: ByteArray,
        val rotation: Int,
        val ocrText: String,
        val source: Source,
        val base: Extraction
    ) : CaptureState

    data class Error(val message: String) : CaptureState

    data class Consent(
        val text: String,
        val masked: String,
        val piiTypes: List<String>,
        val imageBytes: ByteArray,
        val rawBytes: ByteArray,
        val rotation: Int,
        val source: Source
    ) : CaptureState

    data class Saved(val documentId: String) : CaptureState

    data class Suggestions(
        val documentId: String,
        val items: List<ActionSuggestion>
    ) : CaptureState
}

class CaptureViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = RepositoryProvider.documentRepository(application)
    private val settings = SecureSettings(application)
    private val ocr = MlKitOcrEngine()

    var state by mutableStateOf<CaptureState>(CaptureState.Idle)
        private set

    var testRunning by mutableStateOf(false)
        private set

    var testResults by mutableStateOf<List<ClassificationCaseResult>>(emptyList())
        private set

    var importRunning by mutableStateOf(false)
        private set

    var importMessage by mutableStateOf("")
        private set

    var addedSuggestionKeys by mutableStateOf<Set<String>>(emptySet())
        private set

    private val migrations = application.getSharedPreferences("infoguard_migrations", 0)

    fun reset() {
        state = CaptureState.Idle
    }

    fun loadSample() {
        viewModelScope.launch {
            try {
                val bytes = withContext(Dispatchers.IO) {
                    getApplication<Application>().assets.open("contract_01.png")
                        .use { it.readBytes() }
                }
                process(bytes, rotation = 0, source = Source.GALLERY)
            } catch (e: Exception) {
                state = CaptureState.Error(e.message ?: "样本加载失败")
            }
        }
    }

    fun importSampleArchives() {
        if (importRunning) return
        if (migrations.getBoolean("sample_archives_imported_v1", false)) {
            importMessage = "示例档案已经导入过"
            return
        }
        viewModelScope.launch {
            importRunning = true
            importMessage = "准备导入…"
            val cases = listOf(
                Triple("contract_01.png", "房屋租赁合同", LocationSeed("书房", "第二个抽屉", "蓝色文件夹")),
                Triple("samples/device.png", "荣耀 400 Pro 设备档案", LocationSeed("书房", "书桌", "设备盒")),
                Triple("samples/rights.png", "耳机价保与退换货权益", LocationSeed("客厅", "电视柜", "说明书袋")),
                Triple("samples/notice.png", "软件创新大赛通知", LocationSeed("书房", "公告文件夹", "2026 竞赛")),
                Triple("samples/id.png", "身份证复印件", LocationSeed("卧室", "保险柜", "证件袋")),
                Triple("samples/finance.png", "技术服务费发票", LocationSeed("书房", "发票夹", "2026 年")),
                Triple("samples/study.png", "课程学习资料", LocationSeed("书桌", "课程资料", "大三上")),
                Triple("samples/other.png", "周末计划", LocationSeed("客厅", "茶几", "杂物盒"))
            )
            var count = 0
            var failed = 0
            for ((path, title, seed) in cases) {
                try {
                    val bytes = withContext(Dispatchers.IO) {
                        getApplication<Application>().assets.open(path).use { it.readBytes() }
                    }
                    val bitmap = withContext(Dispatchers.Default) {
                        ImageCompressor.enhanceForOcr(
                            ImageCompressor.decodeForOcr(bytes, maxEdge = 2048, rotationDegrees = 0)
                        )
                    }
                    val text = withContext(Dispatchers.Default) { ocr.recognizeDocument(bitmap) }
                    val extraction = extract(text)
                    val id = repository.createDocument(
                        imageBytes = bytes,
                        source = Source.GALLERY,
                        ocrText = text,
                        extraction = extraction,
                        title = title
                    )
                    repository.saveLocation(id, seed.room, seed.container, seed.detail)
                    count++
                    importMessage = "已导入 $count/${cases.size}"
                } catch (e: Exception) {
                    failed++
                    importMessage = "第 ${count + failed} 份失败：${e.message}"
                }
            }
            importRunning = false
            migrations.edit().putBoolean("sample_archives_imported_v1", true).apply()
            importMessage = "导入完成：$count 份" + if (failed > 0) "，$failed 份失败" else ""
        }
    }

    fun runClassificationTest() {        if (testRunning) return
        viewModelScope.launch {
            testRunning = true
            testResults = emptyList()
            val cases = listOf(
                "contract_01.png" to ArchiveCategories.CONTRACT,
                "samples/device.png" to ArchiveCategories.DEVICE,
                "samples/rights.png" to ArchiveCategories.RIGHTS,
                "samples/notice.png" to ArchiveCategories.NOTICE,
                "samples/id.png" to ArchiveCategories.ID,
                "samples/finance.png" to ArchiveCategories.FINANCE,
                "samples/study.png" to ArchiveCategories.STUDY,
                "samples/other.png" to ArchiveCategories.OTHER
            )
            val results = mutableListOf<ClassificationCaseResult>()
            for ((path, expected) in cases) {
                val name = path.substringAfterLast('/')
                results += try {
                    val bytes = withContext(Dispatchers.IO) {
                        getApplication<Application>().assets.open(path).use { it.readBytes() }
                    }
                    val bitmap = withContext(Dispatchers.Default) {
                        ImageCompressor.enhanceForOcr(
                            ImageCompressor.decodeForOcr(bytes, maxEdge = 2048, rotationDegrees = 0)
                        )
                    }
                    val text = withContext(Dispatchers.Default) { ocr.recognizeDocument(bitmap) }
                    val extraction = extract(text)
                    val actual = extraction.category
                        ?: ArchiveCategories.fromDocType(extraction.docType)
                    ClassificationCaseResult(
                        name = name,
                        expected = expected,
                        actual = actual,
                        chars = text.length,
                        excerpt = text.take(90).replace("\n", " "),
                        fullText = text
                    )
                } catch (e: Exception) {
                    ClassificationCaseResult(
                        name = name,
                        expected = expected,
                        actual = "ERROR",
                        chars = 0,
                        excerpt = e.message ?: "",
                        fullText = e.message ?: ""
                    )
                }
                testResults = results.toList()
            }
            testRunning = false
        }
    }

    fun onImagePicked(uri: Uri, source: Source) {
        viewModelScope.launch {
            state = CaptureState.Processing("读取图片…")
            try {
                val raw = withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver
                        .openInputStream(uri)
                        ?.use { it.readBytes() }
                        ?: throw IllegalStateException("无法读取图片")
                }
                process(raw, rotation = 0, source = source)
            } catch (e: Exception) {
                state = CaptureState.Error(e.message ?: "处理失败，请重试")
            }
        }
    }

    fun processText(text: String, source: Source = Source.TEXT) {
        if (text.isBlank()) {
            state = CaptureState.Error("先输入或粘贴一些文字")
            return
        }
        viewModelScope.launch {
            try {
                processTextInternal(text, source)
            } catch (e: Exception) {
                state = CaptureState.Error(e.message ?: "整理失败")
            }
        }
    }

    fun onDocumentPicked(uri: Uri) {
        viewModelScope.launch {
            state = CaptureState.Processing("读取文档…")
            try {
                val name = documentName(uri)
                val mime = getApplication<Application>().contentResolver.getType(uri).orEmpty()
                val text = extractDocumentText(uri, mime, name)
                if (text.isBlank()) {
                    throw IllegalStateException("没有解析到文字；扫描版 PDF 只处理前 5 页")
                }
                val titleHint = name.substringBeforeLast('.').ifBlank { null }
                processTextInternal(text, Source.FILE, titleHint)
            } catch (e: Exception) {
                state = CaptureState.Error(e.message ?: "文档读取失败")
            }
        }
    }

    private suspend fun processTextInternal(
        text: String,
        source: Source,
        titleHint: String? = null
    ) {
        val pii = PiiDetector.scan(text)
        if (settings.cloudConfigured && settings.askBeforeUpload && pii.hasPii) {
            state = CaptureState.Consent(
                text = text,
                masked = pii.text,
                piiTypes = pii.hits.map { it.type.name }.distinct(),
                imageBytes = ByteArray(0),
                rawBytes = ByteArray(0),
                rotation = 0,
                source = source
            )
            return
        }
        state = CaptureState.Processing("整理信息…")
        val extraction = extract(text)
        state = buildPreview(
            extraction = extraction,
            text = text,
            imageBytes = ByteArray(0),
            rawBytes = ByteArray(0),
            rotation = 0,
            source = source,
            titleHint = titleHint
        )
    }

    private suspend fun extractDocumentText(uri: Uri, mime: String, name: String): String {
        val lower = name.lowercase()
        return when {
            mime == "text/plain" || lower.endsWith(".txt") || lower.endsWith(".md") ->
                DocumentTextExtractor.fromText(readDocumentBytes(uri))

            lower.endsWith(".docx") || mime.contains("wordprocessingml") ->
                withContext(Dispatchers.Default) {
                    DocumentTextExtractor.fromDocx(readDocumentBytes(uri))
                }

            lower.endsWith(".pdf") || mime == "application/pdf" -> extractPdf(uri)

            else -> throw IllegalArgumentException("暂不支持这种格式，请用 PDF / DOCX / TXT")
        }
    }

    private fun readDocumentBytes(uri: Uri): ByteArray {
        val resolver = getApplication<Application>().contentResolver
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("无法读取文件")
        if (bytes.size > 20 * 1024 * 1024) {
            throw IllegalStateException("文件超过 20MB")
        }
        return bytes
    }

    private fun documentName(uri: Uri): String {
        val resolver = getApplication<Application>().contentResolver
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                return cursor.getString(0) ?: ""
            }
        }
        return uri.lastPathSegment ?: ""
    }

    private suspend fun extractPdf(uri: Uri): String = withContext(Dispatchers.IO) {
        val resolver = getApplication<Application>().contentResolver
        val descriptor = resolver.openFileDescriptor(uri, "r")
            ?: throw IllegalStateException("无法打开 PDF")
        val renderer = PdfRenderer(descriptor)
        try {
            val pages = minOf(renderer.pageCount, 5)
            if (pages == 0) throw IllegalStateException("PDF 没有页面")
            val out = StringBuilder()
            for (index in 0 until pages) {
                withContext(Dispatchers.Main) {
                    state = CaptureState.Processing("识别 PDF 第 ${index + 1}/$pages 页…")
                }
                val page = renderer.openPage(index)
                try {
                    val bitmap = Bitmap.createBitmap(
                        page.width * 2,
                        page.height * 2,
                        Bitmap.Config.ARGB_8888
                    )
                    bitmap.eraseColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    out.append(ocr.recognizeDocument(bitmap)).append('\n')
                    bitmap.recycle()
                } finally {
                    page.close()
                }
            }
            out.toString()
        } finally {
            renderer.close()
            descriptor.close()
        }
    }

    fun rotate(degrees: Int) {
        val preview = state as? CaptureState.Preview ?: return
        if (preview.rawBytes.isEmpty()) return
        viewModelScope.launch {
            state = CaptureState.Processing("旋转并重新识别…")
            try {
                val rotation = ((preview.rotation + degrees) % 360 + 360) % 360
                process(preview.rawBytes, rotation, preview.source)
            } catch (e: Exception) {
                state = CaptureState.Error(e.message ?: "旋转失败")
            }
        }
    }

    fun retryOcr() {
        val preview = state as? CaptureState.Preview ?: return
        if (preview.rawBytes.isEmpty()) return
        viewModelScope.launch {
            state = CaptureState.Processing("重新识别…")
            try {
                process(preview.rawBytes, preview.rotation, preview.source)
            } catch (e: Exception) {
                state = CaptureState.Error(e.message ?: "识别失败")
            }
        }
    }

    private suspend fun process(raw: ByteArray, rotation: Int, source: Source) {
        val display = withContext(Dispatchers.Default) {
            ImageCompressor.compress(raw, rotationDegrees = rotation)
        }
        state = CaptureState.Processing("识别文字…")
        val text = recognize(raw, rotation)

        val pii = PiiDetector.scan(text)
        if (text.isNotBlank() &&
            settings.cloudConfigured &&
            settings.askBeforeUpload &&
            pii.hasPii
        ) {
            state = CaptureState.Consent(
                text = text,
                masked = pii.text,
                piiTypes = pii.hits.map { it.type.name }.distinct(),
                imageBytes = display,
                rawBytes = raw,
                rotation = rotation,
                source = source
            )
            return
        }

        state = CaptureState.Processing("整理信息…")
        val extraction = extract(text)
        state = buildPreview(extraction, text, display, raw, rotation, source)
    }

    fun approveConsent() {
        val consent = state as? CaptureState.Consent ?: return
        viewModelScope.launch {
            state = CaptureState.Processing("上传脱敏文本…")
            val extraction = extract(consent.text)
            state = buildPreview(
                extraction,
                consent.text,
                consent.imageBytes,
                consent.rawBytes,
                consent.rotation,
                consent.source
            )
        }
    }

    fun useOnDevice() {
        val consent = state as? CaptureState.Consent ?: return
        viewModelScope.launch {
            state = CaptureState.Processing("端侧识别…")
            val extraction = RuleExtractor.extract(consent.text)
            state = buildPreview(
                extraction,
                consent.text,
                consent.imageBytes,
                consent.rawBytes,
                consent.rotation,
                consent.source
            )
        }
    }

    private suspend fun recognize(raw: ByteArray, rotation: Int): String {
        val bitmap = withContext(Dispatchers.Default) {
            ImageCompressor.enhanceForOcr(
                ImageCompressor.decodeForOcr(
                    source = raw,
                    maxEdge = 2560,
                    rotationDegrees = rotation
                )
            )
        }
        return withContext(Dispatchers.Default) { ocr.recognizeDocument(bitmap) }
    }

    private suspend fun extract(text: String): Extraction {
        if (text.isBlank()) {
            return Extraction(
                docType = DocType.CONTRACT,
                title = "手动录入",
                summary = listOf("未识别到文字，请手动填写字段")
            )
        }

        if (settings.cloudConfigured) {
            when (val result = CloudExtractor(settings).extract(ExtractInput("", "", text, null))) {
                is ExtractResult.Success -> return result.extraction
                is ExtractResult.Failure -> Unit
            }
        }
        return RuleExtractor.extract(text)
    }

    private fun buildPreview(
        extraction: Extraction,
        text: String,
        imageBytes: ByteArray,
        rawBytes: ByteArray,
        rotation: Int,
        source: Source,
        titleHint: String? = null
    ): CaptureState.Preview {
        val byKey = extraction.fields.associateBy { it.key }
        val category = extraction.category ?: ArchiveCategories.fromDocType(extraction.docType)
        val template = CategoryTemplates.fields(category)
        val templated = template.map { def ->
            val hit = byKey[def.key]
            EditableField(
                key = def.key,
                label = def.label,
                value = hit?.value.orEmpty(),
                confidence = hit?.confidence ?: 0f,
                type = def.type,
                options = def.options
            )
        }
        val extras = extraction.fields
            .filter { field ->
                template.none { it.key == field.key } &&
                    field.key !in CategoryTemplates.allKnownKeys
            }
            .map { EditableField(it.key, it.label, it.value, it.confidence) }

        return CaptureState.Preview(
            title = extraction.title.ifBlank {
                titleHint?.ifBlank { "未命名档案" } ?: "未命名档案"
            },
            category = category,
            fields = templated + extras,
            summary = extraction.summary.ifEmpty { listOf("未生成摘要，请检查字段") },
            imageBytes = imageBytes,
            rawBytes = rawBytes,
            rotation = rotation,
            ocrText = text,
            source = source,
            base = extraction
        )
    }

    fun updateTitle(value: String) {
        val preview = state as? CaptureState.Preview ?: return
        state = preview.copy(title = value)
    }

    fun updateCategory(category: String) {
        val preview = state as? CaptureState.Preview ?: return
        val existing = preview.fields.associateBy { it.key }
        val template = CategoryTemplates.fields(category)
        val templated = template.map { def ->
            existing[def.key] ?: EditableField(def.key, def.label, "", 0f)
        }
        val extras = preview.fields
            .filter { field -> field.key !in CategoryTemplates.allKnownKeys }
        state = preview.copy(
            category = category,
            fields = templated + extras
        )
    }

    fun updateField(key: String, value: String) {
        val preview = state as? CaptureState.Preview ?: return
        val field = preview.fields.firstOrNull { it.key == key } ?: return
        val normalized = if (field.type == FieldType.ENUM) {
            FieldNormalizer.normalizeEnum(value, field.options)
        } else {
            FieldNormalizer.normalize(field.type, value)
        }
        state = preview.copy(
            fields = preview.fields.map { current ->
                if (current.key == key) {
                    current.copy(value = value, error = normalized.error)
                } else {
                    current
                }
            }
        )
    }

    fun save() {
        val preview = state as? CaptureState.Preview ?: return
        viewModelScope.launch {
            try {
                val validated = preview.fields.map { field ->
                    val normalized = if (field.type == FieldType.ENUM) {
                        FieldNormalizer.normalizeEnum(field.value, field.options)
                    } else {
                        FieldNormalizer.normalize(field.type, field.value)
                    }
                    field.copy(
                        value = if (normalized.error == null) normalized.value else field.value,
                        error = normalized.error
                    )
                }
                if (validated.any { it.error != null }) {
                    state = preview.copy(fields = validated)
                    return@launch
                }
                val fields = validated
                    .filter { it.value.isNotBlank() }
                    .map {
                        ExtractedField(
                            key = it.key,
                            label = it.label,
                            value = it.value.trim(),
                            confidence = if (it.confidence == 0f) 0.9f else it.confidence
                        )
                    }
                val extraction = preview.base.copy(
                    title = preview.title,
                    category = preview.category,
                    fields = fields,
                    summary = preview.summary
                )
                val id = repository.createDocument(
                    imageBytes = preview.imageBytes,
                    source = preview.source,
                    ocrText = preview.ocrText,
                    extraction = extraction,
                    title = preview.title
                )
                state = CaptureState.Saved(id)
            } catch (e: Exception) {
                state = CaptureState.Error("保存失败：${e.message}")
            }
        }
    }

    fun saveLocation(
        documentId: String,
        room: String,
        container: String,
        detail: String,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            if (room.isNotBlank()) {
                repository.saveLocation(
                    documentId = documentId,
                    room = room.trim(),
                    container = container.trim(),
                    detail = detail.trim().ifBlank { null }
                )
            }
            afterLocation(documentId, onDone)
        }
    }

    fun skipLocation(documentId: String, onDone: () -> Unit) {
        viewModelScope.launch {
            afterLocation(documentId, onDone)
        }
    }

    private suspend fun afterLocation(documentId: String, onDone: () -> Unit) {
        val suggestions = repository.suggestionsFor(documentId)
        if (suggestions.isEmpty()) {
            state = CaptureState.Idle
            onDone()
        } else {
            addedSuggestionKeys = emptySet()
            state = CaptureState.Suggestions(documentId, suggestions)
        }
    }

    fun addSuggestion(suggestion: ActionSuggestion) {
        val current = state as? CaptureState.Suggestions ?: return
        viewModelScope.launch {
            repository.createReminder(
                documentId = current.documentId,
                type = suggestion.type,
                title = suggestion.title,
                triggerAt = suggestion.triggerAt,
                note = suggestion.reason
            )
            addedSuggestionKeys = addedSuggestionKeys + suggestion.key
        }
    }

    fun addAllSuggestions() {
        val current = state as? CaptureState.Suggestions ?: return
        viewModelScope.launch {
            current.items.forEach { suggestion ->
                repository.createReminder(
                    documentId = current.documentId,
                    type = suggestion.type,
                    title = suggestion.title,
                    triggerAt = suggestion.triggerAt,
                    note = suggestion.reason
                )
            }
            addedSuggestionKeys = current.items.map { it.key }.toSet()
        }
    }

    fun finishSuggestions(onDone: (String) -> Unit) {
        val current = state as? CaptureState.Suggestions ?: return
        state = CaptureState.Idle
        onDone(current.documentId)
    }
}
