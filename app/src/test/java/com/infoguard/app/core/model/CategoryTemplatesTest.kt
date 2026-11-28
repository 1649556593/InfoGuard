package com.infoguard.app.core.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryTemplatesTest {

    @Test
    fun studyTemplateHasNoContractFields() {
        val keys = CategoryTemplates.fields(ArchiveCategories.STUDY).map { it.key }
        assertTrue("courseName" in keys)
        assertTrue("examDate" in keys)
        assertFalse("partyA" in keys)
        assertFalse("partyB" in keys)
    }

    @Test
    fun contractTemplateKeepsContractFields() {
        val keys = CategoryTemplates.fields(ArchiveCategories.CONTRACT).map { it.key }
        assertTrue("partyA" in keys)
        assertTrue("partyB" in keys)
        assertTrue("endDate" in keys)
    }

    @Test
    fun everyCategoryHasFields() {
        ArchiveCategories.all.forEach { category ->
            assertTrue(category, CategoryTemplates.fields(category).isNotEmpty())
        }
    }
}
