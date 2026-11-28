package com.infoguard.app.feature.detail

import android.content.Intent
import android.graphics.BitmapFactory
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.infoguard.app.BuildConfig
import com.infoguard.app.core.data.RepositoryProvider
import com.infoguard.app.core.data.db.AppDatabase
import com.infoguard.app.core.data.db.DocumentEntity
import com.infoguard.app.core.data.db.FieldEntity
import com.infoguard.app.core.data.db.LocationEntity
import com.infoguard.app.core.model.AccessAction
import com.infoguard.app.core.action.ActionSuggestion
import com.infoguard.app.core.field.ArchivePresenter
import com.infoguard.app.core.field.ArchiveStatusCalculator
import com.infoguard.app.core.field.EventState
import com.infoguard.app.core.field.ExpiryState
import com.infoguard.app.core.field.FieldType
import com.infoguard.app.core.field.KeyFact
import com.infoguard.app.core.model.ArchiveCategories
import com.infoguard.app.core.model.PrivacyLevel
import com.infoguard.app.core.model.ReminderType
import com.infoguard.app.core.model.Source
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

sealed interface DetailState {
    data object Loading : DetailState
    data class Content(
        val document: DocumentEntity,
        val fields: List<FieldEntity>,
        val summary: List<String>,
        val imageBytes: ByteArray?,
        val location: LocationEntity?
    ) : DetailState
    data class Error(val message: String) : DetailState
}

private val json = Json { ignoreUnknownKeys = true }

@Composable
fun DetailScreen(
    documentId: String?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val state by produceState<DetailState>(initialValue = DetailState.Loading, documentId) {
        val id = documentId
        if (id == null) {
            value = DetailState.Error("缺少档案 ID")
            return@produceState
        }
        value = try {
            val db = AppDatabase.get(context)
            val repository = RepositoryProvider.documentRepository(context)
            val document = db.documentDao().getById(id)
            if (document == null) {
                DetailState.Error("档案不存在")
            } else {
                val fields = db.fieldDao().list(id)
                val summary = runCatching {
                    json.decodeFromString(
                        ListSerializer(String.serializer()),
                        document.summary ?: "[]"
                    )
                }.getOrDefault(emptyList())
                val image = runCatching { repository.loadImage(document.imagePath) }.getOrNull()
                val location = repository.getLocation(document.locationId)
                DetailState.Content(document, fields, summary, image, location)
            }
        } catch (e: Exception) {
            DetailState.Error(e.message ?: "加载失败")
        }
    }

    when (val current = state) {
        is DetailState.Loading -> Text("加载中…", modifier = modifier.padding(24.dp))
        is DetailState.Error -> Text(
            current.message,
            modifier = modifier.padding(24.dp),
            color = MaterialTheme.colorScheme.error
        )
        is DetailState.Content -> {
            var unlocked by remember(current.document.id, current.document.privacyLevel) {
                mutableStateOf(current.document.privacyLevel != PrivacyLevel.SENSITIVE)
            }
            if (!unlocked) {
                SensitiveGate(onUnlock = { unlocked = true })
            } else {
                DetailContent(current, onBack, modifier)
            }
        }
    }
}

