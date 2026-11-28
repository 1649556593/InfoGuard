package com.infoguard.app.core.ai.pii

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PiiDetectorTest {

    @Test
    fun masksIdCardAndKeepsPrefixAndSuffix() {
        val result = PiiDetector.scan("身份证号 110101199001011234 请核对")
        assertTrue(result.hasPii)
        assertEquals("110***********1234", result.hits.first().masked)
        assertFalse(result.text.contains("110101199001011234"))
    }

    @Test
    fun masksPhoneNumber() {
        val result = PiiDetector.scan("联系电话 13800138000")
        assertTrue(result.hasPii)
        assertEquals("138****8000", result.hits.first().masked)
    }

    @Test
    fun leavesPlainTextUntouched() {
        val result = PiiDetector.scan("月租金 3000 元，租期一年")
        assertFalse(result.hasPii)
        assertEquals("月租金 3000 元，租期一年", result.text)
    }
}
