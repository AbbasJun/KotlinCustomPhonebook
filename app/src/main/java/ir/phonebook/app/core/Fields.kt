package ir.phonebook.app.core

/**
 * فیلدهای دفترچه تلفن. ترتیب این enum ترتیب پیش‌فرض ستون‌ها در فایل ورودی است
 * و [key] همان عنوان انگلیسی ستون در فایل‌های اکسل است.
 */
enum class ContactField(val key: String, val label: String, aliases: List<String>) {
    Mobile(
        "Mobile", "موبایل",
        listOf("mobile", "موبایل", "همراه", "شماره موبایل", "شماره همراه", "تلفن همراه", "cell", "cellphone", "gsm", "mobilenumber", "mobileno")
    ),
    FirstName("FirstName", "نام", listOf("firstname", "name", "نام", "اسم", "نام کوچک", "givenname")),
    LastName(
        "LastName", "نام خانوادگی",
        listOf("lastname", "surname", "family", "familyname", "نام خانوادگی", "فامیل", "فامیلی", "خانوادگی")
    ),
    CompanyName(
        "CompanyName", "شرکت / سازمان",
        listOf("companyname", "company", "organization", "شرکت", "نام شرکت", "سازمان", "محل کار")
    ),
    Email("Email", "ایمیل", listOf("email", "mail", "emailaddress", "ایمیل", "پست الکترونیک", "پست الکترونیکی")),
    NickName("NicName", "لقب", listOf("nicname", "nickname", "لقب", "نام مستعار")),
    Gender("Gender", "جنسیت", listOf("gender", "sex", "جنسیت")),
    Phone("Phone", "تلفن ثابت", listOf("phone", "tel", "telephone", "تلفن", "تلفن ثابت", "ثابت", "شماره تلفن")),
    Fax("Fax", "فکس", listOf("fax", "فکس", "نمابر")),
    PostalCode("PostalCode", "کد پستی", listOf("postalcode", "zip", "zipcode", "postcode", "کد پستی")),
    Address("Address", "آدرس", listOf("address", "آدرس", "نشانی", "ادرس"));

    /** نام‌های مجاز برای عنوان ستون، به صورت کلید نرمال‌شده. */
    val aliasKeys: Set<String> = aliases.map { Fa.key(it) }.toSet() + Fa.key(key)
}

/** تشخیص خودکار نگاشت ستون‌ها از روی ردیف عنوان. */
object HeaderDetector {
    /** برای هر ستون، فیلد مطابق را برمی‌گرداند (یا null). هر فیلد حداکثر یک‌بار انتخاب می‌شود. */
    fun detect(row: List<String>): List<ContactField?> {
        val used = HashSet<ContactField>()
        return row.map { cell ->
            val k = Fa.key(cell)
            val f = if (k.isEmpty()) null else ContactField.values().firstOrNull { k in it.aliasKeys }
            if (f != null && used.add(f)) f else null
        }
    }

    /** اگر ردیف اول واقعاً عنوان ستون باشد true می‌دهد. */
    fun looksLikeHeader(detected: List<ContactField?>): Boolean {
        val n = detected.count { it != null }
        return n >= 2 || (n == 1 && detected.contains(ContactField.Mobile))
    }
}
