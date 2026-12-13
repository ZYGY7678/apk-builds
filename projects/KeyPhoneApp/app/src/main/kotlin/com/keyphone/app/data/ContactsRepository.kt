package com.keyphone.app.data

import android.content.Context
import android.provider.ContactsContract
import com.keyphone.app.models.Contact

/**
 * שכבת גישה לאנשי הקשר של המכשיר - סעיף 15, 25, 26 במפרט
 */
class ContactsRepository(private val context: Context) {

    fun getAllContacts(): List<Contact> {
        val result = mutableListOf<Contact>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.PHOTO_URI,
            ContactsContract.CommonDataKinds.Phone.STARRED
        )

        val cursor = context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            null,
            null,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
        )

        cursor?.use {
            while (it.moveToNext()) {
                result.add(
                    Contact(
                        id = it.getLong(it.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)),
                        name = it.getString(it.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)) ?: "",
                        phoneNumber = it.getString(it.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)) ?: "",
                        photoUri = it.getString(it.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.PHOTO_URI)),
                        isFavorite = it.getInt(it.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.STARRED)) == 1
                    )
                )
            }
        }
        return result
    }

    fun getFavorites(): List<Contact> = getAllContacts().filter { it.isFavorite }

    /** חיפוש לפי שם או מספר - סעיף 17 במפרט */
    fun search(query: String): List<Contact> {
        if (query.isEmpty()) return emptyList()
        return getAllContacts().filter {
            it.name.contains(query, ignoreCase = true) || it.phoneNumber.contains(query)
        }
    }

    fun findByNumber(number: String): Contact? {
        return getAllContacts().firstOrNull { it.phoneNumber.replace(" ", "").replace("-", "") ==
                number.replace(" ", "").replace("-", "") }
    }
}