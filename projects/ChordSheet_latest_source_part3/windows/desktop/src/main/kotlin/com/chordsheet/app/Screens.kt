package com.chordsheet.app

import java.awt.*
import java.awt.event.KeyEvent
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.swing.*
import kotlin.collections.List

private fun wrap(text: String, fm: FontMetrics, w: Int): List<String> {
    val out = ArrayList<String>()
    for (para in text.split('\n')) {
        var line = ""
        for (word in para.split(' ')) {
            val cand = if (line.isEmpty()) word else "$line $word"
            if (fm.stringWidth(cand) > w && line.isNotEmpty()) { out.add(line); line = word } else line = cand
        }
        out.add(line)
    }
    return out
}

/** Big focusable row: optional icon + number on the right, title and body, a value on the left. */
class ListCard(
    private val title: String, private val body: String = "", private val value: () -> String = { "" },
    private val number: String? = null, private val glyph: String? = null, private val tint: Color? = null,
    action: () -> Unit
) : RoundButton("", false, 18, action) {
    private val textW = 620

    init {
        alignmentX = 1f
        border = BorderFactory.createEmptyBorder(12, 14, 12, 14)
    }

    private fun bodyLines(fm: FontMetrics) = if (body.isEmpty()) emptyList() else wrap(body, fm, textW)

    override fun getPreferredSize(): Dimension {
        val fm = getFontMetrics(Ui.font(12.5f))
        val h = 24 + getFontMetrics(Ui.font(17f, true)).height + bodyLines(fm).size * fm.height + (if (body.isEmpty()) 0 else 4)
        return Dimension(700, maxOf(h, if (glyph != null) 64 else 0))
    }
    override fun getMaximumSize() = Dimension(Int.MAX_VALUE, preferredSize.height)

    override fun paintComponent(g: Graphics) {
        val g2 = Ui.setup(g)
        Ui.fill(g2, 0f, 0f, width.toFloat(), height.toFloat(), 18f, if (hasFocus()) Pal.RAISED else Pal.SURFACE)
        if (hasFocus()) { g2.color = Pal.AMBER; g2.stroke = BasicStroke(3f); g2.drawRoundRect(1, 1, width - 3, height - 3, 36, 36) }
        var right = width - 14
        if (glyph != null) {
            val c = tint ?: Pal.AMBER
            g2.color = alpha(c, 0.18f); g2.fillOval(right - 42, (height - 42) / 2, 42, 42)
            g2.color = c; g2.font = Ui.font(20f, true)
            val gf = g2.fontMetrics
            g2.drawString(glyph, right - 21 - gf.stringWidth(glyph) / 2, (height - gf.height) / 2 + gf.ascent)
            right -= 54
        }
        g2.font = Ui.font(17f, true); g2.color = Pal.TEXT
        val tf = g2.fontMetrics
        val bf = g2.getFontMetrics(Ui.font(12.5f))
        val lines = bodyLines(bf)
        val total = tf.height + lines.size * bf.height + (if (lines.isEmpty()) 0 else 4)
        var y = (height - total) / 2 + tf.ascent
        g2.drawString(title, right - tf.stringWidth(title), y)
        g2.font = Ui.font(12.5f); g2.color = Pal.MUTED
        y += tf.descent + 4
        for (l in lines) { y += bf.ascent; g2.drawString(l, right - bf.stringWidth(l), y); y += bf.descent }
        var left = 14
        val v = value()
        if (v.isNotEmpty()) { g2.font = Ui.font(14f, true); g2.color = Pal.AMBER; g2.drawString(v, left, (height - g2.fontMetrics.height) / 2 + g2.fontMetrics.ascent); }
        if (number != null && v.isEmpty()) { g2.font = Ui.font(12f); g2.color = Pal.MUTED; g2.drawString(number, left, (height - g2.fontMetrics.height) / 2 + g2.fontMetrics.ascent) }
    }
}

