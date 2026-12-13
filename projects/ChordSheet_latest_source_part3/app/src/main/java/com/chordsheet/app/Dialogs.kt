package com.chordsheet.app

import android.app.Activity
import android.app.Dialog
import android.content.Intent
import android.view.MotionEvent
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.text.TextUtils
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Starts another screen with the app's slide-and-fade transition. */
fun Activity.go(i: Intent) {
    startActivity(i)
    if (Fx.anim) overridePendingTransition(R.anim.slide_in, R.anim.hold)
}

/** Springy press feedback: shrinks while pressed, bounces back on release. */
fun View.pressScale() {
    if (!Fx.anim) return
    setOnTouchListener { v, e ->
        when (e.action) {
            MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.95f).scaleY(0.95f).setDuration(90).start()
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                v.animate().scaleX(1f).scaleY(1f).setDuration(220).setInterpolator(OvershootInterpolator(3f)).start()
        }
        false
    }
}

/** Gentle grow while focused (keypad navigation). */
fun View.focusScale() {
    if (!Fx.anim) return
    setOnFocusChangeListener { v, has ->
        v.animate().scaleX(if (has) 1.03f else 1f).scaleY(if (has) 1.03f else 1f).setDuration(160).start()
    }
}

class Choice(val title: String, val body: String, val enabled: Boolean = true, val primary: Boolean = false, val action: () -> Unit)

/** The app's own choice dialog: big rounded options, focusable for keypad phones. */
fun Activity.showChoice(title: String, sub: String?, choices: List<Choice>) {
    val d = resources.displayMetrics.density
    fun dp(v: Int) = (v * d).toInt()
    fun rounded(color: Int, r: Int) = GradientDrawable().apply { setColor(color); cornerRadius = r * d }

    val dlg = Dialog(this)
    dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
    dlg.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

    val box = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        layoutDirection = View.LAYOUT_DIRECTION_RTL
        background = rounded(Pal.SURFACE, 24)
        setPadding(dp(16), dp(16), dp(16), dp(16))
    }
    if (sub != null) box.addView(TextView(this).apply {
        text = sub; textSize = 13f; setTextColor(Pal.MUTED); setSingleLine(); ellipsize = TextUtils.TruncateAt.END
    })
    box.addView(TextView(this).apply {
        text = title; textSize = 20f; setTextColor(Pal.TEXT); setPadding(0, dp(2), 0, dp(12))
    })
    var first: View? = null
    val itemViews = ArrayList<View>()
    for (c in choices) {
        val hot = c.primary && c.enabled
        val item = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val fill = if (hot) Pal.AMBER else Pal.RAISED
            val focused = GradientDrawable().apply { setColor(fill); cornerRadius = 18 * d; setStroke(dp(3), if (hot) Pal.TEXT else Pal.AMBER) }
            background = StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_focused), focused)
                addState(intArrayOf(), rounded(fill, 18))
            }
            setPadding(dp(14), dp(12), dp(14), dp(12))
            alpha = if (c.enabled) 1f else 0.45f
            isFocusable = c.enabled
            addView(TextView(this@showChoice).apply {
                text = c.title; textSize = 17f; typeface = Typeface.DEFAULT_BOLD; setTextColor(if (hot) Pal.BG else Pal.TEXT)
            })
            if (c.body.isNotEmpty()) addView(TextView(this@showChoice).apply {
                text = c.body; textSize = 13f; setTextColor(if (hot) Pal.BG else Pal.MUTED); setPadding(0, dp(3), 0, 0)
            })
            if (c.enabled) setOnClickListener { dlg.dismiss(); c.action() }
            pressScale()
            focusScale()
        }
        itemViews.add(item)
        if (first == null && c.enabled) first = item
        box.addView(item, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
    }
    dlg.setContentView(ScrollView(this).apply { addView(box) })
    dlg.show()
    dlg.window?.setLayout((resources.displayMetrics.widthPixels * 0.92f).toInt(), WindowManager.LayoutParams.WRAP_CONTENT)
    first?.requestFocus()

    if (!Fx.anim) return
    box.alpha = 0f
    box.scaleX = 0.92f
    box.scaleY = 0.92f
    box.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(260).setInterpolator(OvershootInterpolator(1.2f)).start()
    for ((i, v) in itemViews.withIndex()) {
        val target = if (v.isFocusable) 1f else 0.45f
        v.alpha = 0f
        v.translationY = 14 * d
        v.animate().alpha(target).translationY(0f).setStartDelay(70L + 55L * i).setDuration(260).setInterpolator(DecelerateInterpolator()).start()
    }
}
