package com.infoguard.app.core.reminder

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.infoguard.app.core.data.db.AppDatabase

class ReminderWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val reminderId = inputData.getString(KEY_REMINDER_ID) ?: return Result.success()
        val database = AppDatabase.get(applicationContext)
        val reminder = database.reminderDao().getById(reminderId) ?: return Result.success()
        if (reminder.status != "PENDING") return Result.success()

        NotificationHelper.show(applicationContext, reminder)
        database.reminderDao().updateStatus(reminderId, "NOTIFIED")
        return Result.success()
    }

    companion object {
        const val KEY_REMINDER_ID = "reminderId"
    }
}
