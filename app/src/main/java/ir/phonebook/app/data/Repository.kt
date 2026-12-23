package ir.phonebook.app.data

import androidx.room.withTransaction
import ir.phonebook.app.core.ContactDraft
import kotlinx.coroutines.flow.Flow

enum class PickMode(val label: String) {
    ALL("همه"),
    FIRST("N نفر اول"),
    RANDOM("N نفر تصادفی"),
}

/** قانون انتخاب از یک گروه برای خروجی. */
data class GroupRule(val mode: PickMode = PickMode.ALL, val count: Int = 10)

class ImportReport(
    val added: Int,
    val updated: Int,
    val existingSkipped: Int,
    val invalid: Int,
    val duplicatesMerged: Int,
    val groupsTouched: Int,
    val invalidSamples: List<String>,
)

sealed class SaveResult {
    data class Saved(val id: Long) : SaveResult()
    object DuplicateMobile : SaveResult()
}

class PhoneBookRepository(private val db: AppDatabase) {
    private val dao = db.dao()

    companion object {
        /** شناسهٔ ویژه برای «همهٔ مخاطبین» در قوانین خروجی. */
        const val ALL_CONTACTS = -1L
        private const val CHUNK = 500
    }

    fun observeContacts(): Flow<List<Contact>> = dao.observeContacts()
    fun observeGroups(): Flow<List<GroupInfo>> = dao.observeGroups()
    fun observeMemberships(): Flow<List<Membership>> = dao.observeMemberships()

    suspend fun contact(id: Long): Contact? = dao.contactById(id)
    suspend fun groupIdsOf(contactId: Long): List<Long> = dao.groupIdsOfContact(contactId)
    suspend fun contactsByIds(ids: Collection<Long>): List<Contact> =
        ids.toList().chunked(CHUNK).flatMap { dao.contactsByIds(it) }

    /** ذخیرهٔ مخاطب جدید یا ویرایش‌شده همراه با گروه‌هایش. */
    suspend fun saveContact(contact: Contact, groupIds: Set<Long>): SaveResult = db.withTransaction {
        val clash = dao.idByMobile(contact.mobile)
        if (clash != null && clash != contact.id) return@withTransaction SaveResult.DuplicateMobile
        val id = if (contact.id == 0L) {
            dao.insertContact(contact)
        } else {
            dao.updateContact(contact)
            contact.id
        }
        dao.clearMemberships(id)
        dao.insertMemberships(groupIds.map { Membership(id, it) })
        SaveResult.Saved(id)
    }

    suspend fun deleteContacts(ids: Collection<Long>) = db.withTransaction {
        ids.toList().chunked(CHUNK).forEach { dao.deleteContacts(it) }
    }

    suspend fun deleteEverything() = db.withTransaction {
        dao.deleteAllContacts()
        dao.deleteAllGroups()
    }

    // ---------------------------------------------------------------- groups

    /** گروه جدید می‌سازد؛ اگر نام تکراری یا خالی باشد null برمی‌گرداند. */
    suspend fun createGroup(name: String): Long? {
        val n = name.trim()
        if (n.isEmpty() || dao.groupIdByName(n) != null) return null
        val id = dao.insertGroup(Group(name = n))
        return if (id > 0) id else null
    }

    suspend fun renameGroup(id: Long, name: String): Boolean {
        val n = name.trim()
        val existing = dao.groupIdByName(n)
        if (n.isEmpty() || (existing != null && existing != id)) return false
        dao.renameGroup(id, n)
        return true
    }

    suspend fun deleteGroup(id: Long) = dao.deleteGroup(id)

    /** گروه جدید با اعضای داده‌شده می‌سازد؛ اگر [moveFromGroup] داده شود، آن‌ها از گروه قبلی خارج می‌شوند. */
    suspend fun createGroupFrom(name: String, contactIds: Collection<Long>, moveFromGroup: Long?): Long? =
        db.withTransaction {
            val gid = createGroup(name) ?: return@withTransaction null
            dao.insertMemberships(contactIds.map { Membership(it, gid) })
            if (moveFromGroup != null) {
                contactIds.toList().chunked(CHUNK).forEach { dao.removeFromGroup(moveFromGroup, it) }
            }
            gid
        }

    /** یک گروه را به [parts] گروه تقریباً مساوی تقسیم می‌کند (به ترتیب یا تصادفی). */
    suspend fun splitGroup(groupId: Long, parts: Int, random: Boolean, baseName: String, deleteOriginal: Boolean): Int =
        db.withTransaction {
            val all = dao.membersOfGroup(groupId)
            val members = if (random) all.shuffled() else all
            val size = members.size
            for (i in 0 until parts) {
                val chunk = members.subList(size * i / parts, size * (i + 1) / parts)
                var name = "$baseName - بخش ${i + 1}"
                var n = 2
                while (dao.groupIdByName(name) != null) {
                    name = "$baseName - بخش ${i + 1} ($n)"
                    n++
                }
                val gid = dao.insertGroup(Group(name = name))
                dao.insertMemberships(chunk.map { Membership(it.id, gid) })
            }
            if (deleteOriginal) dao.deleteGroup(groupId)
            parts
        }

