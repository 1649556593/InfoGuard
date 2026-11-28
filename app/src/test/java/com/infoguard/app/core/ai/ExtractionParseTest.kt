package com.infoguard.app.core.ai

import com.infoguard.app.core.model.DocType
import com.infoguard.app.core.model.PrivacyLevel
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class ExtractionParseTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun parsesContractFixture() {
        val text = """
            {
              "schemaVersion": "1.0",
              "docType": "CONTRACT",
              "title": "房屋租赁合同",
              "confidence": 0.86,
              "fields": [
                { "key": "endDate", "label": "到期日", "value": "2027-11-30", "confidence": 0.93 }
              ],
              "summary": ["租期一年"],
              "suggestedReminders": [],
              "privacyLevel": "IMPORTANT",
              "warnings": []
            }
        """.trimIndent()

        val extraction = json.decodeFromString<Extraction>(text)

        assertEquals(DocType.CONTRACT, extraction.docType)
        assertEquals("房屋租赁合同", extraction.title)
        assertEquals("2027-11-30", extraction.fields.single().value)
        assertEquals(PrivacyLevel.IMPORTANT, extraction.privacyLevel)
    }
}
