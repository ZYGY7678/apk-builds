package com.chayasimchi.smsgroups.utils

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color

class AppPreferences(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("sms_groups_prefs", Context.MODE_PRIVATE)

    var myName: String
        get() = prefs.getString("my_name", "") ?: ""
        set(value) = prefs.edit().putString("my_name", value).apply()

    var isDarkMode: Boolean
        get() = prefs.getBoolean("dark_mode", false)
        set(value) = prefs.edit().putBoolean("dark_mode", value).apply()

    var fontFamily: String
        get() = prefs.getString("font_family", "default") ?: "default"
        set(value) = prefs.edit().putString("font_family", value).apply()

    var fontSize: Int
        get() = prefs.getInt("font_size", 16)
        set(value) = prefs.edit().putInt("font_size", value).apply()

    var textColor: Int
        get() = prefs.getInt("text_color", Color.BLACK)
        set(value) = prefs.edit().putInt("text_color", value).apply()

    var backgroundColor: Int
        get() = prefs.getInt("bg_color", Color.WHITE)
        set(value) = prefs.edit().putInt("bg_color", value).apply()

    var sendSoundUri: String
        get() = prefs.getString("send_sound", "default_send") ?: "default_send"
        set(value) = prefs.edit().putString("send_sound", value).apply()

    var receiveSoundUri: String
        get() = prefs.getString("receive_sound", "default_receive") ?: "default_receive"
        set(value) = prefs.edit().putString("receive_sound", value).apply()

    var isSetupDone: Boolean
        get() = prefs.getBoolean("setup_done", false)
        set(value) = prefs.edit().putBoolean("setup_done", value).apply()

    companion object {
        val GROUP_SYMBOLS = listOf("\"", "*", "#", "@")

        @Volatile
        private var instance: AppPreferences? = null

        fun getInstance(context: Context): AppPreferences {
            return instance ?: synchronized(this) {
                instance ?: AppPreferences(context.applicationContext).also { instance = it }
            }
        }
    }
}