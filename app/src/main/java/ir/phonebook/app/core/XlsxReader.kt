package ir.phonebook.app.core

import org.xml.sax.Attributes
import org.xml.sax.helpers.DefaultHandler
import java.io.ByteArrayInputStream
import java.math.BigDecimal
import java.util.zip.ZipInputStream
import javax.xml.parsers.SAXParserFactory

/** خواندن فایل‌های xlsx بدون هیچ کتابخانهٔ خارجی (فقط Zip + SAX). */
object XlsxReader {
    private val escapedChar = Regex("_x([0-9A-Fa-f]{4})_")

    fun read(bytes: ByteArray): List<SheetData> {
        val entries = HashMap<String, ByteArray>()
        try {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var e = zis.nextEntry
                while (e != null) {
                    if (!e.isDirectory && e.name.startsWith("xl/")) {
                        entries[e.name] = zis.readBytes()
                    }
                    e = zis.nextEntry
                }
            }
        } catch (e: java.io.IOException) {
            throw UnsupportedFileException("فایل اکسل خراب است و باز نمی‌شود.")
        }
        val workbook = entries["xl/workbook.xml"]
            ?: throw UnsupportedFileException("این فایل zip است ولی اکسل (xlsx) نیست.")

        val wbHandler = WorkbookHandler()
        parse(workbook, wbHandler)

        val rels = HashMap<String, String>()
        entries["xl/_rels/workbook.xml.rels"]?.let { parse(it, RelsHandler(rels)) }

        val sst = ArrayList<String>()
        entries["xl/sharedStrings.xml"]?.let { parse(it, SharedStringsHandler(sst)) }

