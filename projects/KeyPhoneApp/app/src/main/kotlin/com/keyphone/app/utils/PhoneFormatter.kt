package com.keyphone.app.utils

object PhoneFormatter {
    /** מציג מספר בפורמט 052-1234567 - סעיף 15,16 במפרט */
    fun format(number: String): String {
        val clean = number.filter { it.isDigit() }
        return when {
            clean.length == 10 -> "${clean.substring(0, 3)}-${clean.substring(3)}"
            else -> number
        }
    }
}