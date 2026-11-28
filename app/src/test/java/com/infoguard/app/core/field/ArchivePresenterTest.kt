package com.infoguard.app.core.field

import com.infoguard.app.core.data.db.DocumentEntity
import com.infoguard.app.core.data.db.FieldEntity
import com.infoguard.app.core.model.DocStatus
import com.infoguard.app.core.model.DocType
import com.infoguard.app.core.model.PrivacyLevel
import com.infoguard.app.core.model.Source
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArchivePresenterTest {

    @Test
    fun contractHeadlineAndFacts() {
        val presentation = ArchivePresenter.present(
            document = document("合同", "房屋租赁合同"),
            fields = listOf(
                field("rentAmount", "CNY 3000.00"),
                field("startDate", "2026-12-01"),
                field("endDate", "2027-11-30"),
                field("deposit", "CNY 3000.00"),
                field("partyA", "李某某"),
                field("partyB", "王某某"),
                field("breachClause", "提前退租需支付违约金")
            ),
            location = null,
            actions = emptyList(),
            today = LocalDate.of(2026, 11, 28)
        )

        assertTrue(presentation.headline.contains("房租"))
        assertTrue(presentation.headline.contains("2027-11-30 到期"))
        assertEquals(5, presentation.keyFacts.size)
        assertEquals("到期日", presentation.keyFacts.first().label)
        assertEquals(2, presentation.timeline.size)
        assertTrue(presentation.sections.any { it.title == "条款" })
    }

    @Test
    fun fallsBackToTitleWithoutFields() {
        val presentation = ArchivePresenter.present(
            document = document("其他", "周末计划"),
            fields = emptyList(),
            location = null,
            actions = emptyList(),
            today = LocalDate.of(2026, 11, 28)
        )
        assertEquals("周末计划", presentation.headline)
        assertTrue(presentation.keyFacts.isEmpty())
    }

    @Test
    fun deviceHeadlineUsesWarranty() {
        val presentation = ArchivePresenter.present(
            document = document("设备", "荣耀 400 Pro"),
            fields = listOf(
                field("deviceName", "荣耀 400 Pro"),
                field("warrantyEnd", "2027-11-20"),
                field("price", "CNY 4999.00")
            ),
            location = null,
            actions = emptyList(),
            today = LocalDate.of(2026, 11, 28)
        )
        assertTrue(presentation.headline.contains("保修至 2027-11-20"))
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
        fieldType = "TEXT",
        normalizedValue = value,
        confidence = 1f,
        orderIndex = 0,
        editedByUser = false
    )
}