    suspend fun addToGroup(contactIds: Collection<Long>, groupId: Long) = db.withTransaction {
        dao.insertMemberships(contactIds.map { Membership(it, groupId) })
    }

    suspend fun removeFromGroup(contactIds: Collection<Long>, groupId: Long) = db.withTransaction {
        contactIds.toList().chunked(CHUNK).forEach { dao.removeFromGroup(groupId, it) }
    }

    // ---------------------------------------------------------------- import

    /**
     * @param items فهرست (نام گروه یا null، مخاطبین). هر مخاطب با شمارهٔ تکراری ادغام می‌شود.
     * @param overwrite اگر true باشد اطلاعات غیرخالی فایل روی مخاطب موجود می‌نشیند.
     */
    suspend fun importDrafts(
        items: List<Pair<String?, List<ContactDraft>>>,
        overwrite: Boolean,
        invalidCount: Int,
        invalidSamples: List<String>,
        duplicatesMerged: Int,
    ): ImportReport = db.withTransaction {
        val idByMobile = HashMap<String, Long>()
        dao.idMobiles().forEach { idByMobile[it.mobile] = it.id }
        var added = 0
        var updated = 0
        var skipped = 0
        val touchedGroups = HashSet<Long>()

        for ((groupName, drafts) in items) {
            val gid: Long? = groupName?.trim()?.takeIf { it.isNotEmpty() }?.let { name ->
                dao.groupIdByName(name) ?: dao.insertGroup(Group(name = name))
            }
            if (gid != null) touchedGroups.add(gid)
            val members = ArrayList<Membership>(drafts.size)
            for (d in drafts) {
                val existingId = idByMobile[d.mobile]
                val id: Long
                if (existingId == null) {
                    id = dao.insertContact(d.toContact())
                    idByMobile[d.mobile] = id
                    added++
                } else {
                    id = existingId
                    if (overwrite) {
                        val old = dao.contactById(existingId)
                        if (old != null) {
                            dao.updateContact(old.mergedWith(d))
                            updated++
                        }
                    } else {
                        skipped++
                    }
                }
                if (gid != null) members.add(Membership(id, gid))
            }
            if (members.isNotEmpty()) dao.insertMemberships(members)
        }
        ImportReport(added, updated, skipped, invalidCount, duplicatesMerged, touchedGroups.size, invalidSamples)
    }

    // ---------------------------------------------------------------- export

    /** شماره‌ها را طبق قوانین گروه‌ها و افراد انتخابی می‌سازد (بدون تکرار). */
    suspend fun buildNumbers(rules: Map<Long, GroupRule>, manualIds: Set<Long>): List<String> {
        val result = LinkedHashSet<String>()
        for ((gid, rule) in rules) {
            val members = if (gid == ALL_CONTACTS) dao.allContacts().sortedBy { it.id } else dao.membersOfGroup(gid)
            val picked = when (rule.mode) {
                PickMode.ALL -> members
                PickMode.FIRST -> members.take(rule.count.coerceAtLeast(0))
                PickMode.RANDOM -> members.shuffled().take(rule.count.coerceAtLeast(0))
            }
            picked.forEach { result.add(it.mobile) }
        }
        contactsByIds(manualIds).sortedBy { it.id }.forEach { result.add(it.mobile) }
        return result.toList()
    }

    /** برای فایل پشتیبان: هر گروه با اعضایش + مخاطبین بدون گروه. */
    suspend fun backupData(): List<Pair<String, List<ContactDraft>>> {
        val out = ArrayList<Pair<String, List<ContactDraft>>>()
        val grouped = HashSet<Long>()
        for (g in dao.allGroups()) {
            val members = dao.membersOfGroup(g.id)
            members.forEach { grouped.add(it.id) }
            out.add(g.name to members.map { it.toDraft() })
        }
        val rest = dao.allContacts().filter { it.id !in grouped }.sortedBy { it.id }
        if (rest.isNotEmpty()) out.add("بدون گروه" to rest.map { it.toDraft() })
        if (out.isEmpty()) out.add("مخاطبین" to emptyList())
        return out
    }
}

fun ContactDraft.toContact() = Contact(
    mobile = mobile, firstName = firstName, lastName = lastName, companyName = companyName,
    email = email, nickName = nickName, gender = gender, phone = phone, fax = fax,
    postalCode = postalCode, address = address,
)

fun Contact.toDraft() = ContactDraft(
    mobile = mobile, firstName = firstName, lastName = lastName, companyName = companyName,
    email = email, nickName = nickName, gender = gender, phone = phone, fax = fax,
    postalCode = postalCode, address = address,
)

/** مقدارهای غیرخالی [d] را روی این مخاطب می‌نشاند. */
fun Contact.mergedWith(d: ContactDraft) = copy(
    firstName = d.firstName.ifEmpty { firstName },
    lastName = d.lastName.ifEmpty { lastName },
    companyName = d.companyName.ifEmpty { companyName },
    email = d.email.ifEmpty { email },
    nickName = d.nickName.ifEmpty { nickName },
    gender = d.gender.ifEmpty { gender },
    phone = d.phone.ifEmpty { phone },
    fax = d.fax.ifEmpty { fax },
    postalCode = d.postalCode.ifEmpty { postalCode },
    address = d.address.ifEmpty { address },
)
