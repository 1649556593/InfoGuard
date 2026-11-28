package com.infoguard.app.core.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.infoguard.app.core.model.AccessAction
import com.infoguard.app.core.model.DocStatus
import com.infoguard.app.core.model.DocType
import com.infoguard.app.core.model.PrivacyLevel
import com.infoguard.app.core.model.ReminderType
import com.infoguard.app.core.model.Source

@Entity(tableName = "locations")
data class LocationEntity(
    @PrimaryKey val id: String,
    val room: String,
    val container: String,
    val detail: String?,
    val createdAt: Long
)

@Entity(
    tableName = "documents",
    foreignKeys = [
        ForeignKey(
            entity = LocationEntity::class,
            parentColumns = ["id"],
            childColumns = ["locationId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("locationId"), Index("updatedAt"), Index("docType")]
)
data class DocumentEntity(
    @PrimaryKey val id: String,
    val docType: DocType,
    val title: String,
    val source: Source,
    val imagePath: String,
    val ocrText: String?,
    val summary: String?,
    val rawJson: String?,
    val privacyLevel: PrivacyLevel,
    val category: String?,
    val locationId: String?,
    val status: DocStatus,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "fields",
    foreignKeys = [
        ForeignKey(
            entity = DocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("documentId"), Index(value = ["documentId", "key"], unique = true)]
)
data class FieldEntity(
    @PrimaryKey val id: String,
    val documentId: String,
    val key: String,
    val label: String,
    val value: String,
    val fieldType: String = "TEXT",
    val normalizedValue: String? = null,
    val confidence: Float,
    val orderIndex: Int,
    val editedByUser: Boolean
)

@Entity(
    tableName = "reminders",
    foreignKeys = [
        ForeignKey(
            entity = DocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("documentId"), Index(value = ["status", "triggerAt"])]
)
data class ReminderEntity(
    @PrimaryKey val id: String,
    val documentId: String,
    val type: ReminderType,
    val title: String,
    val triggerAt: Long,
    val repeatRule: String?,
    val status: String,
    val note: String?,
    val createdAt: Long
)

@Entity(
    tableName = "access_logs",
    indices = [Index(value = ["documentId", "at"])]
)
data class AccessLogEntity(
    @PrimaryKey val id: String,
    val documentId: String?,
    val action: AccessAction,
    val at: Long,
    val detail: String?
)
