package ir.phonebook.app.core

import java.io.ByteArrayOutputStream
import java.math.BigDecimal

/**
 * خواندن فایل‌های قدیمی xls (قالب BIFF8 داخل OLE2) بدون کتابخانهٔ خارجی.
 * فقط مقدار سلول‌ها (متن و عدد) خوانده می‌شود.
 */
object XlsReader {

    fun read(bytes: ByteArray): List<SheetData> {
        val workbook = try {
            val ole = Ole2(bytes)
            ole.stream("Workbook") ?: ole.stream("Book")
        } catch (e: RuntimeException) {
            null
        } ?: throw UnsupportedFileException("فایل xls خراب است یا قابل‌خواندن نیست. آن را در اکسل با «Save As» به xlsx تبدیل کنید.")
        return try {
            Biff8(workbook).sheets()
        } catch (e: UnsupportedFileException) {
            throw e
        } catch (e: RuntimeException) {
            throw UnsupportedFileException("فایل xls قابل‌خواندن نیست. آن را در اکسل با «Save As» به xlsx تبدیل کنید.")
        }
    }

    // ------------------------------------------------------------------ OLE2 container

    private class Ole2(private val data: ByteArray) {
        private val sectorSize: Int
        private val miniSectorSize: Int
        private val miniCutoff: Int
        private val fat: IntArray
        private var miniFat: IntArray = IntArray(0)
        private val dirEntries = ArrayList<DirEntry>()
        private var miniStream: ByteArray = ByteArray(0)

        private class DirEntry(val name: String, val type: Int, val start: Int, val size: Long)

        init {
            if (data.size < 512) throw IllegalArgumentException("short")
            sectorSize = 1 shl u16(0x1E)
            miniSectorSize = 1 shl u16(0x20)
            miniCutoff = u32(0x38).toInt()
            val numFat = u32(0x2C).toInt()
            val firstDir = u32(0x30).toInt()
            val firstMiniFat = u32(0x3C).toInt()
            val firstDifat = u32(0x44).toInt()
            val numDifat = u32(0x48).toInt()

            val fatSectors = ArrayList<Int>()
            for (i in 0 until 109) {
                val s = u32(0x4C + i * 4).toInt()
                if (s >= 0 && fatSectors.size < numFat) fatSectors.add(s)
            }
            var difat = firstDifat
            var guard = 0
            while (difat >= 0 && guard++ < numDifat + 1 && fatSectors.size < numFat) {
                val off = sectorOffset(difat)
                val perSector = sectorSize / 4 - 1
                for (i in 0 until perSector) {
                    val s = u32(off + i * 4).toInt()
                    if (s >= 0 && fatSectors.size < numFat) fatSectors.add(s)
                }
                difat = u32(off + perSector * 4).toInt()
            }
            val perFat = sectorSize / 4
            fat = IntArray(fatSectors.size * perFat)
            for ((idx, sec) in fatSectors.withIndex()) {
                val off = sectorOffset(sec)
                for (i in 0 until perFat) fat[idx * perFat + i] = u32(off + i * 4).toInt()
            }

            val dir = readFat(firstDir)
            var p = 0
            while (p + 128 <= dir.size) {
                val nameLen = ((dir[p + 0x40].toInt() and 0xFF) or ((dir[p + 0x41].toInt() and 0xFF) shl 8))
                val name = if (nameLen >= 2) String(dir, p, nameLen - 2, Charsets.UTF_16LE) else ""
                val type = dir[p + 0x42].toInt() and 0xFF
                val start = le32(dir, p + 0x74).toInt()
                val size = le32(dir, p + 0x78)
                dirEntries.add(DirEntry(name, type, start, size))
                p += 128
            }

            if (firstMiniFat >= 0) {
                val mf = readFat(firstMiniFat)
                miniFat = IntArray(mf.size / 4) { le32(mf, it * 4).toInt() }
            }
            val root = dirEntries.firstOrNull { it.type == 5 }
            if (root != null && root.start >= 0) {
                miniStream = readFat(root.start)
            }
        }

