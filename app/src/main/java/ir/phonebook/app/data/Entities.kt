package ir.phonebook.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "contacts", indices = [Index(value = ["mobile"], unique = true)])
data class Contact(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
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
    /** نام قابل‌نمایش: نام و نام خانوادگی، وگرنه لقب، وگرنه شرکت، وگرنه شماره. */
    val displayName: String
        get() = "$firstName $lastName".trim()
            .ifEmpty { nickName }
            .ifEmpty { companyName }
            .ifEmpty { mobile }
}

@Entity(tableName = "contact_groups", indices = [Index(value = ["name"], unique = true)])
data class Group(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
)

@Entity(
    tableName = "memberships",
    primaryKeys = ["contactId", "groupId"],
    foreignKeys = [
        ForeignKey(entity = Contact::class, parentColumns = ["id"], childColumns = ["contactId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Group::class, parentColumns = ["id"], childColumns = ["groupId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("groupId")],
)
data class Membership(val contactId: Long, val groupId: Long)

/** نتیجهٔ کوئری گروه‌ها همراه با تعداد اعضا. */
data class GroupInfo(val id: Long, val name: String, val count: Int)

data class IdMobile(val id: Long, val mobile: String)
