package com.infoguard.app.core.data

import android.content.Context
import com.infoguard.app.core.data.db.AppDatabase
import com.infoguard.app.core.data.file.EncryptedFileStore

object RepositoryProvider {

    fun documentRepository(context: Context): DocumentRepository {
        val appContext = context.applicationContext
        val db = AppDatabase.get(appContext)
        return DocumentRepository(
            appContext = appContext,
            documentDao = db.documentDao(),
            fieldDao = db.fieldDao(),
            locationDao = db.locationDao(),
            reminderDao = db.reminderDao(),
            accessLogDao = db.accessLogDao(),
            fileStore = EncryptedFileStore(appContext)
        )
    }
}
