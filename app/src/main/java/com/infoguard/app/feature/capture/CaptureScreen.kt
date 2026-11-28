package com.infoguard.app.feature.capture

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.infoguard.app.BuildConfig
import com.infoguard.app.core.action.ActionSuggestion
import com.infoguard.app.core.field.FieldType
import com.infoguard.app.core.model.ArchiveCategories
import com.infoguard.app.core.model.ReminderType
import com.infoguard.app.core.model.Source
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun CaptureScreen(
    onSaved: (String) -> Unit,
    modifier: Modifier = Modifier,
    incomingUri: Uri? = null,
    onIncomingConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val viewModel: CaptureViewModel = viewModel()
    val state = viewModel.state

    LaunchedEffect(incomingUri) {
        if (incomingUri != null) {
            viewModel.onImagePicked(incomingUri, Source.SHARE)
            onIncomingConsumed()
        }
    }

    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            viewModel.onImagePicked(uri, Source.CAMERA)
        } else {
            viewModel.reset()
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.onImagePicked(uri, Source.GALLERY)
        }
    }

    val documentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.onDocumentPicked(uri)
        }
    }

    var showTextInput by remember { mutableStateOf(false) }
    var inputText by remember { mutableStateOf("") }

    fun openCamera() {
        val dir = File(context.cacheDir, "captures").apply { mkdirs() }
        val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        pendingCameraUri = uri
        cameraLauncher.launch(uri)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("采集", style = MaterialTheme.typography.headlineMedium)

        when (val current = state) {
            is CaptureState.Idle -> {
                Text(
                    "拍一张合同或单据，端侧先识别文字，再整理成结构化档案。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = { openCamera() }) {
                    Text("拍照")
                }
                OutlinedButton(
                    onClick = {
                        galleryLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                ) {
                    Text("从相册选择")
                }

                Button(onClick = { showTextInput = true }) {
                    Text("直接输入文字")
                }

                OutlinedButton(
                    onClick = {
                        documentLauncher.launch(
                            arrayOf(
                                "application/pdf",
                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                "text/plain",
                                "text/markdown"
                            )
                        )
                    }
                ) {
                    Text("导入文档（PDF / Word / TXT）")
                }

                if (showTextInput) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        label = { Text("粘贴或输入合同、通知、票据文字") },
                        minLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            showTextInput = false
                            viewModel.processText(inputText)
                        },
                        enabled = inputText.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("识别并预览")
                    }
                    TextButton(onClick = { showTextInput = false }) {
                        Text("取消")
                    }
                }

                if (BuildConfig.DEBUG) {
                    TextButton(onClick = viewModel::loadSample) {
                        Text("载入内置合同样本（测试）")
                    }
                    TextButton(
                        onClick = viewModel::runClassificationTest,
                        enabled = !viewModel.testRunning
                    ) {
                        Text(if (viewModel.testRunning) "批量归类测试中…" else "批量归类测试（调试）")
                    }
                    TextButton(
                        onClick = viewModel::importSampleArchives,
                        enabled = !viewModel.importRunning
                    ) {
                        Text(if (viewModel.importRunning) "导入示例档案中…" else "导入示例档案（调试）")
                    }
                    if (viewModel.importMessage.isNotBlank()) {
                        Text(
                            viewModel.importMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (viewModel.testRunning) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp))
                            Text("正在跑 ${viewModel.testResults.size}/8")
                        }
                    }
                    if (viewModel.testResults.isNotEmpty()) {
                        val correct = viewModel.testResults.count { it.expected == it.actual }
                        Text(
                            "归类测试：$correct/${viewModel.testResults.size} 正确",
                            style = MaterialTheme.typography.titleMedium
                        )
                        viewModel.testResults.forEach { result ->
                            val ok = result.expected == result.actual
                            Text(
                                "${if (ok) "✅" else "❌"} ${result.name}：期望 ${result.expected} / 实际 ${result.actual}（OCR ${result.chars} 字）",
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (!ok) {
                                Text(
                                    "   ${result.excerpt}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            Text(
                                result.fullText.ifBlank { "（未识别到文字）" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            is CaptureState.Processing -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator()
                    Text(current.message)
                }
            }

            is CaptureState.Preview -> PreviewContent(
                state = current,
                viewModel = viewModel
            )

            is CaptureState.Saved -> LocationPrompt(
                documentId = current.documentId,
                viewModel = viewModel,
                onDone = onSaved
            )

            is CaptureState.Consent -> ConsentContent(
                state = current,
                viewModel = viewModel
            )

            is CaptureState.Suggestions -> SuggestionContent(
                state = current,
                viewModel = viewModel,
                onDone = onSaved
            )

            is CaptureState.Error -> {
                Text(
                    current.message,
                    color = MaterialTheme.colorScheme.error
                )
                Button(onClick = viewModel::reset) {
                    Text("重新采集")
                }
            }
        }
    }
}

@Composable
private fun PreviewContent(    state: CaptureState.Preview,
    viewModel: CaptureViewModel
) {
    val image = remember(state.imageBytes) {
        if (state.imageBytes.isEmpty()) {
            null
        } else {
            BitmapFactory.decodeByteArray(state.imageBytes, 0, state.imageBytes.size)
                ?.asImageBitmap()
        }
    }

    if (image != null) {
        Image(
            bitmap = image,
            contentDescription = "原始图片",
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp),
            contentScale = ContentScale.Fit
        )
    } else {
        Text(
            "来源：${sourceLabel(state.source)}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            state.ocrText.take(800),
            style = MaterialTheme.typography.bodySmall
        )
    }

    if (state.imageBytes.isNotEmpty()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            TextButton(onClick = { viewModel.rotate(-90) }) { Text("↺ 左转") }
            TextButton(onClick = { viewModel.rotate(90) }) { Text("↻ 右转") }
            TextButton(onClick = viewModel::retryOcr) { Text("重新识别") }
        }

        Text(
            "旋转或重新识别会重新跑 OCR，已填字段会重置。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    if (state.ocrText.length < 20) {
        Text(
            "识别字数很少：把合同放平、光线均匀、尽量只拍一页；也可以直接在下面手动填写。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error
        )
    }

    var showOcr by remember { mutableStateOf(false) }
    TextButton(onClick = { showOcr = !showOcr }) {
        Text(if (showOcr) "收起识别原文" else "查看识别原文（${state.ocrText.length} 字）")
    }
    if (showOcr) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                state.ocrText.ifBlank { "（未识别到文字）" },
                style = MaterialTheme.typography.bodySmall
            )
        }
    }

    OutlinedTextField(
        value = state.title,
        onValueChange = viewModel::updateTitle,
        label = { Text("标题") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )

    Text("自动归类：${state.category}", style = MaterialTheme.typography.titleMedium)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        items(ArchiveCategories.all) { category ->
            TextButton(onClick = { viewModel.updateCategory(category) }) {
                Text(if (category == state.category) "✓ $category" else category)
            }
        }
    }
    Text(
        "自动判断，可手动修改；保存后进入对应档案。",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Text("AI 摘要", style = MaterialTheme.typography.titleMedium)
    state.summary.forEach { line ->
        Text("· $line", style = MaterialTheme.typography.bodyMedium)
    }

    Text("结构化字段（可修改）", style = MaterialTheme.typography.titleMedium)
    state.fields.forEach { field ->
        when (field.type) {
            FieldType.ENUM -> {
                Text(field.label, style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(field.options) { option ->
                        FilterChip(
                            selected = field.value == option,
                            onClick = { viewModel.updateField(field.key, option) },
                            label = { Text(option) }
                        )
                    }
                }
                field.error?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }

            FieldType.BOOL -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(field.label, modifier = Modifier.weight(1f))
                    Switch(
                        checked = field.value == "true" || field.value == "是",
                        onCheckedChange = {
                            viewModel.updateField(field.key, if (it) "是" else "否")
                        }
                    )
                }
                field.error?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }

            else -> OutlinedTextField(
                value = field.value,
                onValueChange = { viewModel.updateField(field.key, it) },
                label = { Text(field.label) },
                placeholder = {
                    Text(
                        when (field.type) {
                            FieldType.DATE -> "YYYY-MM-DD"
                            FieldType.MONEY -> "如 3000 或 3000 元"
                            FieldType.LIST -> "一行一项，或用、分隔"
                            else -> ""
                        }
                    )
                },
                singleLine = field.type != FieldType.LIST,
                minLines = if (field.type == FieldType.LIST) 3 else 1,
                isError = field.error != null,
                supportingText = field.error?.let { message ->
                    { Text(message, color = MaterialTheme.colorScheme.error) }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    Text(
        if (state.ocrText.isBlank()) "未识别到文字，可手动填写后保存。" else "识别文本 ${state.ocrText.length} 字，仅保存在本机。",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Button(
        onClick = viewModel::save,
        enabled = state.fields.none { it.error != null },
        modifier = Modifier.fillMaxWidth()
    ) {
        Text("保存到档案")
    }

    TextButton(onClick = viewModel::reset) {
        Text("重新采集")
    }
}

@Composable
private fun ConsentContent(
    state: CaptureState.Consent,
    viewModel: CaptureViewModel
) {
    val labels = state.piiTypes.map { type ->
        when (type) {
            "ID_CARD" -> "身份证号"
            "BANK_CARD" -> "银行卡号"
            "PHONE" -> "手机号"
            else -> type
        }
    }

    Text("检测到敏感信息", style = MaterialTheme.typography.titleLarge)
    Text(
        "包含：${labels.joinToString("、")}。原图不会上传，下面是将要发送给模型的脱敏文本：",
        style = MaterialTheme.typography.bodyMedium
    )
    Text(
        state.masked.take(300),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Button(
        onClick = viewModel::approveConsent,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text("上传脱敏文本")
    }
    OutlinedButton(
        onClick = viewModel::useOnDevice,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text("仅端侧识别")
    }
    TextButton(onClick = viewModel::reset) {
        Text("取消")
    }
}

@Composable
private fun SuggestionContent(
    state: CaptureState.Suggestions,
    viewModel: CaptureViewModel,
    onDone: (String) -> Unit
) {
    val allAdded = state.items.all { it.key in viewModel.addedSuggestionKeys }

    Text("AI 建议", style = MaterialTheme.typography.headlineSmall)
    Text(
        "发现 ${state.items.size} 条后续动作，确认后才会建提醒；不确认不会落库。",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    state.items.forEach { suggestion ->
        val added = suggestion.key in viewModel.addedSuggestionKeys
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(suggestion.title, style = MaterialTheme.typography.titleMedium)
                Text(suggestion.reason, style = MaterialTheme.typography.bodySmall)
                Text(
                    "${suggestionTypeLabel(suggestion.type)} · ${formatSuggestionTime(suggestion.triggerAt)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (added) {
                    Text("已添加", color = MaterialTheme.colorScheme.primary)
                } else {
                    Button(onClick = { viewModel.addSuggestion(suggestion) }) {
                        Text("添加提醒")
                    }
                }
            }
        }
    }

    Button(
        onClick = viewModel::addAllSuggestions,
        enabled = !allAdded,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(if (allAdded) "已全部添加" else "全部添加")
    }
    TextButton(onClick = { viewModel.finishSuggestions(onDone) }) {
        Text("完成")
    }
}

@Composable
private fun LocationPrompt(
    documentId: String,
    viewModel: CaptureViewModel,
    onDone: (String) -> Unit
) {
    var room by remember { mutableStateOf("") }
    var container by remember { mutableStateOf("") }
    var detail by remember { mutableStateOf("") }

    Text("已保存到档案", style = MaterialTheme.typography.titleLarge)
    Text(
        "原件放在哪？以后搜“合同放哪”能直接找到。",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    OutlinedTextField(
        value = room,
        onValueChange = { room = it },
        label = { Text("房间，如：书房") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = container,
        onValueChange = { container = it },
        label = { Text("容器，如：第二个抽屉") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = detail,
        onValueChange = { detail = it },
        label = { Text("细节，如：蓝色文件夹（可空）") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )

    Button(
        onClick = {
            viewModel.saveLocation(documentId, room, container, detail) { onDone(documentId) }
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Text("保存位置")
    }
    TextButton(onClick = { viewModel.skipLocation(documentId) { onDone(documentId) } }) {
        Text("跳过，稍后再记")
    }
}

private fun sourceLabel(source: Source): String = when (source) {
    Source.CAMERA -> "拍照"
    Source.GALLERY -> "相册"
    Source.SHARE -> "分享"
    Source.TEXT -> "文字输入"
    Source.FILE -> "文档导入"
}

private fun suggestionTypeLabel(type: ReminderType): String = when (type) {
    ReminderType.TIME -> "时间提醒"
    ReminderType.RIGHT -> "权益提醒"
    ReminderType.ACTION -> "行为提醒"
}

private val suggestionFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

private fun formatSuggestionTime(millis: Long): String =
    Instant.ofEpochMilli(millis)
        .atZone(ZoneId.systemDefault())
        .format(suggestionFormatter)
