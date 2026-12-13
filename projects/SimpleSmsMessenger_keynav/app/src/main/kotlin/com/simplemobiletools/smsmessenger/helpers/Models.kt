package com.simplemobiletools.smsmessenger.helpers

data class Conversation(
    val threadId: Long,
    val snippet: String,
    val date: Int,
    val read: Boolean,
    val title: String,
    val photoUri: String,
    val isGroupConversation: Boolean,
    val phoneNumber: String
)

data class Message(
    val id: Long,
    val body: String,
    val type: Int,   // 1 = inbox, 2 = sent
    val date: Int,
    val read: Boolean,
    val threadId: Long,
    val address: String,
    val status: Int = MESSAGE_SENT
)
