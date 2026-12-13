package com.chayasimchi.smsgroups.models

import androidx.room.Entity
import androidx.room.PrimaryKey

val GROUP_SYMBOLS = listOf("\"", "*", "#", "@", "!", "~", "^", "&")

@Entity(tableName = "groups")
data class Group(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val symbol: String,
    val imagePath: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "group_members")
data class GroupMember(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val groupId: Long,
    val name: String,
    val phoneNumber: String,
    val imagePath: String? = null
)

@Entity(tableName = "messages")
data class Message(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val groupId: Long,
    val senderName: String,
    val content: String,
    val isOutgoing: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)
