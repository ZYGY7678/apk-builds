package com.keyphone.app.models

data class Contact(
    val id: Long,
    val name: String,
    val phoneNumber: String,
    val photoUri: String?,
    val isFavorite: Boolean = false
)