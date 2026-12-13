package com.keyphone.app.views

import android.content.Context
import android.graphics.Color
import android.widget.LinearLayout

/**
 * שורה עם תמיכה ב-Focus ברור - סעיף 30 במפרט.
 * משמשת כבסיס לשורות ברשימות (שיחות אחרונות, אנשי קשר, מועדפים).
 */
class FocusableRow(context: Context) : LinearLayout(context) {

    var isRowSelected: Boolean = false
        set(value) {
            field = value
            setBackgroundColor(if (value) SELECTED_COLOR else Color.TRANSPARENT)
        }

    companion object {
        private const val SELECTED_COLOR = 0xFF3A7BD5.toInt()
    }
}