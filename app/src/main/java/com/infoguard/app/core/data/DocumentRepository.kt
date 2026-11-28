package com.infoguard.app.core.data

import android.content.Context
import androidx.work.WorkManager
import com.infoguard.app.core.action.ActionSuggestion
import com.infoguard.app.core.action.ActionSuggestionEngine
import com.infoguard.app.core.ai.Extraction
import com.infoguard.app.core.field.FieldNormalizer
import com.infoguard.app.core.field.FieldType
import com.infoguard.app.core.data.db.AccessLogDao
import com.infoguard.app.core.data.db.AccessLogEntity
import com.infoguard.app.core.data.db.DocumentDao
import com.infoguard.app.core.data.db.DocumentEntity
import com.infoguard.app.core.data.db.FieldDao
import com.infoguard.app.core.data.db.FieldEntity
import com.infoguard.app.core.data.db.LocationDao
import com.infoguard.app.core.data.db.LocationEntity
import com.infoguard.app.core.data.db.ReminderDao
import com.infoguard.app.core.data.db.ReminderEntity
import com.infoguard.app.core.data.file.EncryptedFileStore
import com.infoguard.app.core.model.AccessAction
import com.infoguard.app.core.model.ArchiveCategories
import com.infoguard.app.core.model.CategoryTemplates
import com.infoguard.app.core.model.DocStatus
import com.infoguard.app.core.model.PrivacyLevel
import com.infoguard.app.core.model.ReminderType
import com.infoguard.app.core.model.Source
import com.infoguard.app.core.reminder.ReminderPlanner
import com.infoguard.app.core.reminder.ReminderScheduler
import com.infoguard.app.core.search.SearchEntry
import com.infoguard.app.core.search.SearchRanker
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.json.JSONArray
import org.json.JSONObject

