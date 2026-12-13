package com.keyphone.app.utils

/**
 * מנוע T9 בסיסי - סעיף 18 במפרט.
 * ממיר רצף ספרות (2-9) לאותיות אפשריות, ומסנן אנשי קשר לפי שם תואם.
 */
object T9Engine {

    private val keyMap = mapOf(
        '2' to "abcאבג",
        '3' to "defדהו",
        '4' to "ghiזחט",
        '5' to "jklיכל",
        '6' to "mnoמנס",
        '7' to "pqrsעפצ",
        '8' to "tuvקרש",
        '9' to "wxyzתץ"
    )

    /**
     * בודק אם השם name יכול להתאים לרצף הספרות digits לפי T9
     */
    fun matches(name: String, digits: String): Boolean {
        if (digits.isEmpty()) return true
        val lowerName = name.lowercase()
        for (word in lowerName.split(" ")) {
            if (wordMatches(word, digits)) return true
        }
        return false
    }

    private fun wordMatches(word: String, digits: String): Boolean {
        if (digits.length > word.length) return false
        for (i in digits.indices) {
            val letters = keyMap[digits[i]] ?: return false
            if (!letters.contains(word[i])) return false
        }
        return true
    }

    fun filterContacts(names: List<String>, digits: String): List<String> {
        return names.filter { matches(it, digits) }
    }
}