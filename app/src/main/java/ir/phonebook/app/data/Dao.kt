package ir.phonebook.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PhoneBookDao {
    // ---- contacts
    @Query("SELECT * FROM contacts")
    fun observeContacts(): Flow<List<Contact>>

    @Query("SELECT * FROM contacts")
    suspend fun allContacts(): List<Contact>

    @Query("SELECT * FROM contacts WHERE id = :id")
    suspend fun contactById(id: Long): Contact?

    @Query("SELECT * FROM contacts WHERE id IN (:ids)")
    suspend fun contactsByIds(ids: List<Long>): List<Contact>

    @Query("SELECT id, mobile FROM contacts")
    suspend fun idMobiles(): List<IdMobile>

    @Query("SELECT id FROM contacts WHERE mobile = :mobile LIMIT 1")
    suspend fun idByMobile(mobile: String): Long?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertContact(contact: Contact): Long

    @Update
    suspend fun updateContact(contact: Contact)

    @Query("DELETE FROM contacts WHERE id IN (:ids)")
    suspend fun deleteContacts(ids: List<Long>)

    @Query("DELETE FROM contacts")
    suspend fun deleteAllContacts()

    @Query("DELETE FROM contact_groups")
    suspend fun deleteAllGroups()

    // ---- groups
    @Query(
        "SELECT g.id AS id, g.name AS name, COUNT(m.contactId) AS count " +
            "FROM contact_groups g LEFT JOIN memberships m ON m.groupId = g.id " +
            "GROUP BY g.id, g.name ORDER BY g.name"
    )
    fun observeGroups(): Flow<List<GroupInfo>>

    @Query("SELECT * FROM contact_groups ORDER BY name")
    suspend fun allGroups(): List<Group>

    @Query("SELECT id FROM contact_groups WHERE name = :name LIMIT 1")
    suspend fun groupIdByName(name: String): Long?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGroup(group: Group): Long

    @Query("UPDATE contact_groups SET name = :name WHERE id = :id")
    suspend fun renameGroup(id: Long, name: String)

    @Query("DELETE FROM contact_groups WHERE id = :id")
    suspend fun deleteGroup(id: Long)

    // ---- memberships
    @Query("SELECT * FROM memberships")
    fun observeMemberships(): Flow<List<Membership>>

    @Query("SELECT groupId FROM memberships WHERE contactId = :contactId")
    suspend fun groupIdsOfContact(contactId: Long): List<Long>

    @Query(
        "SELECT c.* FROM contacts c INNER JOIN memberships m ON m.contactId = c.id " +
            "WHERE m.groupId = :groupId ORDER BY c.id"
    )
    suspend fun membersOfGroup(groupId: Long): List<Contact>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMemberships(items: List<Membership>)

    @Query("DELETE FROM memberships WHERE contactId = :contactId")
    suspend fun clearMemberships(contactId: Long)

    @Query("DELETE FROM memberships WHERE groupId = :groupId AND contactId IN (:contactIds)")
    suspend fun removeFromGroup(groupId: Long, contactIds: List<Long>)
}
