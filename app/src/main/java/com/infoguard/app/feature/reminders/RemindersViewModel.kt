package com.infoguard.app.feature.reminders

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.infoguard.app.core.data.RepositoryProvider
import com.infoguard.app.core.data.db.ReminderEntity
import com.infoguard.app.core.model.ReminderType
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RemindersViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = RepositoryProvider.documentRepository(application)

    val reminders: StateFlow<List<ReminderEntity>> = repository.observeReminders()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    var message by mutableStateOf("")
        private set

    private var latestDocumentId: String? = null

    init {
        viewModelScope.launch {
            latestDocumentId = repository.observeDocuments().first().firstOrNull()?.id
        }
    }

    fun createTestReminder() {
        val documentId = latestDocumentId
        if (documentId == null) {
            message = "还没有档案，先去采集一份"
            return
        }
        viewModelScope.launch {
            repository.createReminder(
                documentId = documentId,
                type = ReminderType.TIME,
                title = "测试提醒：2 分钟后",
                triggerAt = System.currentTimeMillis() + 2 * 60_000L,
                note = "S3 测试入口"
            )
            message = "已创建，2 分钟后会收到通知"
        }
    }

    fun markDone(reminderId: String) {
        viewModelScope.launch { repository.updateReminderStatus(reminderId, "DONE") }
    }

    fun snooze(reminderId: String) {
        viewModelScope.launch { repository.snoozeReminder(reminderId, 10) }
    }

    fun delete(reminderId: String) {
        viewModelScope.launch { repository.deleteReminder(reminderId) }
    }

    fun clearCompleted() {
        viewModelScope.launch { repository.deleteCompletedReminders() }
    }
}
