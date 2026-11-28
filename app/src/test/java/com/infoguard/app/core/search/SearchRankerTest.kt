package com.infoguard.app.core.search

import com.infoguard.app.core.data.db.DocumentEntity
import com.infoguard.app.core.model.DocStatus
import com.infoguard.app.core.model.DocType
import com.infoguard.app.core.model.PrivacyLevel
import com.infoguard.app.core.model.Source
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchRankerTest {

    private fun document(id: String, title: String, category: String, ocr: String): DocumentEntity =
        DocumentEntity(
            id = id,
            docType = DocType.OTHER,
            title = title,
            source = Source.GALLERY,
            imagePath = "",
            ocrText = ocr,
            summary = null,
            rawJson = null,
            privacyLevel = PrivacyLevel.NORMAL,
            category = category,
            locationId = null,
            status = DocStatus.ACTIVE,
            createdAt = 0,
            updatedAt = 0
        )

    private fun entry(document: DocumentEntity) = SearchEntry(
        document = document,
        fields = emptyList(),
        location = null
    )

    @Test
    fun abbreviationMatchesFullTitle() {
        val notice = document(
            "notice",
            "关于举办第十六届软件创新大赛的通知",
            "通知",
            "报名截止 2026年12月15日"
        )
        val invoice = document("invoice", "技术服务费发票", "财务", "电子发票")
        val device = document("device", "荣耀 400 Pro 设备档案", "设备", "备注含电子发票")

        val ranked = SearchRanker.rank(listOf(entry(device), entry(invoice), entry(notice)), "软创")

        assertEquals("notice", ranked.first().id)
    }

    @Test
    fun titleMatchRanksAboveOcrOnlyMatch() {
        val invoice = document("invoice", "技术服务费发票", "财务", "电子发票")
        val device = document("device", "荣耀 400 Pro 设备档案", "设备", "备注含电子发票")

        val ranked = SearchRanker.rank(listOf(entry(device), entry(invoice)), "发票")

        assertEquals("invoice", ranked.first().id)
        assertTrue(ranked.size == 2)
    }
}