private fun page(app: App, titleText: String, extraNorth: Boolean = true): Triple<JPanel, JPanel, JPanel> {
    val root = Bg().apply { layout = BorderLayout(); Ui.rtl(this) }
    val box = JPanel().apply { isOpaque = false; layout = BoxLayout(this, BoxLayout.Y_AXIS); border = BorderFactory.createEmptyBorder(14, 24, 24, 24) }
    val head = JPanel(BorderLayout()).apply {
        isOpaque = false; border = BorderFactory.createEmptyBorder(12, 24, 0, 24)
        add(Ui.label(titleText, 28f, { Pal.TEXT }).apply { horizontalAlignment = SwingConstants.RIGHT }, BorderLayout.CENTER)
        add(chip("חזרה ›") { app.back() }, BorderLayout.EAST)
    }
    if (extraNorth) root.add(head, BorderLayout.NORTH)
    root.add(styledScroll(box.let { b -> JPanel(BorderLayout()).apply { isOpaque = false; add(b, BorderLayout.NORTH) } }), BorderLayout.CENTER)
    root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "back")
    root.actionMap.put("back", object : AbstractAction() { override fun actionPerformed(e: java.awt.event.ActionEvent) { app.back() } })
    return Triple(root, box, head)
}

// ---------------------------------------------------------------- home

class HomeScreen(private val app: App) : JPanel(BorderLayout()) {
    init {
        val bg = AuroraPanel()
        add(bg)
        Ui.rtl(this)
        val n = Library.list(app.ctx).size
        val violet = Color(0xA7, 0x8B, 0xFA); val pink = Color(0xF4, 0x72, 0xB6); val teal = Color(0x2D, 0xD4, 0xBF)
        val items = listOf(
            Triple("1", "דף אקורדים", "מילים עם אקורדים מעל כל מילה") to Pair("♯", violet),
            Triple("2", "קריוקי", "המילים מוארות בזמן שהזמר שר, עם בית ופזמון") to Pair("♪", pink),
            Triple("3", "אקורדים בלבד", "האקורד הנוכחי בגדול, הקודם והבא") to Pair("♩", teal),
            Triple("4", "השירים שלי", if (n == 0) "קריוקי, דפי אקורדים ואקורדים שנשמרו" else "$n שמורים: קריוקי, דפי אקורדים ואקורדים") to Pair("☰", Pal.AMBER),
            Triple("5", "הגדרות", "מצב כהה/בהיר, גודל גופן, מודלים ועוד") to Pair("⚙", Color(0xFB, 0xBF, 0x24)),
            Triple("6", "אודות", "") to Pair("i", Pal.MUTED)
        )
        val targets: List<() -> JComponent> = listOf({ SheetScreen(app, null) }, { KaraokeScreen(app, null) }, { ChordsOnlyScreen(app, null) }, { LibraryScreen(app) }, { SettingsScreen(app) }, { AboutScreen(app) })
        val box = JPanel().apply {
            isOpaque = false; layout = BoxLayout(this, BoxLayout.Y_AXIS)
            border = BorderFactory.createEmptyBorder(26, 40, 20, 40)
        }
        box.add(Ui.label("קריוקורד", 34f, { Pal.TEXT }).apply { alignmentX = 1f; horizontalAlignment = SwingConstants.RIGHT })
        box.add(Ui.label("בחרו מה לעשות עם השיר", 15f, { Pal.MUTED }).apply { alignmentX = 1f; border = BorderFactory.createEmptyBorder(2, 0, 16, 0) })
        val cards = ArrayList<ListCard>()
        for ((i, it) in items.withIndex()) {
            val (t, g) = it
            val c = ListCard(t.second, t.third, { "" }, t.first, g.first, g.second) { app.push(targets[i]) }
            cards.add(c); box.add(c); box.add(Box.createVerticalStrut(10))
        }
        bg.add(styledScroll(JPanel(BorderLayout()).apply { isOpaque = false; add(box, BorderLayout.NORTH) }))
        for (i in items.indices) {
            val key = KeyStroke.getKeyStroke(KeyEvent.VK_1 + i, 0)
            getInputMap(WHEN_IN_FOCUSED_WINDOW).put(key, "go$i")
            actionMap.put("go$i", object : AbstractAction() { override fun actionPerformed(e: java.awt.event.ActionEvent) { app.push(targets[i]) } })
        }
        fun move(d: Int) {
            val cur = cards.indexOfFirst { it.hasFocus() }
            cards[(if (cur < 0) 0 else (cur + d + cards.size) % cards.size)].requestFocusInWindow()
        }
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0), "down")
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0), "up")
        actionMap.put("down", object : AbstractAction() { override fun actionPerformed(e: java.awt.event.ActionEvent) { move(1) } })
        actionMap.put("up", object : AbstractAction() { override fun actionPerformed(e: java.awt.event.ActionEvent) { move(-1) } })
        SwingUtilities.invokeLater { cards[0].requestFocusInWindow() }
    }
}

