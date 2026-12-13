package com.chayasimchi.smsgroups.models

data class Group(
    val id: Long = 0,
    val name: String,
    val symbol: String, // ", *, #, @
    val members: MutableList<Contact> = mutableListOf(),
    val imagePath: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)