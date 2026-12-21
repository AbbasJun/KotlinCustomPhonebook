package ir.phonebook.app.core

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/** خواندن فایل‌های متنی (TXT) با تشخیص خودکار encoding. */
object TextReader {
    private val numberSeparators = Regex("[\\r\\n,;|]+")

    /** UTF-8 (با/بدون BOM)، UTF-16 و در صورت نیاز windows-1256 (رایج در فایل‌های فارسی ویندوز). */
    fun decode(bytes: ByteArray): String {
        if (bytes.size >= 2) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            if (b0 == 0xFF && b1 == 0xFE) return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
            if (b0 == 0xFE && b1 == 0xFF) return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        }
        var start = 0
        if (bytes.size >= 3 &&
            (bytes[0].toInt() and 0xFF) == 0xEF &&
            (bytes[1].toInt() and 0xFF) == 0xBB &&
            (bytes[2].toInt() and 0xFF) == 0xBF
        ) start = 3
        return try {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes, start, bytes.size - start))
                .toString()
        } catch (e: CharacterCodingException) {
            String(bytes, start, bytes.size - start, Charset.forName("windows-1256"))
        }
    }

    /**
     * فایل TXT شماره‌ها: جداکننده می‌تواند Enter یا یکی از , ; | باشد.
     * خروجی یک برگه با یک ستون است.
     */
    fun readNumbers(bytes: ByteArray): SheetData {
        val tokens = decode(bytes).split(numberSeparators).map { it.trim() }.filter { it.isNotEmpty() }
        return SheetData("TXT", tokens.map { listOf(it) })
    }
}

/** خواندن CSV با تشخیص خودکار جداکننده (, ; Tab |) و پشتیبانی از گیومه. */
object CsvReader {
    fun read(text: String): SheetData {
        val delimiter = detectDelimiter(text)
        val rows = ArrayList<MutableList<String>>()
        var row = ArrayList<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        val n = text.length

        fun endCell() {
            row.add(cell.toString())
            cell.setLength(0)
        }

        fun endRow() {
            endCell()
            rows.add(row)
            row = ArrayList()
        }

        while (i < n) {
            val c = text[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < n && text[i + 1] == '"') {
                        cell.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    cell.append(c)
                }
            } else {
                when {
                    c == '"' && cell.isEmpty() -> inQuotes = true
                    c == delimiter -> endCell()
                    c == '\r' -> {
                        if (i + 1 < n && text[i + 1] == '\n') i++
                        endRow()
                    }
                    c == '\n' -> endRow()
                    else -> cell.append(c)
                }
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) endRow()

        val trimmed = rows.map { r -> r.map { it.trim() } }
        return SheetData("CSV", dropTrailingBlankRows(trimmed))
    }

    private fun detectDelimiter(text: String): Char {
        val firstLine = text.lineSequence().firstOrNull { it.isNotBlank() } ?: return ','
        val candidates = charArrayOf(',', ';', '\t', '|')
        var best = ','
        var bestCount = 0
        for (c in candidates) {
            val cnt = firstLine.count { it == c }
            if (cnt > bestCount) {
                best = c
                bestCount = cnt
            }
        }
        return best
    }
}

internal fun dropTrailingBlankRows(rows: List<List<String>>): List<List<String>> {
    var end = rows.size
    while (end > 0 && rows[end - 1].all { it.isBlank() }) end--
    return if (end == rows.size) rows else rows.subList(0, end)
}
