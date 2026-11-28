package com.infoguard.app.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.infoguard.app.core.data.RepositoryProvider
import com.infoguard.app.core.data.db.AccessLogEntity
import com.infoguard.app.core.model.AccessAction
import com.infoguard.app.core.settings.SecureSettings
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val settings = remember { SecureSettings(context) }
    val repository = remember { RepositoryProvider.documentRepository(context) }
    val scope = rememberCoroutineScope()

    var apiKey by remember { mutableStateOf(settings.apiKey) }
    var baseUrl by remember { mutableStateOf(settings.baseUrl) }
    var model by remember { mutableStateOf(settings.model) }
    var localOnly by remember { mutableStateOf(settings.localOnly) }
    var askBeforeUpload by remember { mutableStateOf(settings.askBeforeUpload) }
    var saved by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val logs by repository.observeAccessLogs()
        .collectAsStateWithLifecycle(initialValue = emptyList())

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("设置", style = MaterialTheme.typography.headlineMedium)

        Text(
            "数据流向：图片默认不出手机；只有开启云端时，才把脱敏后的文本发给模型，并在保存前由你确认。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Switch(
                checked = localOnly,
                onCheckedChange = {
                    localOnly = it
                    saved = false
                }
            )
            Text("仅端侧模式（不联网）")
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Switch(
                checked = askBeforeUpload,
                onCheckedChange = {
                    askBeforeUpload = it
                    saved = false
                }
            )
            Text("上传前询问（身份证/银行卡/手机号）")
        }

        OutlinedTextField(
            value = apiKey,
            onValueChange = {
                apiKey = it
                saved = false
            },
            label = { Text("云端 API Key") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = baseUrl,
            onValueChange = {
                baseUrl = it
                saved = false
            },
            label = { Text("Base URL") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = model,
            onValueChange = {
                model = it
                saved = false
            },
            label = { Text("模型名称") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                settings.apiKey = apiKey
                settings.baseUrl = baseUrl
                settings.model = model
                settings.localOnly = localOnly
                settings.askBeforeUpload = askBeforeUpload
                saved = true
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("保存设置")
        }

        if (saved) {
            Text(
                "已保存。当前：${if (localOnly) "仅端侧" else if (apiKey.isBlank()) "端侧（未配置 Key）" else "端侧 OCR + 云端结构化"}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        HorizontalDivider()

        Text("访问日志", style = MaterialTheme.typography.titleMedium)
        Text(
            "查看、修改、导出、删除都会留痕；只存在本机，可随时清空。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (logs.isEmpty()) {
            Text("暂无访问记录", style = MaterialTheme.typography.bodySmall)
        } else {
            logs.take(8).forEach { log ->
                AccessLogRow(log)
            }
            if (logs.size > 8) {
                Text("仅显示最近 8 条，共 ${logs.size} 条", style = MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick = { scope.launch { repository.clearAccessLogs() } }) {
                Text("清空访问日志")
            }
        }

        HorizontalDivider()

        Text("数据管理", style = MaterialTheme.typography.titleMedium)
        Text(
            "清除全部数据会删除档案、字段、位置、提醒、访问日志和本机加密文件，不可恢复。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(
            onClick = { showClearConfirm = true },
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("清除全部数据")
        }

        Text(
            "Key 使用 Android Keystore 加密后保存在本机，不写入源码，也不会上传。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("清除全部数据？") },
            text = { Text("档案、提醒、位置、访问日志和本机加密文件都会删除，无法恢复。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        scope.launch { repository.clearAllData() }
                    }
                ) {
                    Text("确认清除")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
private fun AccessLogRow(log: AccessLogEntity) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "${actionLabel(log.action)} · ${log.detail.orEmpty()}",
                style = MaterialTheme.typography.bodyMedium
            )
        }
        Text(
            formatLogTime(log.at),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun actionLabel(action: AccessAction): String = when (action) {
    AccessAction.VIEW -> "查看"
    AccessAction.EDIT -> "修改"
    AccessAction.EXPORT -> "导出"
    AccessAction.DELETE -> "删除"
    AccessAction.SHARE -> "分享"
}

private val logFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")

private fun formatLogTime(millis: Long): String =
    Instant.ofEpochMilli(millis)
        .atZone(ZoneId.systemDefault())
        .format(logFormatter)