        val result = ArrayList<SheetData>()
        for ((index, sheet) in wbHandler.sheets.withIndex()) {
            val target = rels[sheet.rid]
            val path = when {
                target == null -> "xl/worksheets/sheet${index + 1}.xml"
                target.startsWith("/") -> target.substring(1)
                else -> "xl/$target"
            }
            val data = entries[path] ?: continue
            val handler = SheetHandler(sst)
            parse(data, handler)
            result.add(SheetData(sheet.name, dropTrailingBlankRows(handler.rows)))
        }
        if (result.isEmpty()) throw UnsupportedFileException("هیچ برگه‌ای در فایل اکسل پیدا نشد.")
        return result
    }

    private fun parse(data: ByteArray, handler: DefaultHandler) {
        val factory = SAXParserFactory.newInstance()
        try {
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        } catch (ignored: Exception) {
            // برخی پیاده‌سازی‌ها (مثل اندروید) این ویژگی را ندارند؛ مشکلی نیست.
        }
        try {
            factory.newSAXParser().parse(ByteArrayInputStream(data), handler)
        } catch (e: org.xml.sax.SAXException) {
            throw UnsupportedFileException("ساختار فایل اکسل قابل‌خواندن نیست.")
        }
    }

    private fun nameOf(qName: String): String = qName.substringAfter(':')

    private fun unescape(s: String): String =
        if (s.indexOf("_x") < 0) s
        else escapedChar.replace(s) { m -> m.groupValues[1].toInt(16).toChar().toString() }

    /** «A» -> 0، «B» -> 1، «AA» -> 26 */
    internal fun columnIndex(ref: String?): Int {
        if (ref == null) return -1
        var col = 0
        var any = false
        for (ch in ref) {
            if (ch in 'A'..'Z') {
                col = col * 26 + (ch - 'A' + 1)
                any = true
            } else if (ch in 'a'..'z') {
                col = col * 26 + (ch - 'a' + 1)
                any = true
            } else break
        }
        return if (any) col - 1 else -1
    }

    internal fun formatNumber(raw: String): String {
        val t = raw.trim()
        if (t.isEmpty()) return ""
        var allDigits = true
        for ((i, ch) in t.withIndex()) {
            if (!(ch in '0'..'9' || (i == 0 && ch == '-'))) {
                allDigits = false
                break
            }
        }
        if (allDigits) return t
        return try {
            BigDecimal(t).stripTrailingZeros().toPlainString()
        } catch (e: NumberFormatException) {
            t
        }
    }

    private class SheetRef(val name: String, val rid: String)

    private class WorkbookHandler : DefaultHandler() {
        val sheets = ArrayList<SheetRef>()
        override fun startElement(uri: String?, localName: String?, qName: String, atts: Attributes) {
            if (XlsxReader.nameOf(qName) != "sheet") return
            var name = ""
            var rid = ""
            for (i in 0 until atts.length) {
                val q = atts.getQName(i)
                if (q == "name") name = atts.getValue(i)
                else if (q == "r:id" || q.endsWith(":id")) rid = atts.getValue(i)
            }
            sheets.add(SheetRef(name, rid))
        }
    }

    private class RelsHandler(val map: MutableMap<String, String>) : DefaultHandler() {
        override fun startElement(uri: String?, localName: String?, qName: String, atts: Attributes) {
            if (XlsxReader.nameOf(qName) != "Relationship") return
            val id = atts.getValue("Id") ?: return
            val target = atts.getValue("Target") ?: return
            val type = atts.getValue("Type") ?: ""
            if (type.endsWith("/worksheet")) map[id] = target
        }
    }

    private class SharedStringsHandler(val out: MutableList<String>) : DefaultHandler() {
        private val sb = StringBuilder()
        private var inSi = false
        private var inT = false
        private var phonetic = 0

        override fun startElement(uri: String?, localName: String?, qName: String, atts: Attributes) {
            when (XlsxReader.nameOf(qName)) {
                "si" -> {
                    inSi = true
                    sb.setLength(0)
                }
                "t" -> if (inSi && phonetic == 0) inT = true
                "rPh" -> phonetic++
            }
        }

        override fun characters(ch: CharArray, start: Int, length: Int) {
            if (inT) sb.append(ch, start, length)
        }

        override fun endElement(uri: String?, localName: String?, qName: String) {
            when (XlsxReader.nameOf(qName)) {
                "t" -> inT = false
                "rPh" -> phonetic--
                "si" -> {
                    out.add(XlsxReader.unescape(sb.toString()))
                    inSi = false
                }
            }
        }
    }

    private class SheetHandler(private val sst: List<String>) : DefaultHandler() {
        val rows = ArrayList<MutableList<String>>()
        private var curRow: MutableList<String> = ArrayList()
        private var cellType = ""
        private var cellCol = 0
        private val buf = StringBuilder()
        private var collect = false
        private var inIs = false

        override fun startElement(uri: String?, localName: String?, qName: String, atts: Attributes) {
            when (XlsxReader.nameOf(qName)) {
                "row" -> {
                    val r = atts.getValue("r")?.toIntOrNull()
                    if (r != null) {
                        while (rows.size < r - 1) rows.add(ArrayList())
                    }
                    curRow = ArrayList()
                    rows.add(curRow)
                }
                "c" -> {
                    cellType = atts.getValue("t") ?: ""
                    val col = XlsxReader.columnIndex(atts.getValue("r"))
                    cellCol = if (col >= 0) col else curRow.size
                    buf.setLength(0)
                }
                "is" -> inIs = true
                "v" -> collect = true
                "t" -> if (inIs) collect = true
            }
        }

        override fun characters(ch: CharArray, start: Int, length: Int) {
            if (collect) buf.append(ch, start, length)
        }

        override fun endElement(uri: String?, localName: String?, qName: String) {
            when (XlsxReader.nameOf(qName)) {
                "v" -> collect = false
                "t" -> collect = false
                "is" -> inIs = false
                "c" -> {
                    val value = when (cellType) {
                        "s" -> sst.getOrNull(buf.toString().trim().toIntOrNull() ?: -1) ?: ""
                        "inlineStr", "str" -> XlsxReader.unescape(buf.toString())
                        "b" -> if (buf.toString().trim() == "1") "TRUE" else "FALSE"
                        "e" -> ""
                        else -> XlsxReader.formatNumber(buf.toString())
                    }
                    while (curRow.size < cellCol) curRow.add("")
                    if (curRow.size == cellCol) curRow.add(value) else curRow[cellCol] = value
                }
            }
        }
    }
}
