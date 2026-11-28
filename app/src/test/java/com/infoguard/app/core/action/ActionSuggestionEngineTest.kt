package com.infoguard.app.core.action

import com.infoguard.app.core.data.db.DocumentEntity
import com.infoguard.app.core.data.db.FieldEntity
import com.infoguard.app.core.model.DocStatus
import com.infoguard.app.core.model.DocType
import com.infoguard.app.core.model.PrivacyLevel
import com.infoguard.app.core.model.Source
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionSuggestionEngineTest {

    @Test
    fun contractExpirySuggestion() {
        val suggestions = ActionSuggestionEngine.suggest(
            document("合同", "房屋租赁合同"),
            listOf(field("endDate", "2099-01-01")),
            null
        )
        assertEquals(1, suggestions.size)
        assertEquals("contract_expiry", suggestions.first().key)
        assertTrue(suggestions.first().title.contains("到期前 30 天"))
    }

    @Test
    fun studyExamSuggestion() {
        val suggestions = ActionSuggestionEngine.suggest(
            document("学习", "数据结构"),
            listOf(field("examDate", "2099-01-01")),
            null
        )
        assertEquals("study_exam", suggestions.single().key)
    }

    @Test
    fun deviceHasUnboxingAndWarranty() {
        val suggestions = ActionSuggestionEngine.suggest(
            document("设备", "荣耀 400 Pro"),
            listOf(
                field("purchaseDate", "2099-01-01"),
                field("warrantyEnd", "2099-06-01")
            ),
            null
        )
        assertTrue(suggestions.any { it.key == "device_unbox" })
        assertTrue(suggestions.any { it.key == "device_warranty" })
    }

    @Test
    fun pastDatesAreIgnored() {
        val suggestions = ActionSuggestionEngine.suggest(
            document("合同", "旧合同"),
            listOf(field("endDate", "2000-01-01")),
            null
        )
        assertTrue(suggestions.isEmpty())
    }

    private fun document(category: String, title: String) = DocumentEntity(
        id = "doc",
        docType = DocType.OTHER,
        title = title,
        source = Source.TEXT,
        imagePath = "",
        ocrText = null,
        summary = null,
        rawJson = null,
        privacyLevel = PrivacyLevel.NORMAL,
        category = category,
        locationId = null,
        status = DocStatus.ACTIVE,
        createdAt = 0,
        updatedAt = 0
    )

    private fun field(key: String, value: String) = FieldEntity(
        id = key,
        documentId = "doc",
        key = key,
        label = key,
        value = value,
        confidence = 1f,
        orderIndex = 0,
        editedByUser = false
    )
}
