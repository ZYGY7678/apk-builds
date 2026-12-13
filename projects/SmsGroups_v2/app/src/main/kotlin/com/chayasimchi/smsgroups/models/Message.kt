package com.chayasimchi.smsgroups.models

data class Message(
    val id: Long = 0,
    val groupId: Long,
    val senderName: String,
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isOutgoing: Boolean = false,
    val senderPhone: String = ""
)