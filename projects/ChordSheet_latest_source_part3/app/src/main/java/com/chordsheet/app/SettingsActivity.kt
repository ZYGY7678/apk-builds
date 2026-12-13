package com.chordsheet.app

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/** Settings screen: performance (weak phone), tone, look (theme, font size, effects), models, transcription and saving. */
class SettingsActivity : BaseActivity() {
    private var d = 1f
    private lateinit var list: LinearLayout

    private fun dp(v: Int) = (v * d).toInt()
    private fun round(color: Int, radius: Int) = GradientDrawable().apply { setColor(color); cornerRadius = radius * d }
    private fun label(value: String, size: Float, color: Int) = TextView(this).apply { text = value; textSize = size; setTextColor(color) }

    private fun section(title: String) {
        list.addView(label(title, 13f, Pal.AMBER).apply { typeface = Typeface.DEFAULT_BOLD; setPadding(dp(4), dp(14), dp(4), dp(6)) })
    }

    /** One setting row: title + explanation on the right, current value on the left. [onClick] returns the new value text. */
    private fun row(title: String, body: String, value: String, onClick: (TextView) -> Unit) {
        val valueView = label(value, 14f, Pal.AMBER).apply { typeface = Typeface.DEFAULT_BOLD; setPadding(dp(10), 0, 0, 0) }
        val item = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            val focused = GradientDrawable().apply { setColor(Pal.RAISED); cornerRadius = 18 * d; setStroke(dp(3), Pal.AMBER) }
            background = StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_focused), focused)
                addState(intArrayOf(android.R.attr.state_pressed), round(Pal.RAISED, 18))
                addState(intArrayOf(), round(Pal.SURFACE, 18))
            }
            isFocusable = true
            isClickable = true
            val texts = LinearLayout(this@SettingsActivity).apply {
                orientation = LinearLayout.VERTICAL
                addView(label(title, 16f, Pal.TEXT).apply { typeface = Typeface.DEFAULT_BOLD })
                if (body.isNotEmpty()) addView(label(body, 12.5f, Pal.MUTED).apply { setPadding(0, dp(2), 0, 0) })
            }
            addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
            addView(valueView)
            setOnClickListener { onClick(valueView) }
            pressScale()
            focusScale()
        }
        list.addView(item, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
    }

    private fun onOff(v: Boolean) = if (v) "פעיל" else "כבוי"

    private fun toggle(title: String, body: String, key: String, def: Boolean, current: () -> Boolean, rebuild: Boolean) {
        row(title, body, onOff(current())) { vv ->
            Settings.setBool(this, key, !Settings.bool(this, key, def))
            if (rebuild) recreate() else vv.text = onOff(current())
        }
    }

    private fun choose(title: String, names: List<String>, current: Int, onPick: (Int) -> Unit) {
        showChoice(title, null, names.mapIndexed { i, n -> Choice(n, "", true, i == current) { onPick(i) } })
    }

    // ---------- Model pack import (light build) ----------
    private val reqPack = 3002
    private var packValue: TextView? = null
    private var working = false
    private val stop = AtomicBoolean(false)
    private var progressText = ""

    private fun refreshPackValue() { packValue?.text = if (working) progressText else ModelPack.status(this) }

    private fun setBusy(on: Boolean) {
        working = on
        if (on) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun progressLabel(prefix: String, done: Long, total: Long): String =
        if (total > 0) prefix + " " + (done * 100 / total).coerceIn(0, 100) + "%" else prefix + " " + (done / 1048576L) + "MB"

    /** Runs the import on a worker thread and shows its progress in the model-pack row. */
    private fun runPackJob(job: (cancel: () -> Boolean, stage: (String) -> Unit, progress: (Long, Long) -> Unit) -> Unit) {
        stop.set(false)
        setBusy(true)
        progressText = "מתחיל..."
        refreshPackValue()
        Thread {
            var stage = "מייבא"
            try {
                job(
                    { stop.get() },
                    { st -> stage = st; progressText = st; runOnUiThread { refreshPackValue() } },
                    { done, total ->
                        progressText = progressLabel(stage, done, total)
                        runOnUiThread { refreshPackValue() }
                    }
                )
                runOnUiThread {
                    setBusy(false)
                    refreshPackValue()
                    Toast.makeText(this, "המודלים מוכנים. אפשר לתמלל בלי אינטרנט", Toast.LENGTH_LONG).show()
                }
            } catch (e: DownloadCancelled) {
                runOnUiThread { setBusy(false); refreshPackValue(); Toast.makeText(this, "בוטל", Toast.LENGTH_SHORT).show() }
            } catch (t: Throwable) {
                t.printStackTrace()
                runOnUiThread {
                    setBusy(false)
                    refreshPackValue()
                    Toast.makeText(this, "נכשל: " + (t.message ?: t.javaClass.simpleName), Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }

    private fun packMenu() {
        if (working) {
            showChoice("הייבוא רץ כרגע", progressText, listOf(
                Choice("ביטול", "עוצר את הייבוא", true, true) { stop.set(true) },
                Choice("המשך", "", true, false) {}
            ))
            return
        }
        showChoice("ייבוא חבילת מודלים", "קובץ zip אחד עם המודלים: תמלול והפרדת קול. צריך מקום פנוי בטלפון בגודל הקובץ", listOf(
            Choice("בחירת קובץ ה-zip", "הייבוא חד-פעמי ואחריו הכול עובד בלי אינטרנט", true, true) { pickPack() },
            Choice("ביטול", "", true, false) {}
        ))
    }

    private fun pickPack() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "*/*" }
        try {
            startActivityForResult(i, reqPack)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, "לא נמצאה אפליקציית קבצים", Toast.LENGTH_LONG).show()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != reqPack || resultCode != Activity.RESULT_OK) return
        val uri = data?.data ?: return
        runPackJob { cancel, stage, progress -> stage("מייבא"); ModelPack.importZip(this, uri, cancel, stage, progress) }
    }

    override fun onDestroy() {
        stop.set(true)
        super.onDestroy()
    }

    private fun cacheSize(dir: File): Long {
        var n = 0L
        dir.listFiles()?.forEach { n += if (it.isDirectory) cacheSize(it) else it.length() }
        return n
    }

    private fun wipe(dir: File) {
        dir.listFiles()?.forEach { if (it.isDirectory) { wipe(it); it.delete() } else it.delete() }
    }

    private fun shiftName(v: Double, i: Int): String {
        val base = when {
            v == 0.0 -> "ללא הזזה"
            v < 0 -> "מוקדם ב-" + (-v) + " שנ'"
            else -> "מאוחר ב-" + v + " שנ'"
        }
        return if (i == Settings.DEFAULT_SHIFT_IDX) "$base (ברירת מחדל)" else base
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        d = resources.displayMetrics.density
        if (Build.VERSION.SDK_INT >= 21) {
            window.statusBarColor = Pal.BG
            window.navigationBarColor = Pal.BG
        }
        list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(14), dp(20), dp(14), dp(18))
        }
        list.addView(label("הגדרות", 28f, Pal.TEXT).apply { typeface = Typeface.create("sans-serif-light", Typeface.NORMAL) })

        section("ביצועים")
        toggle("טלפון חלש / אנדרואיד ישן",
            "תמלול חסכוני בזיכרון שמתאים לאנדרואיד 4 ולמכשירים איטיים. מבטל הפרדת קול, אנימציות ורקע זוהר. התמלול יהיה איטי יותר אבל יציב.",
            "weak", false, { Settings.weak(this) }, true)
        row("מצב תמלול ברירת מחדל", "מה לבחור אחרי שבוחרים שיר (במצב טלפון חלש תמיד מהיר)",
            arrayOf("לשאול כל פעם", "מהיר", "מדויק")[Settings.defMode(this)]) { vv ->
            val names = listOf("לשאול כל פעם", "מהיר", "מדויק (הפרדת קול)")
            choose("מצב תמלול ברירת מחדל", names, Settings.defMode(this)) { i ->
                Settings.setInt(this, "defMode", i)
                vv.text = arrayOf("לשאול כל פעם", "מהיר", "מדויק")[i]
            }
        }

        section("טון")
        toggle("כוונון טון משפיע גם על השיר", "הכפתורים − / + בנגן מזיזים גם את השמע ולא רק את האקורדים (אנדרואיד 6 ומעלה)",
            "toneAudio", true, { Settings.toneAudio(this) }, false)

        section("תצוגה")
        row("מצב תצוגה", "כהה או בהיר", if (Settings.light(this)) "בהיר" else "כהה") {
            choose("מצב תצוגה", listOf("כהה", "בהיר"), if (Settings.light(this)) 1 else 0) { i ->
                Settings.setBool(this, "light", i == 1)
                recreate()
            }
        }
        row("גודל גופן", "בכל האפליקציה", Settings.FONT_NAMES[Settings.fontIdx(this)]) {
            choose("גודל גופן", Settings.FONT_NAMES.toList(), Settings.fontIdx(this)) { i ->
                Settings.setInt(this, "fontIdx", i)
                recreate()
            }
        }
        toggle("אנימציות", "מעברים בין מסכים ותנועה בלחיצה", "anim", true, { Settings.anim(this) }, true)
        toggle("רקע זוהר", "צבעים שנעים ברקע. מבטלים כדי לחסוך סוללה", "aurora", true, { Settings.aurora(this) }, true)
        toggle("להשאיר את המסך דלוק", "בזמן שמציגים שיר", "keepOn", true, { Settings.keepOn(this) }, false)

        section("מודלים")
        row("חבילת מודלים (zip)", "לגרסה הקלילה: ייבוא המודלים מקובץ zip אחד שהורדתם. בגרסה המלאה אין צורך", ModelPack.status(this)) { vv ->
            packValue = vv
            packMenu()
        }

        section("תמלול ושמירה")
        row("תזמון המילים", "אם המילים מוארות מוקדם או מאוחר מדי, מזיזים כאן",
            shiftName(Settings.shift(this), Settings.shiftIdx(this))) { vv ->
            val names = Settings.SHIFTS.mapIndexed { i, v -> shiftName(v, i) }
            choose("תזמון המילים", names, Settings.shiftIdx(this)) { i ->
                Settings.setInt(this, "shiftIdx", i)
                vv.text = names[i]
            }
        }
        toggle("שמירה אוטומטית ב\"השירים שלי\"", "כל שיר שעובד נשמר בספרייה", "autoSave", true, { Settings.autoSave(this) }, false)
        row("ניקוי קבצים זמניים", "קבצי עזר של הפרדת קול שתופסים מקום", "") { vv ->
            val bytes = cacheSize(cacheDir)
            wipe(cacheDir)
            Toast.makeText(this, "נמחקו " + String.format("%.1f", bytes / 1048576.0) + " MB", Toast.LENGTH_SHORT).show()
            vv.text = ""
        }
        row("איפוס הגדרות", "מחזיר את כל ההגדרות לברירת המחדל", "") {
            showChoice("לאפס את כל ההגדרות?", null, listOf(
                Choice("איפוס", "השירים השמורים לא נמחקים", true, true) { Settings.reset(this); recreate() },
                Choice("ביטול", "", true, false) {}
            ))
        }

        val back = label("חזרה", 15f, Pal.BG).apply {
            gravity = Gravity.CENTER
            setPadding(dp(28), dp(10), dp(28), dp(10))
            val focused = GradientDrawable().apply { setColor(Pal.AMBER); cornerRadius = 22 * d; setStroke(dp(3), Pal.TEXT) }
            background = StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_focused), focused)
                addState(intArrayOf(), round(Pal.AMBER, 22))
            }
            isFocusable = true
            setOnClickListener { finish() }
        }
        list.addView(back, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(10); gravity = Gravity.CENTER_HORIZONTAL })

        setContentView(FrameLayout(this).apply {
            setBackgroundColor(Pal.BG)
            addView(ScrollView(this@SettingsActivity).apply { addView(list) }, FrameLayout.LayoutParams(-1, -1))
        })
    }

    override fun finish() {
        super.finish()
        if (Fx.anim) overridePendingTransition(R.anim.hold, R.anim.slide_out)
    }
}
