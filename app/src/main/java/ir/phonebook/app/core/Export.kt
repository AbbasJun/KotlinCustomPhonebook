package ir.phonebook.app.core

enum class ExportFormat(val label: String, val extension: String, val mime: String) {
    TXT("متنی (TXT)", "txt", "text/plain"),
    XLSX("اکسل (XLSX)", "xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
}

enum class Separator(val label: String, val text: String) {
    NEWLINE("هر شماره در یک خط (Enter)", "\n"),
    COMMA("ویرگول ( , )", ","),
    SEMICOLON("نقطه‌ویرگول ( ; )", ";"),
    PIPE("خط عمودی ( | )", "|"),
}

object ExportFormatter {
    /** فایل TXT شماره‌ها (UTF-8). برای سایت‌های پیامک: جداکنندهٔ Enter یا یکی از , ; | */
    fun txt(numbers: List<String>, separator: Separator): ByteArray =
        numbers.joinToString(separator.text).toByteArray(Charsets.UTF_8)

    /** فایل اکسل: شماره‌ها در Sheet1 ستون A، ردیف اول عنوان است (سایت‌های پیامک ردیف اول را نادیده می‌گیرند). */
    fun xlsx(numbers: List<String>): ByteArray {
        val rows = ArrayList<List<String>>(numbers.size + 1)
        rows.add(listOf("Mobile"))
        numbers.forEach { rows.add(listOf(it)) }
        return XlsxWriter.write(listOf(SheetData("Sheet1", rows)))
    }

    fun numbersFile(numbers: List<String>, format: ExportFormat, separator: Separator): ByteArray =
        when (format) {
            ExportFormat.TXT -> txt(numbers, separator)
            ExportFormat.XLSX -> xlsx(numbers)
        }

    /** فایل پشتیبان/نمونه: هر گروه یک برگه با ستون‌های کامل (قابل ورود دوباره به برنامه). */
    fun backupXlsx(groups: List<Pair<String, List<ContactDraft>>>): ByteArray {
        val fields = ContactField.values()
        val sheets = groups.map { (name, contacts) ->
            val rows = ArrayList<List<String>>(contacts.size + 1)
            rows.add(fields.map { it.key })
            contacts.forEach { c -> rows.add(fields.map { c.value(it) }) }
            SheetData(name, rows)
        }
        return XlsxWriter.write(sheets, rightToLeft = true)
    }

    fun sampleXlsx(): ByteArray {
        val g1 = listOf(
            ContactDraft("09120000001", "علی", "رضایی", "شرکت نمونه", "ali@example.com", "علی‌آقا", ImportMapper.GENDER_MALE, "02112345678", "", "1234567890", "تهران، خیابان نمونه"),
            ContactDraft("09120000002", "مریم", "احمدی", "", "", "", ImportMapper.GENDER_FEMALE),
        )
        val g2 = listOf(
            ContactDraft("09350000003", "حسین", "کریمی"),
            ContactDraft("09350000004", "زهرا", "موسوی"),
        )
        return backupXlsx(listOf("مشتریان" to g1, "همکاران" to g2))
    }
}