        fun stream(name: String): ByteArray? {
            val e = dirEntries.firstOrNull { it.type == 2 && it.name == name } ?: return null
            val size = e.size.toInt()
            val raw = if (size < miniCutoff) readMini(e.start) else readFat(e.start)
            return if (raw.size > size) raw.copyOf(size) else raw
        }

        private fun sectorOffset(sector: Int): Int = (sector + 1) * sectorSize

        /** خواندن زنجیره‌ای از سکتورهای معمولی. */
        private fun readFat(start: Int): ByteArray {
            val out = ByteArrayOutputStream()
            var s = start
            var guard = 0
            while (s >= 0 && guard++ <= fat.size + 1) {
                val off = sectorOffset(s)
                if (off < 0 || off >= data.size) break
                out.write(data, off, minOf(sectorSize, data.size - off))
                s = fat.getOrElse(s) { -2 }
            }
            return out.toByteArray()
        }

        /** خواندن زنجیره‌ای از سکتورهای کوچک (mini stream). */
        private fun readMini(start: Int): ByteArray {
            val out = ByteArrayOutputStream()
            var s = start
            var guard = 0
            while (s >= 0 && guard++ <= miniFat.size + 1) {
                val off = s * miniSectorSize
                if (off + miniSectorSize > miniStream.size) break
                out.write(miniStream, off, miniSectorSize)
                s = miniFat.getOrElse(s) { -2 }
            }
            return out.toByteArray()
        }

        private fun u16(o: Int) = (data[o].toInt() and 0xFF) or ((data[o + 1].toInt() and 0xFF) shl 8)
        private fun u32(o: Int) = le32(data, o)
        private fun le32(b: ByteArray, o: Int): Long =
            ((b[o].toLong() and 0xFF) or ((b[o + 1].toLong() and 0xFF) shl 8) or
                ((b[o + 2].toLong() and 0xFF) shl 16) or ((b[o + 3].toLong() and 0xFF) shl 24)).let {
                // مقدارهای ویژهٔ منفی (FREESECT/ENDOFCHAIN) را به Int منفی تبدیل می‌کنیم
                if (it >= 0x80000000L) it - 0x100000000L else it
            }
    }

    // ------------------------------------------------------------------ BIFF8 records

    private class Record(val id: Int, val data: ByteArray)

    private class Biff8(private val stream: ByteArray) {
        private var pos = 0

        private class SheetInfo(val name: String, val offset: Int, val type: Int)

        fun sheets(): List<SheetData> {
            pos = 0
            val infos = ArrayList<SheetInfo>()
            val sst = ArrayList<String>()
            var depth = 0
            var first = true
            while (true) {
                val chunk = nextRaw() ?: break
                val id = chunk.id
                if (id == 0x0809) {
                    val version = u16(chunk.data, 0)
                    if (first && version != 0x0600) {
                        throw UnsupportedFileException("این فایل xls بسیار قدیمی است. آن را در اکسل با «Save As» به xlsx تبدیل کنید.")
                    }
                    first = false
                    depth++
                    continue
                }
                if (id == 0x000A) {
                    depth--
                    if (depth <= 0) break
                    continue
                }
                if (depth != 1) continue
                when (id) {
                    0x002F -> throw UnsupportedFileException("فایل xls رمزدار است و قابل‌خواندن نیست.")
                    0x0085 -> {
                        val d = chunk.data
                        val offset = le32(d, 0).toInt()
                        val type = d[5].toInt() and 0xFF
                        val cch = d[6].toInt() and 0xFF
                        val unicode = (d[7].toInt() and 1) != 0
                        val name = if (unicode) String(d, 8, cch * 2, Charsets.UTF_16LE)
                        else String(d, 8, cch, Charsets.ISO_8859_1)
                        infos.add(SheetInfo(name, offset, type))
                    }
                    0x00FC -> {
                        val parts = ArrayList<ByteArray>()
                        parts.add(chunk.data)
                        while (peekId() == 0x003C) parts.add(nextRaw()!!.data)
                        readSst(parts, sst)
                    }
                }
            }

            val result = ArrayList<SheetData>()
            for (info in infos) {
                if (info.type != 0) continue
                result.add(SheetData(info.name, readSheet(info.offset, sst)))
            }
            if (result.isEmpty()) throw UnsupportedFileException("هیچ برگه‌ای در فایل xls پیدا نشد.")
            return result
        }

