package com.simplemobiletools.smsmessenger.helpers

import android.content.Context
import android.content.SharedPreferences

class Config(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_KEY, Context.MODE_PRIVATE)

    companion object {
        fun newInstance(context: Context) = Config(context)
    }

    var showCharacterCounter: Boolean
        get() = prefs.getBoolean(SHOW_CHARACTER_COUNTER, false)
        set(value) = prefs.edit().putBoolean(SHOW_CHARACTER_COUNTER, value).apply()

    var sendOnEnter: Boolean
        get() = prefs.getBoolean(SEND_ON_ENTER, false)
        set(value) = prefs.edit().putBoolean(SEND_ON_ENTER, value).apply()

    var lockScreenVisibility: Int
        get() = prefs.getInt(LOCK_SCREEN_VISIBILITY, LOCK_SCREEN_SENDER_MESSAGE)
        set(value) = prefs.edit().putInt(LOCK_SCREEN_VISIBILITY, value).apply()
}