// ---------------------------------------------------------------- library

class LibraryScreen(private val app: App) : JPanel(BorderLayout()) {
    init {
        val (root, box, _) = page(app, "השירים שלי")
        add(root)
        fill(box)
    }

    private fun open(e: Library.Entry) {
        app.push { when (e.kind) { Library.SHEET -> SheetScreen(app, e.name); Library.KARAOKE -> KaraokeScreen(app, e.name); else -> ChordsOnlyScreen(app, e.name) } }
    }

    private fun fill(box: JPanel) {
        box.removeAll()
        val entries = Library.list(app.ctx)
        if (entries.isEmpty()) {
            box.add(Ui.label("<html><div style='text-align:right'>עוד אין שירים שמורים.<br>כל שיר שמעבדים נשמר כאן אוטומטית, לפי השם שלו ולפי סוג העיבוד.</div></html>", 14f, { Pal.MUTED }).apply { alignmentX = 1f; horizontalAlignment = SwingConstants.RIGHT })
        } else {
            box.add(Ui.label("הקשה פותחת מיד, בלי עיבוד מחדש", 13f, { Pal.MUTED }).apply { alignmentX = 1f; border = BorderFactory.createEmptyBorder(0, 0, 8, 0) })
            for (kind in Library.KINDS) {
                val list = entries.filter { it.kind == kind }.sortedByDescending { it.savedAt }
                if (list.isEmpty()) continue
                box.add(Ui.label(Library.kindTitle(kind), 16f, { Pal.AMBER }, true).apply { alignmentX = 1f; border = BorderFactory.createEmptyBorder(10, 0, 6, 0) })
                for (e in list) {
                    val date = SimpleDateFormat("d.M.yyyy", Locale.getDefault()).format(Date(e.savedAt))
                    val sub = (if (e.engine.isNotEmpty()) e.engine + " · " else "") + date
                    val row = JPanel(BorderLayout(8, 0)).apply { isOpaque = false; alignmentX = 1f; maximumSize = Dimension(Int.MAX_VALUE, 80) }
                    row.add(ListCard(e.name, sub, { "" }) { open(e) }, BorderLayout.CENTER)
                    row.add(chip("מחק") { Dialogs.confirm(app.frame, "למחוק את \"${e.name}\" (${Library.kindTitle(e.kind)})?", "מחק") { Library.delete(app.ctx, e.kind, e.name); fill(box) } }, BorderLayout.WEST)
                    box.add(row); box.add(Box.createVerticalStrut(8))
                }
            }
        }
        Ui.rtl(box); box.revalidate(); box.repaint()
    }
}

// ---------------------------------------------------------------- settings

/** Runs [job] on a worker thread behind a small progress window with a cancel button. */
fun runJob(app: App, title: String, job: (cancel: () -> Boolean, stage: (String) -> Unit, progress: (Long, Long) -> Unit) -> Unit, done: (Throwable?) -> Unit) {
    val dlg = JDialog(app.frame, title, Dialog.ModalityType.MODELESS)
    dlg.defaultCloseOperation = WindowConstants.DO_NOTHING_ON_CLOSE
    val stageL = Ui.label("מתחיל...", 15f, { Pal.TEXT })
    val bar = JProgressBar(0, 1000).apply { isStringPainted = true }
    val cancelled = java.util.concurrent.atomic.AtomicBoolean(false)
    val cancel = chip("ביטול") { cancelled.set(true) }
    dlg.contentPane = JPanel(BorderLayout(0, 10)).apply {
        background = Pal.SURFACE; border = BorderFactory.createEmptyBorder(16, 20, 16, 20)
        add(stageL, BorderLayout.NORTH); add(bar, BorderLayout.CENTER); add(cancel, BorderLayout.SOUTH)
        Ui.rtl(this)
    }
    dlg.setSize(460, 180); dlg.setLocationRelativeTo(app.frame); dlg.isVisible = true
    Thread {
        var err: Throwable? = null
        try {
            job({ cancelled.get() }, { s -> SwingUtilities.invokeLater { stageL.text = s } }) { got, total ->
                SwingUtilities.invokeLater {
                    if (total > 0) { bar.isIndeterminate = false; bar.value = (got * 1000 / total).toInt(); bar.string = "%d / %d MB".format(got shr 20, total shr 20) }
                    else { bar.isIndeterminate = true }
                }
            }
        } catch (t: Throwable) { err = t }
        SwingUtilities.invokeLater { dlg.dispose(); done(err) }
    }.start()
}

