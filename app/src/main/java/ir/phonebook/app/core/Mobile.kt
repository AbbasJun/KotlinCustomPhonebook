package ir.phonebook.app.core

/** نرمال‌سازی و اعتبارسنجی شماره موبایل ایران (قالب نهایی: 09xxxxxxxxx). */
object MobileNormalizer {
    private val trailingZeroDecimals = Regex("\\.0+$")

    /** شماره معتبر را به صورت 09xxxxxxxxx برمی‌گرداند، در غیر این صورت null. */
    fun normalize(raw: String): String? {
        val latin = Digits.toLatin(raw.trim()).replace(trailingZeroDecimals, "")
        var d = latin.filter { it in '0'..'9' }
        if (d.isEmpty()) return null
        if (d.startsWith("0098")) {
            d = d.substring(4)
        } else if (d.startsWith("98") && d.length == 12) {
            d = d.substring(2)
        }
        if (d.length == 10 && d[0] == '9') d = "0$d"
        return if (d.length == 11 && d.startsWith("09")) d else null
    }

    fun isValid(raw: String): Boolean = normalize(raw) != null
}
