package com.chayasimchi.smsgroups.models

data class Contact(
    val id: Long = 0,
    val name: String,
    val phoneNumber: String,
    val imagePath: String? = null
)