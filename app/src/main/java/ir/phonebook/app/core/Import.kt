package ir.phonebook.app.core

/** اطلاعات یک مخاطب پس از خواندن از فایل (مستقل از دیتابیس). */
data class ContactDraft(
    val mobile: String,
    val firstName: String = "",
    val lastName: String = "",
    val companyName: String = "",
    val email: String = "",
    val nickName: String = "",
    val gender: String = "",
    val phone: String = "",
    val fax: String = "",
    val postalCode: String = "",
    val address: String = "",
) {
    /** فیلدهای خالیِ این مخاطب را از [other] پر می‌کند. */
    fun fillBlanksFrom(other: ContactDraft) = copy(
        firstName = firstName.ifEmpty { other.firstName },
        lastName = lastName.ifEmpty { other.lastName },
        companyName = companyName.ifEmpty { other.companyName },
        email = email.ifEmpty { other.email },
        nickName = nickName.ifEmpty { other.nickName },
        gender = gender.ifEmpty { other.gender },
        phone = phone.ifEmpty { other.phone },
        fax = fax.ifEmpty { other.fax },
        postalCode = postalCode.ifEmpty { other.postalCode },
        address = address.ifEmpty { other.address },
    )

    fun value(field: ContactField): String = when (field) {
        ContactField.Mobile -> mobile
        ContactField.FirstName -> firstName
        ContactField.LastName -> lastName
        ContactField.CompanyName -> companyName
        ContactField.Email -> email
        ContactField.NickName -> nickName
        ContactField.Gender -> gender
        ContactField.Phone -> phone
        ContactField.Fax -> fax
        ContactField.PostalCode -> postalCode
        ContactField.Address -> address
    }
}

data class InvalidRow(val rowNumber: Int, val rawValue: String)

class ParseResult(
    val contacts: List<ContactDraft>,
    val invalid: List<InvalidRow>,
    /** تعداد ردیف‌هایی که شمارهٔ تکراری داشتند و ادغام شدند. */
    val duplicatesMerged: Int,
)

object ImportMapper {
    const val GENDER_MALE = "مرد"
    const val GENDER_FEMALE = "زن"

    private val male = setOf("male", "m", "man", "مرد", "اقا", "اقای", "آقا", "آقای", "پسر")
    private val female = setOf("female", "f", "woman", "زن", "خانم", "بانو", "دختر")

    fun normalizeGender(raw: String): String {
        val k = Fa.key(raw)
        return when {
            k in male.map { Fa.key(it) } -> GENDER_MALE
            k in female.map { Fa.key(it) } -> GENDER_FEMALE
            else -> ""
        }
    }

    /**
     * یک برگه را با نگاشت ستون‌ها به مخاطب تبدیل می‌کند.
     * @param mapping برای هر ستون، فیلد مربوطه یا null (نادیده گرفتن)
     */
    fun parse(sheet: SheetData, mapping: List<ContactField?>, hasHeader: Boolean): ParseResult {
        val mobileCol = mapping.indexOf(ContactField.Mobile)
        require(mobileCol >= 0) { "ستون موبایل مشخص نشده است." }

        val byMobile = LinkedHashMap<String, ContactDraft>()
        val invalid = ArrayList<InvalidRow>()
        var duplicates = 0
        val start = if (hasHeader) 1 else 0

        for (i in start until sheet.rows.size) {
            val row = sheet.rows[i]
            if (row.all { it.isBlank() }) continue
            val raw = row.getOrNull(mobileCol)?.trim().orEmpty()
            val mobile = MobileNormalizer.normalize(raw)
            if (mobile == null) {
                invalid.add(InvalidRow(i + 1, raw))
                continue
            }
            fun cell(field: ContactField): String {
                val col = mapping.indexOf(field)
                if (col < 0) return ""
                val v = row.getOrNull(col) ?: return ""
                return when (field) {
                    ContactField.Phone, ContactField.Fax, ContactField.PostalCode -> Digits.toLatin(Fa.clean(v))
                    ContactField.Email -> Fa.clean(v).lowercase()
                    ContactField.Gender -> normalizeGender(v)
                    else -> Fa.clean(v)
                }
            }
            val draft = ContactDraft(
                mobile = mobile,
                firstName = cell(ContactField.FirstName),
                lastName = cell(ContactField.LastName),
                companyName = cell(ContactField.CompanyName),
                email = cell(ContactField.Email),
                nickName = cell(ContactField.NickName),
                gender = cell(ContactField.Gender),
                phone = cell(ContactField.Phone),
                fax = cell(ContactField.Fax),
                postalCode = cell(ContactField.PostalCode),
                address = cell(ContactField.Address),
            )
            val existing = byMobile[mobile]
            if (existing == null) {
                byMobile[mobile] = draft
            } else {
                duplicates++
                byMobile[mobile] = existing.fillBlanksFrom(draft)
            }
        }
        return ParseResult(byMobile.values.toList(), invalid, duplicates)
    }

    /** نگاشت پیش‌فرض بر اساس ترتیب فیلدها: ستون اول موبایل، دوم نام، ... */
    fun defaultMapping(columns: Int): List<ContactField?> {
        val all = ContactField.values()
        return List(columns) { all.getOrNull(it) }
    }
}
