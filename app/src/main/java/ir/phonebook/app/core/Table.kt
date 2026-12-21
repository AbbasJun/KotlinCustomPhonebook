package ir.phonebook.app.core

/** یک برگه (Sheet) از فایل ورودی: نام + ردیف‌ها. */
data class SheetData(val name: String, val rows: List<List<String>>) {
    val columnCount: Int get() = rows.maxOfOrNull { it.size } ?: 0
}

/** خطایی که پیامش برای نمایش مستقیم به کاربر مناسب است. */
class UnsupportedFileException(message: String) : Exception(message)

/** خواندن فایل‌های ورودی با توجه به نوع واقعی آن‌ها (پسوند + محتوا). */
object TableReader {
    fun read(fileName: String, bytes: ByteArray): List<SheetData> {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val isZip = bytes.size > 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()
        val isOle = bytes.size > 8 &&
            bytes[0] == 0xD0.toByte() && bytes[1] == 0xCF.toByte() &&
            bytes[2] == 0x11.toByte() && bytes[3] == 0xE0.toByte()

        val sheets: List<SheetData> = when {
            isZip -> XlsxReader.read(bytes)
            isOle -> XlsReader.read(bytes)
            ext == "txt" -> listOf(TextReader.readNumbers(bytes))
            else -> {
                val text = TextReader.decode(bytes)
                if (text.trimStart().startsWith("<")) {
                    throw UnsupportedFileException("این فایل از نوع اکسل/متنی قابل‌خواندن نیست. آن را در اکسل باز کنید و با «Save As» به‌صورت xlsx ذخیره کنید.")
                }
                listOf(CsvReader.read(text))
            }
        }
        if (sheets.all { it.rows.isEmpty() }) {
            throw UnsupportedFileException("فایل خالی است یا اطلاعاتی در آن پیدا نشد.")
        }
        return sheets
    }
}
