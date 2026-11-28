package com.infoguard.app.core.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.infoguard.app.core.data.RepositoryProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getStringExtra(EXTRA_REMINDER_ID) ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repository = RepositoryProvider.documentRepository(context)
                when (intent.action) {
                    ACTION_DONE -> repository.updateReminderStatus(reminderId, "DONE")
                    ACTION_SNOOZE -> repository.snoozeReminder(reminderId, 10)
                }
                NotificationManagerCompat.from(context).cancel(reminderId.hashCode())
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_DONE = "com.infoguard.app.ACTION_REMINDER_DONE"
        const val ACTION_SNOOZE = "com.infoguard.app.ACTION_REMINDER_SNOOZE"
        const val EXTRA_REMINDER_ID = "reminderId"
    }
}
