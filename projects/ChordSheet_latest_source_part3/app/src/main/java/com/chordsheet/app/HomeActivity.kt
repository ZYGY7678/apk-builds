package com.chordsheet.app

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** First screen: what to do with a song. Keys 1-6 open the options directly on keypad devices. */
class HomeActivity : BaseActivity() {
    private var d = 1f
    private lateinit var libraryBody: TextView

    private fun dp(v: Int) = (v * d).toInt()

    private fun round(color: Int, radius: Int) = GradientDrawable().apply { setColor(color); cornerRadius = radius * d }

    private fun label(value: String, size: Float, color: Int) = TextView(this).apply {
        text = value; textSize = size; setTextColor(color)
    }

    private fun option(number: Int, icon: Int, tint: Int, title: String, body: String, target: Class<*>): Pair<View, TextView> {
        var bodyView: TextView? = null
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(12), dp(14), dp(12))
            val focused = GradientDrawable().apply { setColor(Pal.RAISED); cornerRadius = 20 * d; setStroke(dp(3), Pal.AMBER) }
            background = StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_focused), focused)
                addState(intArrayOf(android.R.attr.state_pressed), round(Pal.RAISED, 20))
                addState(intArrayOf(), round(Pal.SURFACE, 20))
            }
            isFocusable = true
            isClickable = true
            addView(IconView(this@HomeActivity, icon, tint))
            val texts = LinearLayout(this@HomeActivity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), 0, dp(6), 0)
                addView(label(title, 17f, Pal.TEXT).apply { typeface = Typeface.DEFAULT_BOLD })
                val b = label(body, 12.5f, Pal.MUTED).apply { setPadding(0, dp(2), 0, 0) }
                bodyView = b
                addView(b)
            }
            addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
            addView(label("$number", 12f, Pal.MUTED).apply { setPadding(dp(8), 0, dp(4), 0) })
            addView(label("‹", 26f, Pal.MUTED))
            setOnClickListener { go(Intent(this@HomeActivity, target)) }
            pressScale()
            focusScale()
        }
        return Pair(row, bodyView!!)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        d = resources.displayMetrics.density
        if (Build.VERSION.SDK_INT >= 21) {
            window.statusBarColor = Pal.BG
            window.navigationBarColor = Pal.BG
        }
        val violet = Color.rgb(0xA7, 0x8B, 0xFA)
        val pink = Color.rgb(0xF4, 0x72, 0xB6)
        val teal = Color.rgb(0x2D, 0xD4, 0xBF)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(14), dp(20), dp(14), dp(18))
            addView(label("קריוקורד", 28f, Pal.TEXT).apply { typeface = Typeface.create("sans-serif-light", Typeface.NORMAL) })
            addView(label("בחרו מה לעשות עם השיר", 14f, Pal.MUTED).apply { setPadding(0, dp(2), 0, dp(16)) })
        }
        val lib = option(4, 3, Pal.AMBER, "השירים שלי", "", LibraryActivity::class.java)
        libraryBody = lib.second
        val rows = listOf(
            option(1, 0, violet, "דף אקורדים", "מילים עם אקורדים מעל כל מילה", MainActivity::class.java).first,
            option(2, 1, pink, "קריוקי", "המילים מוארות בזמן שהזמר שר, עם בית ופזמון", KaraokeActivity::class.java).first,
            option(3, 2, teal, "אקורדים בלבד", "האקורד הנוכחי בגדול, הקודם והבא", ChordsOnlyActivity::class.java).first,
            lib.first,
            option(5, 5, Color.rgb(0xFB, 0xBF, 0x24), "הגדרות", "טלפון חלש, מצב כהה/בהיר, גודל גופן ועוד", SettingsActivity::class.java).first,
            option(6, 4, Pal.MUTED, "אודות", "", AboutActivity::class.java).first
        )
        for (r in rows) box.addView(r, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
        // title, subtitle and options glide in one after another
        if (Fx.anim) for (i in 0 until box.childCount) {
            val v = box.getChildAt(i)
            v.alpha = 0f
            v.translationY = 24 * d
            v.animate().alpha(1f).translationY(0f).setStartDelay(60L * i).setDuration(380)
                .setInterpolator(android.view.animation.DecelerateInterpolator()).start()
        }
        rows[0].requestFocus()
        setContentView(FrameLayout(this).apply {
            setBackgroundColor(Pal.BG)
            addView(AuroraView(this@HomeActivity), FrameLayout.LayoutParams(-1, -1))
            addView(ScrollView(this@HomeActivity).apply {
                isFillViewport = true
                addView(box)
            }, FrameLayout.LayoutParams(-1, -1))
        })
    }

    override fun onResume() {
        super.onResume()
        val n = Library.list(this).size
        libraryBody.text = if (n == 0) "קריוקי, דפי אקורדים ואקורדים שנשמרו" else "$n שמורים: קריוקי, דפי אקורדים ואקורדים"
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val target = when (keyCode) {
            KeyEvent.KEYCODE_1 -> MainActivity::class.java
            KeyEvent.KEYCODE_2 -> KaraokeActivity::class.java
            KeyEvent.KEYCODE_3 -> ChordsOnlyActivity::class.java
            KeyEvent.KEYCODE_4 -> LibraryActivity::class.java
            KeyEvent.KEYCODE_5 -> SettingsActivity::class.java
            KeyEvent.KEYCODE_6 -> AboutActivity::class.java
            else -> null
        }
        if (target != null) {
            go(Intent(this, target))
            return true
        }
        return super.onKeyDown(keyCode, event)
    }
}
