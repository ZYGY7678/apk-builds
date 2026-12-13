package com.keyphone.app.data

import android.content.Context
import android.provider.CallLog
import com.keyphone.app.models.CallItem
import com.keyphone.app.models.CallType

/**
 * שכבת גישה ליומן השיחות של Android (CallLog.Calls) - סעיף 34 במפרט.
 * חשוב: לא מוחקים את יומן השיחות המערכתי - רק קוראים ומציגים אותו בממשק שלנו.
 */
class CallLogRepository(private val context: Context) {

    fun getRecentCalls(limit: Int = 50): List<CallItem> {
        val result = mutableListOf<CallItem>()
        val projection = arrayOf(
            CallLog.Calls._ID,
            CallLog.Calls.NUMBER,
            CallLog.Calls.CACHED_NAME,
            CallLog.Calls.CACHED_PHOTO_URI,
            CallLog.Calls.TYPE,
            CallLog.Calls.DATE,
            CallLog.Calls.DURATION
        )

        val cursor = context.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            projection,
            null,
            null,
            CallLog.Calls.DATE + " DESC"
        )

        cursor?.use {
            var count = 0
            while (it.moveToNext() && count < limit) {
                val type = when (it.getInt(it.getColumnIndexOrThrow(CallLog.Calls.TYPE))) {
                    CallLog.Calls.INCOMING_TYPE -> CallType.INCOMING
                    CallLog.Calls.OUTGOING_TYPE -> CallType.OUTGOING
                    CallLog.Calls.MISSED_TYPE -> CallType.MISSED
                    else -> CallType.INCOMING
                }

                result.add(
                    CallItem(
                        id = it.getLong(it.getColumnIndexOrThrow(CallLog.Calls._ID)),
                        phoneNumber = it.getString(it.getColumnIndexOrThrow(CallLog.Calls.NUMBER)) ?: "",
                        contactName = it.getString(it.getColumnIndexOrThrow(CallLog.Calls.CACHED_NAME)),
                        photoUri = it.getString(it.getColumnIndexOrThrow(CallLog.Calls.CACHED_PHOTO_URI)),
                        callType = type,
                        timestamp = it.getLong(it.getColumnIndexOrThrow(CallLog.Calls.DATE)),
                        duration = it.getLong(it.getColumnIndexOrThrow(CallLog.Calls.DURATION)),
                        isMissed = type == CallType.MISSED
                    )
                )
                count++
            }
        }
        return groupByNumber(result)
    }

    /** קיבוץ שיחות מאותו מספר - סעיף 12 במפרט */
    private fun groupByNumber(calls: List<CallItem>): List<CallItem> {
        val grouped = LinkedHashMap<String, CallItem>()
        for (call in calls) {
            val existing = grouped[call.phoneNumber]
            if (existing != null && existing.callType == call.callType) {
                existing.count += 1
            } else {
                grouped[call.phoneNumber] = call
            }
        }
        return grouped.values.toList()
    }

    fun deleteCall(id: Long): Int {
        return context.contentResolver.delete(
            CallLog.Calls.CONTENT_URI,
            CallLog.Calls._ID + " = ?",
            arrayOf(id.toString())
        )
    }

    fun deleteAllCallsFromNumber(number: String): Int {
        return context.contentResolver.delete(
            CallLog.Calls.CONTENT_URI,
            CallLog.Calls.NUMBER + " = ?",
            arrayOf(number)
        )
    }

    fun markAllAsRead() {
        // עדכון סימון "נקרא" ביומן השיחות המערכתי
        val values = android.content.ContentValues()
        values.put(CallLog.Calls.NEW, 0)
        context.contentResolver.update(CallLog.Calls.CONTENT_URI, values, null, null)
    }
}