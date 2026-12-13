package com.chordsheet.app

import android.app.Activity
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/** About screen: who made the app and for whom. */
class AboutActivity : BaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        if (Build.VERSION.SDK_INT >= 21) {
            window.statusBarColor = Pal.BG
            window.navigationBarColor = Pal.BG
        }
        fun text(value: String, size: Float, color: Int) = TextView(this).apply {
            text = value; textSize = size; setTextColor(color); gravity = Gravity.CENTER
        }
        val back = text("חזרה", 15f, Pal.BG).apply {
            setPadding(dp(28), dp(10), dp(28), dp(10))
            val normal = GradientDrawable().apply { setColor(Pal.AMBER); cornerRadius = 22 * d }
            val focused = GradientDrawable().apply { setColor(Pal.AMBER); cornerRadius = 22 * d; setStroke(dp(3), Pal.TEXT) }
            background = StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_focused), focused)
                addState(intArrayOf(), normal)
            }
            isFocusable = true
            setOnClickListener { finish() }
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setBackgroundColor(Pal.BG)
            setPadding(dp(24), dp(24), dp(24), dp(24))
            addView(text("אודות", 26f, Pal.AMBER).apply { typeface = Typeface.create("sans-serif-light", Typeface.NORMAL) })
            addView(text("פותח על ידי המשתמש @חייא שיאומי ממתמחים טופ", 18f, Pal.TEXT).apply { setPadding(0, dp(24), 0, 0) })
            addView(text("נבנה לבקשת חברי הטוב י' בוסקילה", 18f, Pal.TEXT).apply { setPadding(0, dp(16), 0, dp(28)) })
            addView(back, LinearLayout.LayoutParams(-2, -2))
        }
        setContentView(box)
        back.requestFocus()
    }

    override fun finish() {
        super.finish()
        if (Fx.anim) overridePendingTransition(R.anim.hold, R.anim.slide_out)
    }
}