class SettingsScreen(private val app: App) : JPanel(BorderLayout()) {
    private val ctx = app.ctx
    private lateinit var box: JPanel

    init {
        val (root, b, _) = page(app, "הגדרות")
        box = b; add(root)
        build()
    }

    private fun refresh(rebuild: Boolean) { if (rebuild) app.rebuild() else build() }

    private fun section(t: String) = box.add(Ui.label(t, 15f, { Pal.AMBER }, true).apply { alignmentX = 1f; border = BorderFactory.createEmptyBorder(14, 0, 6, 0) })

    private fun put(c: JComponent) { box.add(c); box.add(Box.createVerticalStrut(8)) }

    private fun row(title: String, body: String, value: () -> String, onClick: () -> Unit) = put(ListCard(title, body, value) { onClick() })

    private fun toggle(title: String, body: String, key: String, def: Boolean, get: () -> Boolean, rebuild: Boolean) =
        row(title, body, { if (get()) "פעיל" else "כבוי" }) { Settings.setBool(ctx, key, !get()); refresh(rebuild) }

    private fun choose(title: String, names: List<String>, cur: Int, pick: (Int) -> Unit) =
        Dialogs.choice(app.frame, title, null, names.mapIndexed { i, n -> Choice(n, "", true, i == cur) { pick(i); refresh(false) } })

    private fun shiftName(i: Int): String {
        val v = Settings.SHIFTS[i]
        val base = when { v == 0.0 -> "ללא הזזה"; v < 0 -> "מוקדם ב-" + (-v) + " שנ'"; else -> "מאוחר ב-" + v + " שנ'" }
        return if (i == Settings.DEFAULT_SHIFT_IDX) "$base (ברירת מחדל)" else base
    }

    private fun size(f: File): Long = if (f.isFile) f.length() else (f.listFiles()?.sumOf { size(it) } ?: 0L)

