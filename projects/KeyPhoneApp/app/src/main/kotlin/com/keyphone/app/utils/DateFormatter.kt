package com.keyphone.app.utils

import android.text.format.DateUtils
import java.text.SimpleDateFormat
import java.util.Locale

object DateFormatter {

    /** מציג "היום 20:45" / "אתמול 22:03" / תאריך מלא - סעיף 9,11 במפרט */
    fun formatCallTime(timestampMillis: Long): String {
        val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(timestampMillis)
        return when {
            DateUtils.isToday(timestampMillis) -> "היום $time"
            DateUtils.isToday(timestampMillis + DateUtils.DAY_IN_MILLIS) -> "אתמול $time"
            else -> SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(timestampMillis)
        }
    }

    /** מציג משך שיחה כ-mm:ss - סעיף 9,42,43 במפרט */
    fun formatDuration(seconds: Long): String {
        val m = seconds / 60
        val s = seconds % 60
        return String.format(Locale.getDefault(), "%02d:%02d", m, s)
    }
}