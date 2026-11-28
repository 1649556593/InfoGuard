package com.infoguard.app.core.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QueryNormalizerTest {

    @Test
    fun stripsWhereQuestions() {
        assertEquals("合同", QueryNormalizer.normalize("合同放哪"))
        assertEquals("合同", QueryNormalizer.normalize("合同在哪里"))
        assertEquals("租房合同", QueryNormalizer.normalize("租房合同放在哪儿"))
        assertEquals("书房", QueryNormalizer.normalize("书房"))
    }

    @Test
    fun expandsCommonAbbreviations() {
        assertTrue(QueryNormalizer.expand("软创").contains("软件创新"))
        assertTrue(QueryNormalizer.expand("软创大赛").contains("软件创新"))
    }

    @Test
    fun detectsCharacterSubsequence() {
        assertTrue(QueryNormalizer.isSubsequence("软创", "软件创新大赛"))
        assertTrue(QueryNormalizer.isSubsequence("合放", "合同放哪"))
        assertFalse(QueryNormalizer.isSubsequence("创软", "软件创新大赛"))
    }
}
