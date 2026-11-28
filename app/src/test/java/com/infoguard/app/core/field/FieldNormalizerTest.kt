package com.infoguard.app.core.field

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FieldNormalizerTest {

    @Test
    fun normalizesChineseAndIsoDates() {
        assertEquals("2027-11-30", FieldNormalizer.normalize(FieldType.DATE, "2027年11月30日").value)
        assertEquals("2027-11-30", FieldNormalizer.normalize(FieldType.DATE, "2027/11/30").value)
        assertEquals("2027-11-30", FieldNormalizer.normalize(FieldType.DATE, "2027-11-30").value)
    }

    @Test
    fun rejectsInvalidDate() {
        assertNotNull(FieldNormalizer.normalize(FieldType.DATE, "2027-02-30").error)
        assertNotNull(FieldNormalizer.normalize(FieldType.DATE, "下个月").error)
    }

    @Test
    fun normalizesMoneyAndCurrency() {
        assertEquals("CNY 3000.00", FieldNormalizer.normalize(FieldType.MONEY, "3000元").value)
        assertEquals("CNY 30000.00", FieldNormalizer.normalize(FieldType.MONEY, "3万").value)
        assertEquals("USD 12.50", FieldNormalizer.normalize(FieldType.MONEY, "\$12.5").value)
    }

    @Test
    fun normalizesBoolAndList() {
        assertEquals("true", FieldNormalizer.normalize(FieldType.BOOL, "是").value)
        assertEquals("false", FieldNormalizer.normalize(FieldType.BOOL, "无").value)
        val list = FieldNormalizer.normalize(FieldType.LIST, "身份证、银行卡\n身份证")
        assertEquals("身份证\n银行卡", list.value)
        assertEquals("身份证、银行卡", list.display)
    }

    @Test
    fun validatesEnumOptions() {
        val ok = FieldNormalizer.normalizeEnum("季付", listOf("月付", "季付"))
        assertNull(ok.error)
        assertEquals("季付", ok.value)

        val bad = FieldNormalizer.normalizeEnum("随便", listOf("月付", "季付"))
        assertNotNull(bad.error)
    }

    @Test
    fun statusCountsDown() {
        val today = LocalDate.of(2026, 11, 28)
        val expiring = ArchiveStatusCalculator.compute(
            "合同",
            mapOf("endDate" to "2026-12-18"),
            today
        )
        assertEquals(ExpiryState.EXPIRING, expiring.state)
        assertEquals(20L, expiring.daysRemaining)

        val expired = ArchiveStatusCalculator.compute(
            "合同",
            mapOf("endDate" to "2026-11-01"),
            today
        )
        assertEquals(ExpiryState.EXPIRED, expired.state)

        val unknown = ArchiveStatusCalculator.compute("合同", emptyMap(), today)
        assertEquals(ExpiryState.UNKNOWN, unknown.state)
    }

    @Test
    fun noticeUsesThreeDayWindow() {
        val today = LocalDate.of(2026, 11, 28)
        val active = ArchiveStatusCalculator.compute(
            "通知",
            mapOf("deadline" to "2026-12-02"),
            today
        )
        assertEquals(ExpiryState.ACTIVE, active.state)

        val soon = ArchiveStatusCalculator.compute(
            "通知",
            mapOf("deadline" to "2026-11-30"),
            today
        )
        assertEquals(ExpiryState.EXPIRING, soon.state)
        assertEquals(2L, soon.daysRemaining)
    }
}