@Composable
private fun DetailContent(
    state: DetailState.Content,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember { RepositoryProvider.documentRepository(context) }

    LaunchedEffect(state.document.id) {
        repository.log(state.document.id, AccessAction.VIEW, "打开档案")
    }

    var privacy by remember(state.document.id) {
        mutableStateOf(state.document.privacyLevel)
    }

    var category by remember(state.document.id) {
        mutableStateOf(state.document.category ?: ArchiveCategories.OTHER)
    }
    var location by remember(state.document.id) { mutableStateOf(state.location) }
    var editingLocation by remember { mutableStateOf(false) }
    var room by remember { mutableStateOf("") }
    var container by remember { mutableStateOf("") }
    var detail by remember { mutableStateOf("") }
    var fieldValues by remember(state.fields) {
        mutableStateOf(state.fields.associate { it.id to it.value })
    }
    var fieldsSaved by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var showReminderConfirm by remember { mutableStateOf(false) }
    var reminderMessage by remember { mutableStateOf("") }
    var showAllFields by remember { mutableStateOf(false) }
    var suggestions by remember { mutableStateOf<List<ActionSuggestion>>(emptyList()) }
    var pendingAction by remember { mutableStateOf<ActionSuggestion?>(null) }

    LaunchedEffect(state.document.id, state.fields) {
        suggestions = repository.suggestionsFor(state.document.id)
    }

    val endDateValue = state.fields.firstOrNull { it.key == "endDate" }?.value
    val suggestedTrigger = remember(endDateValue) {
        endDateValue?.let { raw ->
            runCatching {
                LocalDate.parse(raw)
                    .minusDays(30)
                    .atTime(9, 0)
                    .atZone(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
            }.getOrNull()
        }
    }

    val image = remember(state.imageBytes) {
        state.imageBytes?.let { bytes ->
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }
    }

    val status = remember(state.fields, state.document.category) {
        ArchiveStatusCalculator.compute(
            category = state.document.category,
            fields = state.fields.associate {
                it.key to (it.normalizedValue ?: it.value)
            }
        )
    }

    val presentation = remember(state.document, state.fields, location, suggestions, status) {
        ArchivePresenter.present(
            document = state.document,
            fields = state.fields,
            location = location,
            actions = suggestions
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(state.document.title, style = MaterialTheme.typography.headlineSmall)
        Text(
            state.document.docType.name,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (status.state != ExpiryState.UNKNOWN) {
            Text(
                status.label,
                style = MaterialTheme.typography.titleSmall,
                color = when (status.state) {
                    ExpiryState.EXPIRED -> MaterialTheme.colorScheme.error
                    ExpiryState.EXPIRING -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }

        if (presentation.headline.isNotBlank() &&
            presentation.headline != state.document.title
        ) {
            Text(
                presentation.headline,
                style = MaterialTheme.typography.titleMedium
            )
        }

        if (presentation.keyFacts.isNotEmpty()) {
            Text("关键事实", style = MaterialTheme.typography.titleSmall)
            KeyFactsGrid(presentation.keyFacts)
        }

        if (presentation.actions.isNotEmpty()) {
            Text("下一步", style = MaterialTheme.typography.titleSmall)
            presentation.actions.forEach { action ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(action.title, style = MaterialTheme.typography.titleSmall)
                        Text(
                            action.reason,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = { pendingAction = action }) {
                            Text("添加提醒")
                        }
                    }
                }
            }
        }

        if (presentation.timeline.isNotEmpty()) {
            Text("时间线", style = MaterialTheme.typography.titleSmall)
            presentation.timeline.forEach { event ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        event.date?.toString().orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(event.label, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        when (event.state) {
                            EventState.DONE -> "已完成"
                            EventState.UPCOMING -> "待发生"
                            EventState.OVERDUE -> "已过期"
                            EventState.UNKNOWN -> ""
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = when (event.state) {
                            EventState.OVERDUE -> MaterialTheme.colorScheme.error
                            EventState.DONE -> MaterialTheme.colorScheme.onSurfaceVariant
                            else -> MaterialTheme.colorScheme.primary
                        }
                    )
                }
            }
        }

        Text("隐私等级：${privacyLabel(privacy)}", style = MaterialTheme.typography.titleMedium)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            items(PrivacyLevel.values().toList()) { level ->
                TextButton(
                    onClick = {
                        privacy = level
                        scope.launch {
                            repository.updatePrivacyLevel(state.document.id, level)
                            repository.log(
                                state.document.id,
                                AccessAction.EDIT,
                                "隐私等级改为 ${privacyLabel(level)}"
                            )
                        }
                    }
                ) {
                    Text(if (level == privacy) "✓ ${privacyLabel(level)}" else privacyLabel(level))
                }
            }
        }

        Text("归档分类：$category", style = MaterialTheme.typography.titleMedium)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            items(ArchiveCategories.all) { item ->
                TextButton(
                    onClick = {
                        category = item
                        scope.launch {
                            repository.updateCategory(state.document.id, item)
                            repository.log(state.document.id, AccessAction.EDIT, "分类改为 $item")
                        }
                    }
                ) {
                    Text(if (item == category) "✓ $item" else item)
                }
            }
        }

        Text(
            "存放位置：${locationText(location)}",
            style = MaterialTheme.typography.titleMedium
        )
        if (editingLocation) {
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
                    scope.launch {
                        location = repository.saveLocation(
                            documentId = state.document.id,
                            room = room.trim(),
                            container = container.trim(),
                            detail = detail.trim().ifBlank { null }
                        )
                        editingLocation = false
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("保存位置")
            }
            TextButton(onClick = { editingLocation = false }) {
                Text("取消")
            }
        } else {
            TextButton(
                onClick = {
                    room = location?.room.orEmpty()
                    container = location?.container.orEmpty()
                    detail = location?.detail.orEmpty()
                    editingLocation = true
                }
            ) {
                Text("记录 / 修改位置")
            }
            if (BuildConfig.DEBUG) {
                TextButton(
                    onClick = {
                        scope.launch {
                            location = repository.saveLocation(
                                documentId = state.document.id,
                                room = "书房",
                                container = "第二个抽屉",
                                detail = "蓝色文件夹"
                            )
                        }
                    }
                ) {
                    Text("填入示例位置（调试）")
                }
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
        } else if (state.document.source == Source.TEXT || state.document.source == Source.FILE) {
            Text("原文", style = MaterialTheme.typography.titleMedium)
            Text(
                state.document.ocrText.orEmpty().take(1200),
                style = MaterialTheme.typography.bodySmall
            )
        }

        Text("提醒", style = MaterialTheme.typography.titleMedium)
        if (suggestedTrigger != null) {
            Text(
                "建议：到期前 30 天（${formatTrigger(suggestedTrigger)}）提醒你确认续租",
                style = MaterialTheme.typography.bodyMedium
            )
            Button(
                onClick = { showReminderConfirm = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("创建到期提醒")
            }
        } else {
            Text(
                "这份档案没有可用的到期日，可以先用下面的测试提醒。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TextButton(
            onClick = {
                scope.launch {
                    repository.createReminder(
                        documentId = state.document.id,
                        type = ReminderType.TIME,
                        title = "${state.document.title}：测试提醒（2 分钟后）",
                        triggerAt = System.currentTimeMillis() + 2 * 60_000L,
                        note = "用于验证通知，2 分钟后触发｜原件位置：${locationText(location)}"
                    )
                    reminderMessage = "已创建测试提醒，2 分钟后通知"
                }
            }
        ) {
            Text("2 分钟后提醒（测试）")
        }
        TextButton(
            onClick = {
                scope.launch {
                    repository.createReminder(
                        documentId = state.document.id,
                        type = ReminderType.RIGHT,
                        title = "${state.document.title}：权益检查（7 天后）",
                        triggerAt = System.currentTimeMillis() + 7 * 24 * 60 * 60_000L,
                        note = "检查退换货/价保期限｜原件位置：${locationText(location)}"
                    )
                    reminderMessage = "已创建权益提醒（7 天后）"
                }
            }
        ) {
            Text("7 天后权益提醒（测试）")
        }
        TextButton(
            onClick = {
                scope.launch {
                    repository.createReminder(
                        documentId = state.document.id,
                        type = ReminderType.ACTION,
                        title = "${state.document.title}：开箱录像与备份（明天）",
                        triggerAt = System.currentTimeMillis() + 24 * 60 * 60_000L,
                        note = "开箱录像、备份重要文件｜原件位置：${locationText(location)}"
                    )
                    reminderMessage = "已创建行为提醒（明天）"
                }
            }
        ) {
            Text("明天行为提醒（测试）")
        }
        if (reminderMessage.isNotBlank()) {
            Text(
                reminderMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Text("AI 摘要", style = MaterialTheme.typography.titleMedium)
        if (state.summary.isEmpty()) {
            Text("暂无摘要", style = MaterialTheme.typography.bodyMedium)
        } else {
            state.summary.forEach { line ->
                Text("· $line", style = MaterialTheme.typography.bodyMedium)
            }
        }

        Text("结构化字段（可修改）", style = MaterialTheme.typography.titleMedium)
        TextButton(onClick = { showAllFields = !showAllFields }) {
            Text("全部字段（${state.fields.size}）${if (showAllFields) " ▲" else " ▼"}")
        }
        if (showAllFields) {
            if (state.fields.isEmpty()) {
                Text("暂无字段", style = MaterialTheme.typography.bodyMedium)
            } else {
                state.fields.forEach { field ->
                    OutlinedTextField(
                        value = fieldValues[field.id] ?: "",
                        onValueChange = { value ->
                            fieldValues = fieldValues + (field.id to value)
                            fieldsSaved = false
                        },
                        label = { Text(field.label) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Button(
                    onClick = {
                        scope.launch {
                            state.fields.forEach { field ->
                                val newValue = fieldValues[field.id] ?: field.value
                                if (newValue != field.value) {
                                    repository.updateField(
                                        field.id,
                                        newValue,
                                        FieldType.fromName(field.fieldType)
                                    )
                                }
                            }
                            repository.log(state.document.id, AccessAction.EDIT, "修改结构化字段")
                            fieldsSaved = true
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("保存字段")
                }
                if (fieldsSaved) {
                    Text(
                        "字段已保存",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Button(
            onClick = {
                scope.launch {
                    runCatching {
                        val file = repository.exportDocument(context, state.document.id)
                        repository.log(state.document.id, AccessAction.EXPORT, "导出 zip")
                        val uri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            file
                        )
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/zip"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, "导出档案"))
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("导出档案（zip）")
        }

        TextButton(onClick = { showDelete = true }) {
            Text("删除档案", color = MaterialTheme.colorScheme.error)
        }
    }

    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("删除这份档案？") },
            text = { Text("删除后首页不再显示；本机加密文件不会立刻销毁。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDelete = false
                        scope.launch {
                            repository.log(state.document.id, AccessAction.DELETE, "删除档案")
                            repository.delete(state.document.id)
                            onBack()
                        }
                    }
                ) {
                    Text("删除")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDelete = false }) {
                    Text("取消")
                }
            }
        )
    }

    pendingAction?.let { action ->
        AlertDialog(
            onDismissRequest = { pendingAction = null },
            title = { Text("添加提醒？") },
            text = { Text("${action.title}\n\n${action.reason}") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingAction = null
                        scope.launch {
                            repository.createReminder(
                                documentId = state.document.id,
                                type = action.type,
                                title = action.title,
                                triggerAt = action.triggerAt,
                                note = action.reason
                            )
                            suggestions = repository.suggestionsFor(state.document.id)
                            reminderMessage = "已添加提醒"
                        }
                    }
                ) {
                    Text("添加")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingAction = null }) {
                    Text("取消")
                }
            }
        )
    }

    if (showReminderConfirm && suggestedTrigger != null) {        AlertDialog(
            onDismissRequest = { showReminderConfirm = false },
            title = { Text("创建提醒？") },
            text = {
                Text(
                    "将在 ${formatTrigger(suggestedTrigger)} 提醒你：合同到期前 30 天，需确认是否续租。"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showReminderConfirm = false
                        scope.launch {
                            repository.createReminder(
                                documentId = state.document.id,
                                type = ReminderType.TIME,
                                title = "${state.document.title}：到期前 30 天",
                                triggerAt = suggestedTrigger,
                                note = "到期日 ${endDateValue.orEmpty()}｜原件位置：${locationText(location)}"
                            )
                            reminderMessage = "已创建到期提醒"
                        }
                    }
                ) {
                    Text("创建提醒")
                }
            },
            dismissButton = {
                TextButton(onClick = { showReminderConfirm = false }) {
                    Text("取消")
                }
            }
        )
    }
}

private fun locationText(location: LocationEntity?): String {
    if (location == null) return "未记录"
    return listOfNotNull(location.room, location.container, location.detail)
        .filter { it.isNotBlank() }
        .joinToString(" · ")
        .ifBlank { "未记录" }
}

private val triggerFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

private fun formatTrigger(millis: Long): String =
    Instant.ofEpochMilli(millis)
        .atZone(ZoneId.systemDefault())
        .format(triggerFormatter)

private fun privacyLabel(level: PrivacyLevel): String = when (level) {
    PrivacyLevel.NORMAL -> "普通"
    PrivacyLevel.IMPORTANT -> "重要"
    PrivacyLevel.SENSITIVE -> "敏感"
}

@Composable
private fun KeyFactsGrid(facts: List<KeyFact>) {
    facts.chunked(2).forEach { row ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            row.forEach { fact ->
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        fact.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(fact.display, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (row.size == 1) {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SensitiveGate(onUnlock: () -> Unit) {
    val context = LocalContext.current
    var message by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("敏感档案", style = MaterialTheme.typography.headlineSmall)
        Text(
            "这份档案可能包含身份证、金融、合同等敏感信息，需要验证身份后查看。",
            style = MaterialTheme.typography.bodyMedium
        )
        Button(
            onClick = {
                val activity = context as? FragmentActivity
                if (activity == null) {
                    message = "当前环境不支持生物识别"
                    return@Button
                }
                val prompt = BiometricPrompt(
                    activity,
                    ContextCompat.getMainExecutor(context),
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(
                            result: BiometricPrompt.AuthenticationResult
                        ) {
                            onUnlock()
                        }

                        override fun onAuthenticationError(
                            errorCode: Int,
                            errString: CharSequence
                        ) {
                            message = errString.toString()
                        }

                        override fun onAuthenticationFailed() {
                            message = "验证失败，请重试"
                        }
                    }
                )
                prompt.authenticate(
                    BiometricPrompt.PromptInfo.Builder()
                        .setTitle("查看敏感档案")
                        .setSubtitle("请验证指纹、人脸或锁屏密码")
                        .setAllowedAuthenticators(
                            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                                BiometricManager.Authenticators.DEVICE_CREDENTIAL
                        )
                        .build()
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("验证身份")
        }
        if (message.isNotBlank()) {
            Text(message, color = MaterialTheme.colorScheme.error)
        }
        if (BuildConfig.DEBUG) {
            TextButton(onClick = onUnlock) {
                Text("调试解锁（仅 debug）")
            }
        }
    }
}
