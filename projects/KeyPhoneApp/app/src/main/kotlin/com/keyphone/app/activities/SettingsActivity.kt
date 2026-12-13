package com.keyphone.app.activities

import android.app.Activity
import android.content.SharedPreferences
import android.os.Bundle
import android.view.KeyEvent
import com.keyphone.app.R
import com.keyphone.app.utils.KeyNavigation
import com.keyphone.app.utils.KeyNavigationListener

/**
 * מסך הגדרות - סעיף 28,29 במפרט.
 * הפריטים כרגע תצוגתיים; לחיבור מלא יש לקשר כל שורה ל-SharedPreferences.
 */
class SettingsActivity : Activity(), KeyNavigationListener {

    private lateinit var prefs: SharedPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        prefs = getSharedPreferences("keyphone_settings", MODE_PRIVATE)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (KeyNavigation.handle(keyCode, this)) return true
        return super.onKeyDown(keyCode, event)
    }

    override fun onNavigateUp() {}
    override fun onNavigateDown() {}
    override fun onConfirm() {}
    override fun onGreenKey() {}
    override fun onRedKey() { finish() }
    override fun onNavigateBack() { finish() }
    override fun onOpenOptions() {}
    override fun onDigit(digit: Char) {}
    override fun onStar() {}
    override fun onHash() {}
}