    private fun build() {
        box.removeAll()
        val modes = listOf("לשאול כל פעם", "מהיר", "מדויק (הפרדת קול)")
        section("ביצועים")
        toggle("מחשב חלש", "תמלול חסכוני בזיכרון. מבטל הפרדת קול, אנימציות ורקע זוהר. התמלול יהיה איטי יותר אבל יציב.", "weak", false, { Settings.weak(ctx) }, true)
        row("מצב תמלול ברירת מחדל", "מה לבחור אחרי שבוחרים שיר (במצב מחשב חלש תמיד מהיר)", { listOf("לשאול כל פעם", "מהיר", "מדויק")[Settings.defMode(ctx)] }) {
            choose("מצב תמלול ברירת מחדל", modes, Settings.defMode(ctx)) { Settings.setInt(ctx, "defMode", it) }
        }
        section("טון")
        toggle("כוונון טון משפיע גם על השיר", "הכפתורים − / + מזיזים גם את השמע ולא רק את האקורדים", "toneAudio", true, { Settings.toneAudio(ctx) }, false)
        section("תצוגה")
        row("מצב תצוגה", "כהה או בהיר", { if (Settings.light(ctx)) "בהיר" else "כהה" }) {
            choose("מצב תצוגה", listOf("כהה", "בהיר"), if (Settings.light(ctx)) 1 else 0) { Settings.setBool(ctx, "light", it == 1); app.rebuild() }
        }
        row("גודל גופן", "בכל התוכנה", { Settings.FONT_NAMES[Settings.fontIdx(ctx)] }) {
            choose("גודל גופן", Settings.FONT_NAMES.toList(), Settings.fontIdx(ctx)) { Settings.setInt(ctx, "fontIdx", it); app.rebuild() }
        }
        toggle("אנימציות", "תנועה ומעברים", "anim", true, { Settings.anim(ctx) }, true)
        toggle("רקע זוהר", "צבעים שנעים ברקע. מבטלים כדי לחסוך מעבד", "aurora", true, { Settings.aurora(ctx) }, true)
        section("מודלים")
        row("מודלי תמלול והפרדת קול", "הורדה אוטומטית (חד-פעמית), או ייבוא מקובץ zip שהורדתם", { ModelPack.status(ctx) }) { modelsDialog() }
        section("תמלול ושמירה")
        row("תזמון המילים", "אם המילים מוארות מוקדם או מאוחר מדי, מזיזים כאן", { shiftName(Settings.shiftIdx(ctx)) }) {
            choose("תזמון המילים", Settings.SHIFTS.indices.map { shiftName(it) }, Settings.shiftIdx(ctx)) { Settings.setInt(ctx, "shiftIdx", it) }
        }
        toggle("שמירה אוטומטית ב\"השירים שלי\"", "כל שיר שעובד נשמר בספרייה", "autoSave", true, { Settings.autoSave(ctx) }, false)
        row("ניקוי קבצים זמניים", "קבצי עזר של השמעה והפרדת קול שתופסים מקום", { "%.1f MB".format(size(ctx.cacheDir) / 1048576.0) }) {
            val bytes = size(ctx.cacheDir)
            ctx.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
            app.toast("נמחקו " + "%.1f".format(bytes / 1048576.0) + " MB")
            build()
        }
        row("איפוס הגדרות", "מחזיר את כל ההגדרות לברירת המחדל", { "" }) {
            Dialogs.choice(app.frame, "לאפס את כל ההגדרות?", null, listOf(
                Choice("איפוס", "השירים השמורים לא נמחקים", true, true) { Settings.reset(ctx); app.rebuild() },
                Choice("ביטול", "", true, false)
            ))
        }
        Ui.rtl(box); box.revalidate(); box.repaint()
    }

    private fun modelsDialog() {
        val missing = ModelDownloader.missing(ctx)
        Dialogs.choice(app.frame, "מודלים", ModelPack.status(ctx), listOf(
            Choice("הורדה אוטומטית", if (missing.isEmpty()) "כל המודלים כבר מותקנים" else "מוריד מהאינטרנט את מה שחסר (כמה מאות MB)", missing.isNotEmpty(), missing.isNotEmpty()) {
                runJob(app, "מוריד מודלים", { cancel, stage, progress -> ModelDownloader.download(ctx, missing, cancel, stage, progress) }) { err ->
                    if (err == null) app.toast("המודלים מוכנים") else app.toast(if (err is DownloadCancelled) "בוטל" else "נכשל: " + (err.message ?: err.javaClass.simpleName))
                    build()
                }
            },
            Choice("ייבוא מקובץ zip", "חבילת ChordSheet-Models.zip שהורדתם מראש", true, false) {
                val f = app.pickFile("בחירת חבילת המודלים", "*.zip") ?: return@Choice
                runJob(app, "מייבא מודלים", { cancel, stage, progress -> stage("מייבא"); ModelPack.importZip(ctx, android.net.Uri.fromFile(f), cancel, stage, progress) }) { err ->
                    if (err == null) app.toast("המודלים מוכנים. אפשר לתמלל בלי אינטרנט") else app.toast(if (err is DownloadCancelled) "בוטל" else "נכשל: " + (err.message ?: err.javaClass.simpleName))
                    build()
                }
            },
            Choice("סגירה", "", true, false)
        ))
    }
}

// ---------------------------------------------------------------- about

class AboutScreen(private val app: App) : JPanel(BorderLayout()) {
    init {
        val (root, box, _) = page(app, "אודות")
        add(root)
        box.add(Ui.label("פותח על ידי המשתמש @חייא שיאומי ממתמחים טופ", 18f, { Pal.TEXT }).apply { alignmentX = 1f; border = BorderFactory.createEmptyBorder(24, 0, 0, 0) })
        box.add(Ui.label("נבנה לבקשת חברי הטוב י' בוסקילה", 18f, { Pal.TEXT }).apply { alignmentX = 1f; border = BorderFactory.createEmptyBorder(16, 0, 0, 0) })
    }
}
