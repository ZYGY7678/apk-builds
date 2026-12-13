package com.chayasimchi.smsgroups.database

import androidx.room.*
import com.chayasimchi.smsgroups.models.Group
import com.chayasimchi.smsgroups.models.GroupMember
import com.chayasimchi.smsgroups.models.Message
import kotlinx.coroutines.flow.Flow

@Dao
interface GroupDao {
    @Query("SELECT * FROM groups ORDER BY createdAt DESC")
    fun getAllGroups(): Flow<List<Group>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroup(group: Group): Long

    @Update
    suspend fun updateGroup(group: Group)

    @Delete
    suspend fun deleteGroup(group: Group)

    @Query("SELECT * FROM groups WHERE id = :id")
    suspend fun getGroupById(id: Long): Group?
}

@Dao
interface GroupMemberDao {
    @Query("SELECT * FROM group_members WHERE groupId = :groupId")
    suspend fun getMembersOfGroup(groupId: Long): List<GroupMember>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMember(member: GroupMember)

    @Delete
    suspend fun deleteMember(member: GroupMember)

    @Query("DELETE FROM group_members WHERE groupId = :groupId")
    suspend fun deleteAllMembersOfGroup(groupId: Long)
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE groupId = :groupId ORDER BY timestamp ASC")
    fun getMessagesForGroup(groupId: Long): Flow<List<Message>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: Message)

    @Query("DELETE FROM messages WHERE groupId = :groupId")
    suspend fun deleteMessagesForGroup(groupId: Long)
}
