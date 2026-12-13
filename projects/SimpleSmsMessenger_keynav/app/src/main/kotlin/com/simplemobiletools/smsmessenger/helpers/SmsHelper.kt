package com.simplemobiletools.smsmessenger.helpers

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.Telephony
import android.telephony.SmsManager

object SmsHelper {

    fun getConversations(context: Context): ArrayList<Conversation> {
        val conversations = ArrayList<Conversation>()
        val uri = Uri.parse("content://mms-sms/conversations?simple=true")
        val projection = arrayOf("thread_id", "snippet", "date", "read", "recipient_ids")

        try {
            val cursor = context.contentResolver.query(uri, null, null, null, "date DESC")
            cursor?.use {
                while (it.moveToNext()) {
                    val threadId = it.getLong(it.getColumnIndexOrThrow("thread_id"))
                    val snippet = it.getString(it.getColumnIndex("snippet") ?: 0) ?: ""
                    val date = it.getInt(it.getColumnIndex("date") ?: 0)
                    val read = (it.getInt(it.getColumnIndex("read") ?: 0)) != 0

                    // Get address from thread
                    val address = getThreadAddress(context, threadId)
                    val title = getContactName(context, address) ?: address

                    conversations.add(
                        Conversation(
                            threadId = threadId,
                            snippet = snippet,
                            date = date,
                            read = read,
                            title = title,
                            photoUri = "",
                            isGroupConversation = false,
                            phoneNumber = address
                        )
                    )
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return conversations
    }

    fun getMessages(context: Context, threadId: Long): ArrayList<Message> {
        val messages = ArrayList<Message>()
        val uri = Telephony.Sms.CONTENT_URI
        val selection = "${Telephony.Sms.THREAD_ID} = ?"
        val selectionArgs = arrayOf(threadId.toString())

        try {
            val cursor = context.contentResolver.query(
                uri, null, selection, selectionArgs, "${Telephony.Sms.DATE} ASC"
            )
            cursor?.use {
                while (it.moveToNext()) {
                    val id = it.getLong(it.getColumnIndexOrThrow(Telephony.Sms._ID))
                    val body = it.getString(it.getColumnIndexOrThrow(Telephony.Sms.BODY)) ?: ""
                    val type = it.getInt(it.getColumnIndexOrThrow(Telephony.Sms.TYPE))
                    val date = it.getInt(it.getColumnIndexOrThrow(Telephony.Sms.DATE))
                    val read = it.getInt(it.getColumnIndexOrThrow(Telephony.Sms.READ)) != 0
                    val address = it.getString(it.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)) ?: ""

                    messages.add(Message(id, body, type, date, read, threadId, address))
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return messages
    }

    fun sendSms(context: Context, address: String, body: String) {
        val smsManager = SmsManager.getDefault()
        val parts = smsManager.divideMessage(body)
        if (parts.size == 1) {
            smsManager.sendTextMessage(address, null, body, null, null)
        } else {
            smsManager.sendMultipartTextMessage(address, null, parts, null, null)
        }

        // Save to sent box
        val values = ContentValues().apply {
            put(Telephony.Sms.ADDRESS, address)
            put(Telephony.Sms.BODY, body)
            put(Telephony.Sms.DATE, System.currentTimeMillis())
            put(Telephony.Sms.READ, 1)
            put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_SENT)
        }
        context.contentResolver.insert(Telephony.Sms.Sent.CONTENT_URI, values)
    }

    fun markThreadAsRead(context: Context, threadId: Long) {
        val values = ContentValues().apply { put(Telephony.Sms.READ, 1) }
        context.contentResolver.update(
            Telephony.Sms.CONTENT_URI,
            values,
            "${Telephony.Sms.THREAD_ID} = ? AND ${Telephony.Sms.READ} = 0",
            arrayOf(threadId.toString())
        )
    }

    private fun getThreadAddress(context: Context, threadId: Long): String {
        return try {
            val uri = Uri.parse("content://mms-sms/canonical-addresses")
            val cursor = context.contentResolver.query(uri, null, null, null, null)
            cursor?.use {
                if (it.moveToFirst()) {
                    it.getString(it.getColumnIndex("address") ?: 1) ?: ""
                } else ""
            } ?: ""
        } catch (e: Exception) {
            ""
        }
    }

    fun getContactName(context: Context, phoneNumber: String): String? {
        if (phoneNumber.isBlank()) return null
        return try {
            val uri = Uri.withAppendedPath(
                android.provider.ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(phoneNumber)
            )
            val cursor = context.contentResolver.query(
                uri,
                arrayOf(android.provider.ContactsContract.PhoneLookup.DISPLAY_NAME),
                null, null, null
            )
            cursor?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        } catch (e: Exception) {
            null
        }
    }
}