class DocumentRepository(
    private val appContext: Context,
    private val documentDao: DocumentDao,
    private val fieldDao: FieldDao,
    private val locationDao: LocationDao,
    private val reminderDao: ReminderDao,
    private val accessLogDao: AccessLogDao,
    private val fileStore: EncryptedFileStore
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun observeDocuments(): Flow<List<DocumentEntity>> = documentDao.observeAll()

    fun observeDocument(id: String): Flow<DocumentEntity?> = documentDao.observeById(id)

    fun observeFields(documentId: String): Flow<List<FieldEntity>> = fieldDao.observeFor(documentId)

    fun search(query: String): Flow<List<DocumentEntity>> {
        if (query.isBlank()) return observeDocuments()
        return searchIndex().map { entries -> SearchRanker.rank(entries, query) }
    }

    private fun searchIndex(): Flow<List<SearchEntry>> = combine(
        documentDao.observeAll(),
        fieldDao.observeAll(),
        locationDao.observeAll()
    ) { documents, fields, locations ->
        val fieldsByDocument = fields.groupBy { it.documentId }
        val locationsById = locations.associateBy { it.id }
        documents.map { document ->
            SearchEntry(
                document = document,
                fields = fieldsByDocument[document.id].orEmpty(),
                location = document.locationId?.let { locationsById[it] }
            )
        }
    }

    fun observeLocations(): Flow<List<LocationEntity>> = locationDao.observeAll()

    fun observeFields(): Flow<List<com.infoguard.app.core.data.db.FieldEntity>> = fieldDao.observeAll()

    fun observeReminders(): Flow<List<ReminderEntity>> = reminderDao.observeAll()

    suspend fun createReminder(
        documentId: String,
        type: ReminderType,
        title: String,
        triggerAt: Long,
        note: String?
    ): ReminderEntity {
        val reminder = ReminderEntity(
            id = UUID.randomUUID().toString(),
            documentId = documentId,
            type = type,
            title = title,
            triggerAt = triggerAt,
            repeatRule = null,
            status = "PENDING",
            note = note,
            createdAt = System.currentTimeMillis()
        )
        reminderDao.upsert(reminder)
        ReminderScheduler.schedule(appContext, reminder.id, triggerAt)
        return reminder
    }

    suspend fun updateReminderStatus(reminderId: String, status: String) {
        reminderDao.updateStatus(reminderId, status)
        if (status != "PENDING") {
            ReminderScheduler.cancel(appContext, reminderId)
        }
    }

    suspend fun snoozeReminder(reminderId: String, minutes: Int) {
        val triggerAt = System.currentTimeMillis() + minutes * 60_000L
        reminderDao.reschedule(reminderId, triggerAt)
        ReminderScheduler.schedule(appContext, reminderId, triggerAt)
    }

    suspend fun deleteReminder(reminderId: String) {
        ReminderScheduler.cancel(appContext, reminderId)
        reminderDao.deleteById(reminderId)
    }

    suspend fun deleteCompletedReminders() {
        reminderDao.deleteCompleted()
    }

    suspend fun autoCreateRemindersFor(documentId: String): Int {
        val document = documentDao.getById(documentId) ?: return 0
        val fields = fieldDao.list(documentId)
        val location = getLocation(document.locationId)
        var count = 0
        ReminderPlanner.plan(document, fields, location).forEach { plan ->
            if (reminderDao.countByTitle(documentId, plan.title) == 0) {
                createReminder(documentId, plan.type, plan.title, plan.triggerAt, plan.note)
                count++
            }
        }
        return count
    }

    suspend fun suggestionsFor(documentId: String): List<ActionSuggestion> {
        val document = documentDao.getById(documentId) ?: return emptyList()
        val fields = fieldDao.list(documentId)
        val location = getLocation(document.locationId)
        val existing = reminderDao.listForDocument(documentId)
        return ActionSuggestionEngine.suggest(document, fields, location)
            .filter { suggestion ->
                existing.none {
                    it.title == suggestion.title || it.triggerAt == suggestion.triggerAt
                }
            }
    }

    suspend fun autoCreateReminders(): Int {
        var count = 0
        documentDao.getAllActive().forEach { document ->
            count += autoCreateRemindersFor(document.id)
        }
        return count
    }

    suspend fun getLocation(locationId: String?): LocationEntity? =
        locationId?.let { locationDao.get(it) }

    suspend fun updateField(fieldId: String, value: String, type: FieldType) {
        val normalized = FieldNormalizer.normalize(type, value)
        fieldDao.updateValue(
            id = fieldId,
            value = value,
            normalized = normalized.value.takeIf { normalized.error == null },
            type = type.name
        )
    }

    suspend fun delete(documentId: String) {
        documentDao.softDelete(documentId, System.currentTimeMillis())
    }

    suspend fun exportDocument(context: Context, documentId: String): java.io.File {
        val document = documentDao.getById(documentId) ?: error("档案不存在")
        val fields = fieldDao.list(documentId)
        val location = getLocation(document.locationId)

        val info = JSONObject().apply {
            put("id", document.id)
            put("title", document.title)
            put("category", document.category)
            put("docType", document.docType.name)
            put("privacyLevel", document.privacyLevel.name)
            put("createdAt", document.createdAt)
            put("updatedAt", document.updatedAt)
            put("summary", document.summary)
            put("fields", JSONArray().apply {
                fields.forEach { field ->
                    put(JSONObject().apply {
                        put("key", field.key)
                        put("label", field.label)
                        put("value", field.value)
                        put("confidence", field.confidence)
                    })
                }
            })
            location?.let {
                put("location", JSONObject().apply {
                    put("room", it.room)
                    put("container", it.container)
                    put("detail", it.detail)
                })
            }
        }

        val directory = java.io.File(context.cacheDir, "exports").apply { mkdirs() }
        val file = java.io.File(directory, "infoguard_${document.id.take(8)}.zip")
        ZipOutputStream(file.outputStream().buffered()).use { zip ->
            zip.putNextEntry(ZipEntry("info.json"))
            zip.write(info.toString(2).toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            val image = runCatching { fileStore.read(document.imagePath) }.getOrNull()
            if (image != null) {
                zip.putNextEntry(ZipEntry("original.jpg"))
                zip.write(image)
                zip.closeEntry()
            }
        }
        return file
    }

    suspend fun createDocument(
        imageBytes: ByteArray,
        source: Source,
        ocrText: String,
        extraction: Extraction,
        title: String
    ): String {
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val imagePath = if (imageBytes.isNotEmpty()) {
            val path = "docs/$id/original.enc"
            fileStore.save(path, imageBytes)
            path
        } else {
            ""
        }

        documentDao.upsert(
            DocumentEntity(
                id = id,
                docType = extraction.docType,
                title = title.ifBlank { extraction.title.ifBlank { "未命名档案" } },
                source = source,
                imagePath = imagePath,
                ocrText = ocrText,
                summary = json.encodeToString(extraction.summary),
                rawJson = null,
                privacyLevel = extraction.privacyLevel,
                category = extraction.category ?: ArchiveCategories.fromDocType(extraction.docType),
                locationId = null,
                status = DocStatus.ACTIVE,
                createdAt = now,
                updatedAt = now
            )
        )

        fieldDao.insertAll(
            extraction.fields
                .filter { it.value.isNotBlank() }
                .mapIndexed { index, field ->
                    val category = extraction.category
                        ?: ArchiveCategories.fromDocType(extraction.docType)
                    val spec = CategoryTemplates.fields(category)
                        .firstOrNull { it.key == field.key }
                    val type = spec?.type ?: FieldType.TEXT
                    val normalized = when (type) {
                        FieldType.ENUM -> FieldNormalizer.normalizeEnum(
                            field.value,
                            spec?.options.orEmpty()
                        )

                        else -> FieldNormalizer.normalize(type, field.value)
                    }
                    FieldEntity(
                        id = UUID.randomUUID().toString(),
                        documentId = id,
                        key = field.key,
                        label = field.label,
                        value = if (normalized.error == null) normalized.value else field.value,
                        fieldType = type.name,
                        normalizedValue = normalized.value.takeIf { normalized.error == null },
                        confidence = field.confidence,
                        orderIndex = index,
                        editedByUser = false
                    )
                }
        )

        log(id, AccessAction.EDIT, "采集并保存")
        return id
    }

    suspend fun loadImage(imagePath: String): ByteArray =
        if (imagePath.isBlank()) ByteArray(0) else fileStore.read(imagePath)

    suspend fun updateCategory(documentId: String, category: String) {
        documentDao.updateCategory(documentId, category, System.currentTimeMillis())
    }

    suspend fun updatePrivacyLevel(documentId: String, level: PrivacyLevel) {
        documentDao.updatePrivacyLevel(documentId, level, System.currentTimeMillis())
    }

    fun observeAccessLogs(): Flow<List<AccessLogEntity>> = accessLogDao.observeRecent(50)

    suspend fun clearAccessLogs() {
        accessLogDao.clear()
    }

    suspend fun clearAllData() {
        documentDao.clearAll()
        fieldDao.clearAll()
        reminderDao.clearAll()
        locationDao.clearAll()
        accessLogDao.clear()
        java.io.File(appContext.filesDir, "docs").deleteRecursively()
        WorkManager.getInstance(appContext).cancelAllWork()
    }

    suspend fun reclassifyUncategorized() {
        documentDao.getWithoutCategory().forEach { document ->
            val category = ArchiveCategories.classify(document.ocrText.orEmpty(), document.docType)
            documentDao.updateCategory(document.id, category, System.currentTimeMillis())
        }
    }

    suspend fun reclassifyAll() {
        documentDao.getAllActive().forEach { document ->
            val category = ArchiveCategories.classify(document.ocrText.orEmpty(), document.docType)
            documentDao.updateCategory(document.id, category, System.currentTimeMillis())
        }
    }

    suspend fun saveLocation(documentId: String, room: String, container: String, detail: String?): LocationEntity {
        val now = System.currentTimeMillis()
        val location = LocationEntity(
            id = UUID.randomUUID().toString(),
            room = room,
            container = container,
            detail = detail,
            createdAt = now
        )
        locationDao.upsert(location)
        documentDao.attachLocation(documentId, location.id, now)
        return location
    }

    suspend fun log(documentId: String?, action: AccessAction, detail: String? = null) {
        accessLogDao.insert(
            AccessLogEntity(
                id = UUID.randomUUID().toString(),
                documentId = documentId,
                action = action,
                at = System.currentTimeMillis(),
                detail = detail
            )
        )
    }
}
