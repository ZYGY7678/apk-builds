package com.keyphone.app.activities

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.telephony.PhoneStateListener
import android.telephony.TelephonyManager
import android.view.KeyEvent
import android.widget.TextView
import com.keyphone.app.R
import com.keyphone.app.utils.DateFormatter
import com.keyphone.app.utils.KeyNavigation
import com.keyphone.app.utils.KeyNavigationListener
import com.keyphone.app.utils.PhoneFormatter

/**
 * מסך שיחה פעילה - סעיפים 42,43 במפרט (מתקשר / בשיחה / השיחה הסתיימה).
 * הערה: שליטה מלאה בשיחה (ניתוק אקטיבי) ב-API 19 תלויה גם ב-ROM של היצרן;
 * המסך הזה מציג את מצב השיחה ומטפל בכפתור Red לחזרה/ניסיון ניתוק.
 */
class InCallActivity : Activity(), KeyNavigationListener {

    private lateinit var statusView: TextView
    private lateinit var nameView: TextView
    private lateinit var numberView: TextView
    private lateinit var durationView: TextView

    private val handler = Handler()
    private var seconds = 0
    private var isConnected = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_in_call)

        statusView = findViewById(R.id.call_status)
        nameView = findViewById(R.id.call_contact_name)
        numberView = findViewById(R.id.call_contact_number)
        durationView = findViewById(R.id.call_duration)

        val name = intent.getStringExtra("contact_name")
        val number = intent.getStringExtra("phone_number") ?: ""

        nameView.text = name ?: getString(R.string.unsaved_number)
        numberView.text = PhoneFormatter.format(number)
        statusView.text = "מתקשר..."
    }

    private val tickRunnable = object : Runnable {
        override fun run() {
            if (isConnected) {
                seconds++
                durationView.text = DateFormatter.formatDuration(seconds.toLong())
            }
            handler.postDelayed(this, 1000)
        }
    }

    override fun onResume() {
        super.onResume()
        handler.post(tickRunnable)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(tickRunnable)
    }

    fun onCallConnected() {
        isConnected = true
        statusView.text = "בשיחה"
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (KeyNavigation.handle(keyCode, this)) return true
        return super.onKeyDown(keyCode, event)
    }

    override fun onRedKey() {
        // ניתוק שיחה מותנה ב-API/הרשאות המערכת של ROM היצרן (הערה במפרט, סעיף 6 והערת סיום)
        finish()
    }

    override fun onNavigateUp() {}
    override fun onNavigateDown() {}
    override fun onConfirm() {}
    override fun onGreenKey() {}
    override fun onNavigateBack() {}
    override fun onOpenOptions() {}
    override fun onDigit(digit: Char) {}
    override fun onStar() {}
    override fun onHash() {}
}