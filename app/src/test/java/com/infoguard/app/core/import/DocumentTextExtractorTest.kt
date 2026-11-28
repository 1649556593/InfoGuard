package com.infoguard.app.core.import

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class DocumentTextExtractorTest {

    @Test
    fun readsPlainText() {
        val text = "房屋租赁合同\n月租金 3000 元"
        assertEquals(text, DocumentTextExtractor.fromText(text.toByteArray()))
    }

    @Test
    fun readsGbkEncodedText() {
        val text = "房屋租赁合同"
        assertEquals(
            text,
            DocumentTextExtractor.fromText(text.toByteArray(java.nio.charset.Charset.forName("GBK")))
        )
    }

    @Test
    fun readsDocxParagraphs() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                <w:p><w:r><w:t>房屋租赁合同</w:t></w:r></w:p>
                <w:p><w:r><w:t>月租金 3000 元 &amp; 押金</w:t></w:r></w:p>
              </w:body>
            </w:document>
        """.trimIndent()

        assertEquals(
            "房屋租赁合同\n月租金 3000 元 & 押金",
            DocumentTextExtractor.fromDocx(docx(xml))
        )
    }

    @Test
    fun rejectsDocxWithoutDocumentXml() {
        assertThrows(IllegalArgumentException::class.java) {
            DocumentTextExtractor.fromDocx(docx("nothing", "word/other.xml"))
        }
    }

    private fun docx(xml: String, entryName: String = "word/document.xml"): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry(entryName))
            zip.write(xml.toByteArray())
            zip.closeEntry()
        }
        return out.toByteArray()
    }
}
