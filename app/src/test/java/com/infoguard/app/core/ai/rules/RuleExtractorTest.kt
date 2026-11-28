package com.infoguard.app.core.ai.rules

import com.infoguard.app.core.model.DocType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleExtractorTest {

    private val text = """
        房屋租赁合同
        甲方：李某某
        乙方：王某某
        租期自 2026年12月1日 至 2027年11月30日。
        月租金 3000 元，押金 3000 元，押一付三。
        提前退租需支付一个月租金作为违约金。
        到期前 30 天可协商续租。
    """.trimIndent()

    @Test
    fun extractsContractFields() {
        val extraction = RuleExtractor.extract(text)
        val fields = extraction.fields.associateBy { it.key }

        assertEquals(DocType.CONTRACT, extraction.docType)
        assertEquals("2026-12-01", fields["startDate"]?.value)
        assertEquals("2027-11-30", fields["endDate"]?.value)
        assertEquals("3000", fields["rentAmount"]?.value)
        assertEquals("3000", fields["deposit"]?.value)
        assertEquals("李某某", fields["partyA"]?.value)
        assertEquals("押一付三", fields["paymentCycle"]?.value)
    }

    @Test
    fun buildsSummaryAndSuggestion() {
        val extraction = RuleExtractor.extract(text)
        assertTrue(extraction.summary.any { it.contains("租期") })
        assertEquals("2027-10-31", extraction.suggestedReminders.first().triggerDate)
    }
}
