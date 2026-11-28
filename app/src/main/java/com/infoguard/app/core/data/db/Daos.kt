package com.infoguard.app.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentDao {

    @Query("SELECT * FROM documents WHERE status != 'DELETED' ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DocumentEntity?

    @Query("SELECT * FROM documents WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<DocumentEntity?>

    @Query("""
        SELECT DISTINCT d.* FROM documents d
        LEFT JOIN fields f ON f.documentId = d.id
        LEFT JOIN locations l ON l.id = d.locationId
        WHERE d.status != 'DELETED' AND (
            d.title LIKE '%' || :query || '%' OR
            d.ocrText LIKE '%' || :query || '%' OR
            f.value LIKE '%' || :query || '%' OR
            l.room LIKE '%' || :query || '%' OR
            l.container LIKE '%' || :query || '%' OR
            l.detail LIKE '%' || :query || '%'
        )
        ORDER BY d.updatedAt DESC
    """)
    fun search(query: String): Flow<List<DocumentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DocumentEntity)

    @Query("UPDATE documents SET status = 'DELETED', updatedAt = :at WHERE id = :id")
    suspend fun softDelete(id: String, at: Long)

    @Query("UPDATE documents SET locationId = :locationId, updatedAt = :at WHERE id = :id")
    suspend fun attachLocation(id: String, locationId: String?, at: Long)

    @Query("SELECT * FROM documents WHERE category IS NULL AND status != 'DELETED'")
    suspend fun getWithoutCategory(): List<DocumentEntity>

    @Query("SELECT * FROM documents WHERE status != 'DELETED'")
    suspend fun getAllActive(): List<DocumentEntity>

    @Query("UPDATE documents SET category = :category, updatedAt = :at WHERE id = :id")
    suspend fun updateCategory(id: String, category: String, at: Long)

    @Query("UPDATE documents SET privacyLevel = :level, updatedAt = :at WHERE id = :id")
    suspend fun updatePrivacyLevel(id: String, level: com.infoguard.app.core.model.PrivacyLevel, at: Long)

    @Query("DELETE FROM documents")
    suspend fun clearAll()

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun hardDelete(id: String)
}

@Dao
interface FieldDao {

    @Query("SELECT * FROM fields WHERE documentId = :documentId ORDER BY orderIndex")
    suspend fun list(documentId: String): List<FieldEntity>

    @Query("SELECT * FROM fields WHERE documentId = :documentId ORDER BY orderIndex")
    fun observeFor(documentId: String): Flow<List<FieldEntity>>

    @Query("SELECT * FROM fields")
    fun observeAll(): Flow<List<FieldEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<FieldEntity>)

    @Query("DELETE FROM fields WHERE documentId = :documentId")
    suspend fun deleteFor(documentId: String)

    @Query("UPDATE fields SET value = :value, normalizedValue = :normalized, fieldType = :type, editedByUser = 1 WHERE id = :id")
    suspend fun updateValue(id: String, value: String, normalized: String?, type: String)

    @Query("DELETE FROM fields")
    suspend fun clearAll()
}

@Dao
interface ReminderDao {

    @Query("SELECT * FROM reminders WHERE status = 'PENDING' ORDER BY triggerAt")
    fun observePending(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders ORDER BY triggerAt")
    fun observeAll(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE status = 'PENDING' AND triggerAt BETWEEN :from AND :to")
    suspend fun pendingBetween(from: Long, to: Long): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ReminderEntity?

    @Query("SELECT COUNT(*) FROM reminders WHERE documentId = :documentId AND title = :title")
    suspend fun countByTitle(documentId: String, title: String): Int

    @Query("SELECT * FROM reminders WHERE documentId = :documentId")
    suspend fun listForDocument(documentId: String): List<ReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ReminderEntity)

    @Query("UPDATE reminders SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: String, status: String)

    @Query("UPDATE reminders SET triggerAt = :at, status = 'PENDING' WHERE id = :id")
    suspend fun reschedule(id: String, at: Long)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM reminders WHERE status IN ('DONE', 'CANCELLED')")
    suspend fun deleteCompleted()

    @Query("DELETE FROM reminders")
    suspend fun clearAll()
}

@Dao
interface LocationDao {

    @Query("SELECT * FROM locations WHERE id = :id LIMIT 1")
    suspend fun get(id: String): LocationEntity?

    @Query("SELECT * FROM locations")
    fun observeAll(): Flow<List<LocationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LocationEntity)

    @Query("DELETE FROM locations")
    suspend fun clearAll()
}

@Dao
interface AccessLogDao {

    @Query("SELECT * FROM access_logs ORDER BY at DESC LIMIT :limit")
    fun observeRecent(limit: Int = 100): Flow<List<AccessLogEntity>>

    @Insert
    suspend fun insert(entity: AccessLogEntity)

    @Query("DELETE FROM access_logs")
    suspend fun clear()
}
