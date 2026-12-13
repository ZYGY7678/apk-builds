package com.keyphone.app.activities

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.widget.TextView
import com.keyphone.app.R
import com.keyphone.app.utils.KeyNavigation
import com.keyphone.app.utils.KeyNavigationListener

/**
 * מסך החייגן הראשי - סעיפים 3,4,5,41 במפרט.
 * זהו המסך שנפתח כאשר לוחצים על Green במסך הבית (בהתאם ל-intent-filter ב-Manifest).
 *
 * הערה על הרשאות: ב-API 19 (Android 4.4.4) הרשאות ניתנות בעת ההתקנה בלבד -
 * אין מודל הרשאות בזמן ריצה (זה הגיע רק ב-API 23). לכן אין כאן קוד
 * requestPermissions/ActivityCompat שרלוונטי רק לגרסאות מודרניות יותר.
 */
class MainActivity : Activity(), KeyNavigationListener {

    private lateinit var numberDisplay: TextView
    private val typedNumber = StringBuilder()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_dialer)
        numberDisplay = findViewById(R.id.number_display)

        // אם האפליקציה נפתחה מ-intent של חיוג (ACTION_DIAL/ACTION_VIEW עם tel:)
        intent?.data?.let { uri ->
            if (uri.scheme == "tel") {
                typedNumber.append(uri.schemeSpecificPart)
                updateDisplay()
            }
        }

        findViewById<View>(R.id.btn_recent).setOnClickListener {
            startActivity(Intent(this, RecentCallsActivity::class.java))
        }
        findViewById<View>(R.id.btn_contacts).setOnClickListener {
            startActivity(Intent(this, ContactsActivity::class.java))
        }
        findViewById<View>(R.id.btn_favorites).setOnClickListener {
            startActivity(Intent(this, FavoritesActivity::class.java))
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (KeyNavigation.handle(keyCode, this)) return true
        return super.onKeyDown(keyCode, event)
    }

    private fun updateDisplay() {
        numberDisplay.text = typedNumber.toString()
    }

    // ===== KeyNavigationListener - סעיף 4,5,6,7,8 במפרט =====

    override fun onDigit(digit: Char) {
        typedNumber.append(digit)
        updateDisplay()
    }

    override fun onStar() {
        typedNumber.append('*')
        updateDisplay()
    }

    override fun onHash() {
        typedNumber.append('#')
        updateDisplay()
    }

    override fun onGreenKey() {
        // לחיצה על ירוק מבצעת שיחה למספר שהוקלד - סעיף 5
        if (typedNumber.isNotEmpty()) {
            dialNumber(typedNumber.toString())
        }
    }

    override fun onRedKey() {
        // מקש אדום: מחיקת ספרה אחרונה אם יש מספר, אחרת חזרה/יציאה - סעיף 6
        if (typedNumber.isNotEmpty()) {
            typedNumber.deleteCharAt(typedNumber.length - 1)
            updateDisplay()
        } else {
            moveTaskToBack(true)
        }
    }

    override fun onConfirm() {
        onGreenKey()
    }

    override fun onNavigateUp() { /* אין רשימה במסך החייגן */ }
    override fun onNavigateDown() { /* אין רשימה במסך החייגן */ }

    override fun onNavigateBack() {
        if (typedNumber.isNotEmpty()) {
            typedNumber.deleteCharAt(typedNumber.length - 1)
            updateDisplay()
        }
    }

    override fun onOpenOptions() {
        startActivity(Intent(this, RecentCallsActivity::class.java))
    }

    private fun dialNumber(number: String) {
        // ב-API 19, הרשאת CALL_PHONE שהוגדרה ב-Manifest פעילה החל מההתקנה,
        // כך שניתן לחייג ישירות עם ACTION_CALL.
        val intent = Intent(Intent.ACTION_CALL)
        intent.data = Uri.parse("tel:$number")
        try {
            startActivity(intent)
        } catch (e: SecurityException) {
            // רשת גיבוי: אם החיוג הישיר נחסם, נפתח את מסך החיוג הרגיל
            val fallback = Intent(Intent.ACTION_DIAL)
            fallback.data = Uri.parse("tel:$number")
            startActivity(fallback)
        }
    }
}