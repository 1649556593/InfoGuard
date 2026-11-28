package com.infoguard.app.core.ai.cloud

import com.infoguard.app.core.model.DocType
import org.junit.Assert.assertEquals
import org.junit.Test

class CloudResponseParserTest {

    @Test
    fun parsesContentWithCodeFence() {
        val content = """
            ```json
            {
              "schemaVersion": "1.0",
              "docType": "CONTRACT",
              "title": "房屋租赁合同",
              "confidence": 0.9,
              "fields": [
                {"key": "endDate", "label": "到期日", "value": "2027-11-30", "confidence": 0.95}
              ],
              "summary": ["租期一年"],
              "suggestedReminders": [],
              "privacyLevel": "IMPORTANT",
              "warnings": []
            }
            ```
        """.trimIndent()

        val extraction = CloudResponseParser.parseContent(content)

        assertEquals(DocType.CONTRACT, extraction.docType)
        assertEquals("2027-11-30", extraction.fields.single().value)
        assertEquals("租期一年", extraction.summary.single())
    }
}
