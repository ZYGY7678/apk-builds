package com.chayasimchi.smsgroups.utils

import android.content.Context
import android.content.SharedPreferences

object Prefs {
    private const val PREFS_NAME = "smsgroups_prefs"
    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    var myName: String
        get() = prefs.getString("my_name", "חייא") ?: "חייא"
        set(v) = prefs.edit().putString("my_name", v).apply()

    var fontSize: Int
        get() = prefs.getInt("font_size", 16)
        set(v) = prefs.edit().putInt("font_size", v).apply()

    var fontColor: Int
        get() = prefs.getInt("font_color", 0xFF000000.toInt())
        set(v) = prefs.edit().putInt("font_color", v).apply()

    var fontType: String
        get() = prefs.getString("font_type", "DEFAULT") ?: "DEFAULT"
        set(v) = prefs.edit().putString("font_type", v).apply()

    var bgColor: Int
        get() = prefs.getInt("bg_color", 0xFFFFFFFF.toInt())
        set(v) = prefs.edit().putInt("bg_color", v).apply()

    var darkMode: Boolean
        get() = prefs.getBoolean("dark_mode", false)
        set(v) = prefs.edit().putBoolean("dark_mode", v).apply()

    var sendSoundUri: String
        get() = prefs.getString("send_sound", "") ?: ""
        set(v) = prefs.edit().putString("send_sound", v).apply()

    var receiveSoundUri: String
        get() = prefs.getString("receive_sound", "") ?: ""
        set(v) = prefs.edit().putString("receive_sound", v).apply()
}
