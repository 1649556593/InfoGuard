package com.infoguard.app.core.ai

import com.infoguard.app.core.model.DocType
import com.infoguard.app.core.model.PrivacyLevel
import com.infoguard.app.core.model.ReminderType
import kotlinx.serialization.Serializable

@Serializable
data class Extraction(
    val schemaVersion: String = "1.0",
    val docType: DocType = DocType.OTHER,
    val category: String? = null,
    val title: String = "",
    val confidence: Float = 0.5f,
    val fields: List<ExtractedField> = emptyList(),
    val summary: List<String> = emptyList(),
    val suggestedReminders: List<SuggestedReminder> = emptyList(),
    val privacyLevel: PrivacyLevel = PrivacyLevel.NORMAL,
    val warnings: List<String> = emptyList()
)

@Serializable
data class ExtractedField(
    val key: String,
    val label: String,
    val value: String,
    val confidence: Float = 0.5f
)

@Serializable
data class SuggestedReminder(
    val type: ReminderType,
    val title: String,
    val triggerDate: String? = null,
    val offsetDays: Int? = null,
    val reason: String = ""
)
