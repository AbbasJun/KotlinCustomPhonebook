package ir.phonebook.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreTest {
    @Test fun mobileNormalization() {
        assertEquals("09123456789", MobileNormalizer.normalize("09123456789"))
        assertEquals("09123456789", MobileNormalizer.normalize("9123456789"))
        assertEquals("09123456789", MobileNormalizer.normalize("+98 912 345 6789"))
        assertEquals("09123456789", MobileNormalizer.normalize("0098-912-3456789"))
        assertEquals("09123456789", MobileNormalizer.normalize("۰۹۱۲۳۴۵۶۷۸۹"))
        assertEquals("09123456789", MobileNormalizer.normalize("9123456789.0"))
        assertNull(MobileNormalizer.normalize("02112345678"))
        assertNull(MobileNormalizer.normalize("0912345"))
        assertNull(MobileNormalizer.normalize(""))
    }

    @Test fun headerDetection() {
        val d = HeaderDetector.detect(listOf("Mobile", "FirstName", "نام خانوادگی", "NicName", "???"))
        assertEquals(listOf(ContactField.Mobile, ContactField.FirstName, ContactField.LastName, ContactField.NickName, null), d)
        assertTrue(HeaderDetector.looksLikeHeader(d))
        assertTrue(!HeaderDetector.looksLikeHeader(HeaderDetector.detect(listOf("09123456789", "علی"))))
    }

    @Test fun csvParsing() {
        val s = CsvReader.read("Mobile;Name\n\"0912\";\"a;b\"\n\n09350000000;\"x\"\"y\"\n")
        assertEquals(listOf(listOf("Mobile", "Name"), listOf("0912", "a;b"), listOf(""), listOf("09350000000", "x\"y")), s.rows)
    }

    @Test fun txtNumbers() {
        val s = TextReader.readNumbers("0912\n0935,0990;0991|0992".toByteArray())
        assertEquals(5, s.rows.size)
    }

    @Test fun mapperMergesDuplicatesAndFlagsInvalid() {
        val sheet = SheetData("s", listOf(
            listOf("Mobile", "FirstName", "Gender"),
            listOf("9123456789", "علي", "male"),
            listOf("09123456789", "", "x"),
            listOf("123", "bad", ""),
            listOf("", "", ""),
        ))
        val m = HeaderDetector.detect(sheet.rows[0])
        val r = ImportMapper.parse(sheet, m, true)
        assertEquals(1, r.contacts.size)
        assertEquals("علی", r.contacts[0].firstName)
        assertEquals("مرد", r.contacts[0].gender)
        assertEquals(1, r.duplicatesMerged)
        assertEquals(1, r.invalid.size)
        assertEquals(4, r.invalid[0].rowNumber)
    }

    @Test fun xlsxRoundTrip() {
        val bytes = ExportFormatter.backupXlsx(listOf("گروه: ۱" to listOf(ContactDraft("09121111111", "علی & <رضا>"))))
        val sheets = XlsxReader.read(bytes)
        assertEquals(1, sheets.size)
        assertEquals("علی & <رضا>", sheets[0].rows[1][1])
        assertEquals("09121111111", sheets[0].rows[1][0])
    }

    @Test fun txtExport() {
        assertEquals("a,b", String(ExportFormatter.txt(listOf("a", "b"), Separator.COMMA)))
    }
}
