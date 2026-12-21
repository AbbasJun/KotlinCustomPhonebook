package ir.phonebook.app.core

/** تبدیل ارقام فارسی/عربی به لاتین. */
object Digits {
    fun toLatin(s: String): String {
        if (s.isEmpty()) return s
        val sb = StringBuilder(s.length)
        for (ch in s) {
            when (ch) {
                in '\u06F0'..'\u06F9' -> sb.append('0' + (ch - '\u06F0'))
                in '\u0660'..'\u0669' -> sb.append('0' + (ch - '\u0660'))
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }
}

/** ابزارهای یکدست‌سازی متن فارسی. */
object Fa {
    private val spaces = Regex("\\s+")

    /** «ي» و «ك» عربی را به «ی» و «ک» فارسی تبدیل می‌کند و فاصله‌های اضافه را حذف می‌کند. */
    fun clean(s: String): String {
        if (s.isEmpty()) return s
        val sb = StringBuilder(s.length)
        for (ch in s) {
            sb.append(
                when (ch) {
                    '\u064A', '\u0649' -> '\u06CC' // ي ى -> ی
                    '\u0643' -> '\u06A9'           // ك -> ک
                    '\u00A0' -> ' '
                    else -> ch
                }
            )
        }
        return sb.toString().trim().replace(spaces, " ")
    }

    /**
     * کلید مقایسه: حروف کوچک، ارقام لاتین، بدون فاصله/نیم‌فاصله/اعراب.
     * برای تشخیص عنوان ستون‌ها و جستجو استفاده می‌شود.
     */
    fun key(s: String): String {
        if (s.isEmpty()) return s
        val src = Digits.toLatin(clean(s))
        val sb = StringBuilder(src.length)
        for (c0 in src) {
            val c = when (c0) {
                '\u0622', '\u0623', '\u0625' -> '\u0627' // آ أ إ -> ا
                '\u0629', '\u06C0' -> '\u0647'           // ة ۀ -> ه
                '\u0624' -> '\u0648'                     // ؤ -> و
                else -> c0
            }
            if (c.isWhitespace()) continue
            if (c in SKIPPED) continue
            sb.append(c.lowercaseChar())
        }
        return sb.toString()
    }

    private const val SKIPPED = "_-.:*\u200c\u200d\u200e\u200f\u064b\u064c\u064d\u064e\u064f\u0650\u0651\u0652"
}