        private fun readSheet(offset: Int, sst: List<String>): List<List<String>> {
            pos = offset
            val cells = HashMap<Long, String>()
            var maxRow = -1
            var maxCol = -1
            var depth = 0
            var pendingFormula = -1L

            fun put(r: Int, c: Int, v: String) {
                if (v.isEmpty()) return
                cells[(r.toLong() shl 16) or c.toLong()] = v
                if (r > maxRow) maxRow = r
                if (c > maxCol) maxCol = c
            }

            while (true) {
                val rec = nextRaw() ?: break
                val d = rec.data
                when (rec.id) {
                    0x0809 -> depth++
                    0x000A -> {
                        depth--
                        if (depth <= 0) break
                    }
                    else -> if (depth == 1) {
                        when (rec.id) {
                            0x00FD -> put(u16(d, 0), u16(d, 2), sst.getOrElse(le32(d, 6).toInt()) { "" })
                            0x0203 -> put(u16(d, 0), u16(d, 2), number(readDouble(d, 6)))
                            0x027E -> put(u16(d, 0), u16(d, 2), number(rk(le32(d, 6))))
                            0x00BD -> {
                                val row = u16(d, 0)
                                val firstCol = u16(d, 2)
                                val count = (d.size - 6) / 6
                                for (i in 0 until count) {
                                    put(row, firstCol + i, number(rk(le32(d, 4 + i * 6 + 2))))
                                }
                            }
                            0x0204, 0x00D6 -> {
                                val len = u16(d, 6)
                                put(u16(d, 0), u16(d, 2), readInlineString(d, 8, len))
                            }
                            0x0006 -> {
                                val row = u16(d, 0)
                                val col = u16(d, 2)
                                if (d.size >= 14 && u16(d, 12) == 0xFFFF) {
                                    if ((d[6].toInt() and 0xFF) == 0) {
                                        pendingFormula = (row.toLong() shl 16) or col.toLong()
                                    }
                                } else if (d.size >= 14) {
                                    put(row, col, number(readDouble(d, 6)))
                                }
                            }
                            0x0207 -> if (pendingFormula >= 0) {
                                val len = u16(d, 0)
                                put((pendingFormula shr 16).toInt(), (pendingFormula and 0xFFFF).toInt(), readInlineString(d, 2, len))
                                pendingFormula = -1L
                            }
                        }
                    }
                }
            }

            val rows = ArrayList<List<String>>()
            for (r in 0..maxRow) {
                val row = ArrayList<String>()
                for (c in 0..maxCol) row.add(cells[(r.toLong() shl 16) or c.toLong()] ?: "")
                rows.add(row)
            }
            return dropTrailingBlankRows(rows)
        }

        // رشته‌ای با طول u16 که بلافاصله پس از آن بایت flags و کاراکترها می‌آید
        private fun readInlineString(d: ByteArray, start: Int, len: Int): String {
            if (start >= d.size) return ""
            val flags = d[start].toInt() and 0xFF
            val unicode = (flags and 1) != 0
            val rich = (flags and 8) != 0
            val ext = (flags and 4) != 0
            var p = start + 1
            if (rich) p += 2
            if (ext) p += 4
            val byteLen = if (unicode) len * 2 else len
            val end = minOf(d.size, p + byteLen)
            if (p >= end) return ""
            return if (unicode) String(d, p, end - p, Charsets.UTF_16LE) else String(d, p, end - p, Charsets.ISO_8859_1)
        }

        private fun peekId(): Int = if (pos + 4 <= stream.size) u16(stream, pos) else -1

        private fun nextRaw(): Record? {
            if (pos + 4 > stream.size) return null
            val id = u16(stream, pos)
            val len = u16(stream, pos + 2)
            if (pos + 4 + len > stream.size) return null
            val data = stream.copyOfRange(pos + 4, pos + 4 + len)
            pos += 4 + len
            return Record(id, data)
        }

        // ---------------------------------------------------------- Shared String Table

