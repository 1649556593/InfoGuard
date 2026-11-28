package com.infoguard.app.feature.reminders

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.infoguard.app.core.data.db.ReminderEntity
import com.infoguard.app.core.model.ReminderType
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val timeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")

@Composable
fun RemindersScreen(
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val viewModel: RemindersViewModel = viewModel()
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()

    var showCompleted by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ReminderEntity?>(null) }
    var confirmClearCompleted by remember { mutableStateOf(false) }

    val active = reminders.filter {
        it.status == "PENDING" || it.status == "NOTIFIED" || it.status == "SNOOZED"
    }
    val completed = reminders.filter {
        it.status == "DONE" || it.status == "CANCELLED"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        Text("提醒", style = MaterialTheme.typography.headlineMedium)
        Text(
            "时间提醒 / 权益提醒 / 行为提醒",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))

        Button(onClick = viewModel::createTestReminder) {
            Text("2 分钟后提醒我（测试）")
        }
        if (viewModel.message.isNotBlank()) {
            Text(
                viewModel.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (active.isEmpty()) {
                item {
                    Text(
                        "没有待提醒。去档案详情里看 AI 建议，或点上面的测试按钮。",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                items(active, key = { it.id }) { reminder ->
                    ReminderCard(
                        reminder = reminder,
                        onClick = { onOpen(reminder.documentId) },
                        onDone = { viewModel.markDone(reminder.id) },
                        onSnooze = { viewModel.snooze(reminder.id) },
                        onDelete = { pendingDelete = reminder }
                    )
                }
            }

            if (completed.isNotEmpty()) {
                item {
                    TextButton(onClick = { showCompleted = !showCompleted }) {
                        Text(
                            "已完成/已取消（${completed.size}）${if (showCompleted) " ▲" else " ▼"}"
                        )
                    }
                }
                if (showCompleted) {
                    items(completed, key = { it.id }) { reminder ->
                        ReminderCard(
                            reminder = reminder,
                            onClick = { onOpen(reminder.documentId) },
                            onDone = null,
                            onSnooze = null,
                            onDelete = { pendingDelete = reminder }
                        )
                    }
                    item {
                        TextButton(onClick = { confirmClearCompleted = true }) {
                            Text("清空已完成")
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { reminder ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除这条提醒？") },
            text = { Text("「${reminder.title}」会从提醒列表删除，不再调度通知。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.delete(reminder.id)
                        pendingDelete = null
                    }
                ) {
                    Text("删除")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("取消")
                }
            }
        )
    }

    if (confirmClearCompleted) {
        AlertDialog(
            onDismissRequest = { confirmClearCompleted = false },
            title = { Text("清空已完成？") },
            text = { Text("所有已完成/已取消的提醒会被删除。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearCompleted()
                        confirmClearCompleted = false
                    }
                ) {
                    Text("清空")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearCompleted = false }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
private fun ReminderCard(
    reminder: ReminderEntity,
    onClick: () -> Unit,
    onDone: (() -> Unit)?,
    onSnooze: (() -> Unit)?,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(reminder.title, style = MaterialTheme.typography.titleMedium)
            Text(
                "${typeLabel(reminder.type)} · ${formatTime(reminder.triggerAt)} · ${statusLabel(reminder.status)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row {
                if (onDone != null) {
                    TextButton(onClick = onDone) { Text("完成") }
                }
                if (onSnooze != null) {
                    TextButton(onClick = onSnooze) { Text("稍后 10 分钟") }
                }
                TextButton(onClick = onDelete) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

private fun typeLabel(type: ReminderType): String = when (type) {
    ReminderType.TIME -> "时间提醒"
    ReminderType.RIGHT -> "权益提醒"
    ReminderType.ACTION -> "行为提醒"
}

private fun statusLabel(status: String): String = when (status) {
    "PENDING" -> "待提醒"
    "NOTIFIED" -> "已提醒"
    "DONE" -> "已完成"
    "SNOOZED" -> "已稍后"
    "CANCELLED" -> "已取消"
    else -> status
}

private fun formatTime(millis: Long): String =
    Instant.ofEpochMilli(millis)
        .atZone(ZoneId.systemDefault())
        .format(timeFormatter)
