package com.infoguard.app.core.ai.rules

import org.junit.Assert.assertEquals
import org.junit.Test

class RuleExtractorChineseTest {

    @Test
    fun extractsChineseNumeralDatesAndAmounts() {
        val text = """
            房屋租赁合同
            甲方：李某某
            乙方：王某某
            租期自二〇二六年十二月一日至二〇二七年十一月三十日。
            月租金叁仟元，押金叁仟元，押一付三。
        """.trimIndent()

        val fields = RuleExtractor.extract(text).fields.associateBy { it.key }

        assertEquals("2026-12-01", fields["startDate"]?.value)
        assertEquals("2027-11-30", fields["endDate"]?.value)
        assertEquals("3000", fields["rentAmount"]?.value)
        assertEquals("3000", fields["deposit"]?.value)
    }
}
