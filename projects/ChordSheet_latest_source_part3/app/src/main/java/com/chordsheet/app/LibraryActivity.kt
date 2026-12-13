package com.chordsheet.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Build
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Saved songs, grouped by what was saved (karaoke / chord sheet / chords only), each under its song name. */
class LibraryActivity : BaseActivity() {
    private var d = 1f
    private lateinit var box: LinearLayout

    private fun dp(v: Int) = (v * d).toInt()

    private fun round(color: Int, radius: Int) = GradientDrawable().apply { setColor(color); cornerRadius = radius * d }

    private fun label(value: String, size: Float, color: Int) = TextView(this).apply {
        text = value; textSize = size; setTextColor(color)
    }

    private fun focusable(fill: Int, radius: Int) = StateListDrawable().apply {
        val f = GradientDrawable().apply { setColor(fill); cornerRadius = radius * d; setStroke(dp(3), Pal.AMBER) }
        addState(intArrayOf(android.R.attr.state_focused), f)
        addState(intArrayOf(), round(fill, radius))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        d = resources.displayMetrics.density
        if (Build.VERSION.SDK_INT >= 21) {
            window.statusBarColor = Pal.BG
            window.navigationBarColor = Pal.BG
        }
        box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(14), dp(18), dp(14), dp(18))
        }
        setContentView(ScrollView(this).apply {
            setBackgroundColor(Pal.BG)
            isFillViewport = true
            addView(box)
        })
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun open(e: Library.Entry) {
        val target = when (e.kind) {
            Library.SHEET -> MainActivity::class.java
            Library.KARAOKE -> KaraokeActivity::class.java
            else -> ChordsOnlyActivity::class.java
        }
        go(Intent(this, target).putExtra("open", e.name))
    }

    private fun confirmDelete(e: Library.Entry) {
        AlertDialog.Builder(this)
            .setMessage("למחוק את \"" + e.name + "\" (" + Library.kindTitle(e.kind) + ")?")
            .setPositiveButton("מחק") { _, _ -> Library.delete(this, e.kind, e.name); refresh() }
            .setNegativeButton("ביטול", null)
            .show()
    }

    private fun entryRow(e: Library.Entry): View {
        val date = SimpleDateFormat("d.M.yyyy", Locale.getDefault()).format(Date(e.savedAt))
        val sub = (if (e.engine.isNotEmpty()) e.engine + " · " else "") + date
        val del = label("מחק", 13f, Pal.MUTED).apply {
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = focusable(Pal.RAISED, 14)
            isFocusable = true
            setOnClickListener { confirmDelete(e) }
            pressScale()
        }
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(10), dp(10), dp(10))
            background = focusable(Pal.SURFACE, 18)
            isFocusable = true
            isClickable = true
            setOnClickListener { open(e) }
            pressScale()
            focusScale()
            val texts = LinearLayout(this@LibraryActivity).apply {
                orientation = LinearLayout.VERTICAL
                addView(label(e.name, 16f, Pal.TEXT).apply { typeface = Typeface.DEFAULT_BOLD; setSingleLine(); ellipsize = TextUtils.TruncateAt.END })
                addView(label(sub, 12f, Pal.MUTED))
            }
            addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
            addView(del)
        }
    }

    private fun refresh() {
        box.removeAllViews()
        box.addView(label("השירים שלי", 26f, Pal.TEXT).apply { typeface = Typeface.create("sans-serif-light", Typeface.NORMAL) })
        val entries = Library.list(this)
        if (entries.isEmpty()) {
            box.addView(label("עוד אין שירים שמורים.\nכל שיר שמעבדים נשמר כאן אוטומטית, לפי השם שלו ולפי סוג העיבוד.", 14f, Pal.MUTED)
                .apply { setPadding(0, dp(10), 0, 0) })
            return
        }
        box.addView(label("הקשה פותחת מיד, בלי עיבוד מחדש", 13f, Pal.MUTED).apply { setPadding(0, dp(2), 0, dp(6)) })
        var first: View? = null
        var n = 0
        for (kind in Library.KINDS) {
            val group = entries.filter { it.kind == kind }
            if (group.isEmpty()) continue
            box.addView(label(Library.kindTitle(kind) + " (" + group.size + ")", 14f, Pal.AMBER).apply { setPadding(dp(4), dp(14), 0, dp(6)) })
            for (e in group) {
                val r = entryRow(e)
                if (first == null) first = r
                box.addView(r, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
                r.alpha = 0f
                r.translationY = 18 * d
                r.animate().alpha(1f).translationY(0f).setStartDelay(45L * n++).setDuration(300).start()
            }
        }
        first?.requestFocus()
    }

    override fun finish() {
        super.finish()
        if (Fx.anim) overridePendingTransition(R.anim.hold, R.anim.slide_out)
    }
}
