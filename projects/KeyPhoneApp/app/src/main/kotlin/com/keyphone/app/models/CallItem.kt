package com.keyphone.app.models

/**
 * מודל פריט שיחה - כפי שמוגדר בסעיף 35 של המפרט
 */
data class CallItem(
    val id: Long,
    val phoneNumber: String,
    var contactName: String?,
    var photoUri: String?,
    val callType: CallType,
    val timestamp: Long,
    val duration: Long,
    var isMissed: Boolean = false,
    var isNew: Boolean = false,
    var count: Int = 1
)

enum class CallType {
    INCOMING, OUTGOING, MISSED
}