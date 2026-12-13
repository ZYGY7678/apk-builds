package com.keyphone.app.utils

import android.view.KeyEvent

/**
 * מרכז את כל לוגיקת הניווט הפיזי - סעיפים 5,6,7,8,31 במפרט.
 * כל Activity שמטפלת בניווט מקשים אמורה להאציל אליה מ-onKeyDown.
 *
 * הערה: DPAD_UP/DOWN אינם מטופלים כאן במכוון. בכל מסך עם רשימה, ה-ListView
 * מקבל focus (listView.requestFocus()) ומטפל בגלילה/סימון עצמאית - זו
 * ההתנהגות הסטנדרטית של אנדרואיד לניווט ברשימות עם מקשים פיזיים (D-pad),
 * במקום מנגנון מותאם-אישית.
 */
interface KeyNavigationListener {
    fun onNavigateBack()      // חץ שמאלה / Back
    fun onOpenOptions()       // חץ ימינה / תפריט אפשרויות
    fun onConfirm()           // OK
    fun onGreenKey()          // מקש ירוק / CALL
    fun onRedKey()             // מקש אדום / END
    fun onDigit(digit: Char)  // 0-9
    fun onStar()
    fun onHash()
}

object KeyNavigation {

    /**
     * מתרגם KeyEvent גולמי לפעולה לוגית. מחזיר true אם הטיפול הצליח (consumed).
     * DPAD_UP/DOWN לא מטופלים - מוחזר false כדי שה-View הממוקד (בד"כ ListView)
     * יטפל בהם באופן טבעי.
     */
    fun handle(keyCode: Int, listener: KeyNavigationListener): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_BACK -> { listener.onNavigateBack(); return true }
            KeyEvent.KEYCODE_DPAD_LEFT -> { listener.onNavigateBack(); return true }
            KeyEvent.KEYCODE_DPAD_RIGHT -> { listener.onOpenOptions(); return true }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> { listener.onConfirm(); return true }
            KeyEvent.KEYCODE_CALL -> { listener.onGreenKey(); return true }
            KeyEvent.KEYCODE_ENDCALL -> { listener.onRedKey(); return true }
            KeyEvent.KEYCODE_STAR -> { listener.onStar(); return true }
            KeyEvent.KEYCODE_POUND -> { listener.onHash(); return true }
            in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> {
                val digit = '0' + (keyCode - KeyEvent.KEYCODE_0)
                listener.onDigit(digit)
                return true
            }
        }
        return false
    }
}