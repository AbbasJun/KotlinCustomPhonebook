package ir.phonebook.app.core

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** ساخت فایل xlsx معتبر بدون کتابخانهٔ خارجی. همهٔ سلول‌ها به صورت متن ذخیره می‌شوند (صفر ابتدای شماره‌ها حفظ می‌شود). */
object XlsxWriter {
    private const val NS_MAIN = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
    private const val NS_REL = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    private const val NS_PKG_REL = "http://schemas.openxmlformats.org/package/2006/relationships"

    fun write(sheets: List<SheetData>, rightToLeft: Boolean = false): ByteArray {
        val list = if (sheets.isEmpty()) listOf(SheetData("Sheet1", emptyList())) else sheets
        val names = uniqueSheetNames(list.map { it.name })

        val shared = LinkedHashMap<String, Int>()
        var totalRefs = 0
        val sheetXml = list.mapIndexed { index, sheet ->
            val sb = StringBuilder()
            sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n")
            sb.append("<worksheet xmlns=\"$NS_MAIN\" xmlns:r=\"$NS_REL\">")
            sb.append("<sheetViews><sheetView workbookViewId=\"0\"")
            if (index == 0) sb.append(" tabSelected=\"1\"")
            if (rightToLeft) sb.append(" rightToLeft=\"1\"")
            sb.append("/></sheetViews>")
            sb.append("<sheetFormatPr defaultRowHeight=\"15\"/>")
            val cols = maxOf(1, sheet.columnCount)
            sb.append("<cols><col min=\"1\" max=\"$cols\" width=\"20\" customWidth=\"1\"/></cols>")
            sb.append("<sheetData>")
            for ((r, row) in sheet.rows.withIndex()) {
                sb.append("<row r=\"").append(r + 1).append("\">")
                for ((c, value) in row.withIndex()) {
                    if (value.isEmpty()) continue
                    val id = shared.getOrPut(value) { shared.size }
                    totalRefs++
                    sb.append("<c r=\"").append(columnName(c)).append(r + 1).append("\" t=\"s\"><v>").append(id).append("</v></c>")
                }
                sb.append("</row>")
            }
            sb.append("</sheetData></worksheet>")
            sb.toString()
        }

        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { zip ->
            fun entry(name: String, content: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }

            val ct = StringBuilder()
            ct.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n")
            ct.append("<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">")
            ct.append("<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>")
            ct.append("<Default Extension=\"xml\" ContentType=\"application/xml\"/>")
            ct.append("<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>")
            for (i in list.indices) {
                ct.append("<Override PartName=\"/xl/worksheets/sheet${i + 1}.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>")
            }
            ct.append("<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>")
            ct.append("<Override PartName=\"/xl/sharedStrings.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sharedStrings+xml\"/>")
            ct.append("</Types>")
            entry("[Content_Types].xml", ct.toString())

            entry(
                "_rels/.rels",
                "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n" +
                    "<Relationships xmlns=\"$NS_PKG_REL\">" +
                    "<Relationship Id=\"rId1\" Type=\"$NS_REL/officeDocument\" Target=\"xl/workbook.xml\"/>" +
                    "</Relationships>"
            )

            val wb = StringBuilder()
            wb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n")
            wb.append("<workbook xmlns=\"$NS_MAIN\" xmlns:r=\"$NS_REL\"><bookViews><workbookView/></bookViews><sheets>")
            for ((i, name) in names.withIndex()) {
                wb.append("<sheet name=\"").append(escape(name)).append("\" sheetId=\"${i + 1}\" r:id=\"rId${i + 1}\"/>")
            }
            wb.append("</sheets></workbook>")
            entry("xl/workbook.xml", wb.toString())

            val rels = StringBuilder()
            rels.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n")
            rels.append("<Relationships xmlns=\"$NS_PKG_REL\">")
            for (i in list.indices) {
                rels.append("<Relationship Id=\"rId${i + 1}\" Type=\"$NS_REL/worksheet\" Target=\"worksheets/sheet${i + 1}.xml\"/>")
            }
            rels.append("<Relationship Id=\"rId${list.size + 1}\" Type=\"$NS_REL/styles\" Target=\"styles.xml\"/>")
            rels.append("<Relationship Id=\"rId${list.size + 2}\" Type=\"$NS_REL/sharedStrings\" Target=\"sharedStrings.xml\"/>")
            rels.append("</Relationships>")
            entry("xl/_rels/workbook.xml.rels", rels.toString())

            entry("xl/styles.xml", STYLES)

            val sst = StringBuilder()
            sst.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n")
            sst.append("<sst xmlns=\"$NS_MAIN\" count=\"$totalRefs\" uniqueCount=\"${shared.size}\">")
            for (text in shared.keys) {
                sst.append("<si><t xml:space=\"preserve\">").append(escape(text)).append("</t></si>")
            }
            sst.append("</sst>")
            entry("xl/sharedStrings.xml", sst.toString())

            for ((i, xml) in sheetXml.withIndex()) entry("xl/worksheets/sheet${i + 1}.xml", xml)
        }
        return bos.toByteArray()
    }

    /** نام برگه‌ها: حداکثر ۳۱ نویسه، بدون نویسه‌های ممنوع، یکتا. */
    internal fun uniqueSheetNames(raw: List<String>): List<String> {
        val used = HashSet<String>()
        return raw.map { original ->
            var base = original.map { if (it in "[]:*?/\\") ' ' else it }.joinToString("").trim().trim('\'')
            if (base.isEmpty()) base = "Sheet"
            if (base.length > 31) base = base.substring(0, 31).trim()
            var name = base
            var n = 2
            while (!used.add(name.lowercase())) {
                val suffix = " $n"
                name = (if (base.length + suffix.length > 31) base.substring(0, 31 - suffix.length) else base) + suffix
                n++
            }
            name
        }
    }

    internal fun columnName(index: Int): String {
        var n = index + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append('A' + rem)
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    private fun escape(s: String): String {
        val sb = StringBuilder(s.length + 8)
        for (ch in s) {
            when {
                ch == '&' -> sb.append("&amp;")
                ch == '<' -> sb.append("&lt;")
                ch == '>' -> sb.append("&gt;")
                ch == '"' -> sb.append("&quot;")
                ch.code < 0x20 && ch != '\t' && ch != '\n' && ch != '\r' -> Unit
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private const val STYLES =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n" +
            "<styleSheet xmlns=\"$NS_MAIN\">" +
            "<fonts count=\"1\"><font><sz val=\"11\"/><name val=\"Calibri\"/></font></fonts>" +
            "<fills count=\"2\"><fill><patternFill patternType=\"none\"/></fill><fill><patternFill patternType=\"gray125\"/></fill></fills>" +
            "<borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders>" +
            "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>" +
            "<cellXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/></cellXfs>" +
            "<cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles>" +
            "</styleSheet>"
}