        private class Chunks(val parts: List<ByteArray>) {
            var part = 0
            var p = 0

            private fun normalize() {
                while (part < parts.size && p >= parts[part].size) {
                    part++
                    p = 0
                }
            }

            fun hasMore(): Boolean {
                normalize()
                return part < parts.size
            }

            fun u8(): Int {
                normalize()
                if (part >= parts.size) throw IllegalStateException("eof")
                return parts[part][p++].toInt() and 0xFF
            }

            fun u16(): Int = u8() or (u8() shl 8)

            fun u32(): Int = u16() or (u16() shl 16)

            fun skip(n: Int) {
                var left = n
                while (left > 0) {
                    normalize()
                    if (part >= parts.size) return
                    val take = minOf(left, parts[part].size - p)
                    p += take
                    left -= take
                }
            }

            fun chars(count: Int, unicodeInitial: Boolean): String {
                val sb = StringBuilder(count)
                var unicode = unicodeInitial
                var remaining = count
                while (remaining > 0) {
                    if (part >= parts.size) break
                    if (p >= parts[part].size) {
                        // ادامهٔ رشته در CONTINUE: ابتدا یک بایت flags جدید می‌آید
                        part++
                        p = 0
                        if (part >= parts.size) break
                        unicode = (parts[part][p++].toInt() and 1) != 0
                        continue
                    }
                    val avail = parts[part].size - p
                    if (unicode) {
                        val n = minOf(remaining, avail / 2)
                        if (n == 0) {
                            // بایت تکی در انتهای قطعه؛ نباید پیش بیاید
                            p = parts[part].size
                            continue
                        }
                        sb.append(String(parts[part], p, n * 2, Charsets.UTF_16LE))
                        p += n * 2
                        remaining -= n
                    } else {
                        val n = minOf(remaining, avail)
                        sb.append(String(parts[part], p, n, Charsets.ISO_8859_1))
                        p += n
                        remaining -= n
                    }
                }
                return sb.toString()
            }
        }

        private fun readSst(parts: List<ByteArray>, out: MutableList<String>) {
            val c = Chunks(parts)
            c.u32() // total
            val unique = c.u32()
            for (i in 0 until unique) {
                if (!c.hasMore()) break
                val cch = c.u16()
                val flags = c.u8()
                val unicode = (flags and 1) != 0
                val ext = (flags and 4) != 0
                val rich = (flags and 8) != 0
                val runs = if (rich) c.u16() else 0
                val extLen = if (ext) c.u32() else 0
                out.add(c.chars(cch, unicode))
                if (runs > 0) c.skip(runs * 4)
                if (extLen > 0) c.skip(extLen)
            }
        }

        // ---------------------------------------------------------- numbers

        private fun u16(b: ByteArray, o: Int) = (b[o].toInt() and 0xFF) or ((b[o + 1].toInt() and 0xFF) shl 8)

        private fun le32(b: ByteArray, o: Int): Long =
            (b[o].toLong() and 0xFF) or ((b[o + 1].toLong() and 0xFF) shl 8) or
                ((b[o + 2].toLong() and 0xFF) shl 16) or ((b[o + 3].toLong() and 0xFF) shl 24)

        private fun readDouble(b: ByteArray, o: Int): Double {
            var bits = 0L
            for (i in 7 downTo 0) bits = (bits shl 8) or (b[o + i].toLong() and 0xFF)
            return java.lang.Double.longBitsToDouble(bits)
        }

        private fun rk(v: Long): Double {
            val div100 = (v and 1L) != 0L
            val isInt = (v and 2L) != 0L
            var d: Double = if (isInt) {
                (v.toInt() shr 2).toDouble()
            } else {
                java.lang.Double.longBitsToDouble((v and 0xFFFFFFFCL) shl 32)
            }
            if (div100) d /= 100.0
            return d
        }

        private fun number(d: Double): String {
            if (d.isNaN() || d.isInfinite()) return ""
            if (d == Math.rint(d) && Math.abs(d) < 1e15) return d.toLong().toString()
            return BigDecimal(java.lang.Double.toString(d)).stripTrailingZeros().toPlainString()
        }
    }
}
