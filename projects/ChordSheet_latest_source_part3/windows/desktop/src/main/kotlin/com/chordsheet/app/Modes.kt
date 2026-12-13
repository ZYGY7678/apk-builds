package com.chordsheet.app

import android.net.Uri
import org.json.JSONObject
import java.awt.*
import java.io.File
import javax.swing.*
import kotlin.collections.List
import kotlin.math.max
import kotlin.math.min

// ---------------------------------------------------------------- karaoke

class KaraokeResult(val lines: List<SheetLine>, val note: String?, val backing: File?)

class KaraokeScreen(app: App, open: String?) : SongScreen<KaraokeResult>(app, open) {
    override val screenTitle = "קריוקי"
    override val subtitle = "מילים שמוארות לפי השיר"
    override val hint = "בחר שיר ותראה את המילים מוארות בזמן שהזמר שר"
    override val kind = Library.KARAOKE
    override val engines = listOf(
        Engine("בלי הפרדה", "מתמלל ישירות מהשיר המלא ומשמיע אותו כמו שהוא. מהיר.", false),
        Engine("הפרדת קול (Spleeter)", "מפריד את הקול מהנגינה: מתמלל רק את הקול ומשמיע רק את המנגינה. איטי יותר, מילים מדויקות יותר.", true)
    )
    private val view = KaraokeView()

    init { build() }

    override fun createContent(): JComponent = view

    override fun process(file: File, engine: Int, report: (String, Float) -> Unit): KaraokeResult {
        val uri = Uri.fromFile(file)
        var note: String? = null
        var voice: FloatArray? = null
        var backing: File? = null
        if (engine == 1 && VocalSeparation.available(ctx)) {
            val stage = "מפריד את הקול מהנגינה..."
            try {
                report(stage, 0f)
                val vocals = VocalSeparation.separate(ctx, uri, uri.toString()) { report(stage, it * 0.5f) }
                try {
                    val accStage = "מכין את המנגינה בלי קול..."
                    report(accStage, 0.5f)
                    backing = VocalSeparation.accompaniment(ctx, uri, uri.toString(), vocals) { report(accStage, 0.5f + it * 0.1f) }
                } catch (t: Throwable) {
                    t.printStackTrace()
                    note = "הכנת המנגינה בלי קול נכשלה (" + (t.message ?: t.javaClass.simpleName) + "). מושמע השיר המלא"
                }
                report("מכין את הקול לתמלול...", 0.6f)
                voice = VocalSeparation.toMono16k(vocals) { }
            } catch (t: Throwable) {
                t.printStackTrace()
                note = "הפרדת הקול נכשלה (" + (t.message ?: t.javaClass.simpleName) + "). התמלול נעשה מהשיר המלא"
            }
        } else if (engine == 1) {
            note = "מודל הפרדת הקול לא נמצא. התמלול נעשה מהשיר המלא"
        }
        val lyricsStart = if (voice != null) 0.6f else 0.1f
        val samples: FloatArray = voice ?: run {
            val stage = "מפענח את קובץ האודיו..."
            report(stage, 0f)
            AudioDecoder.decode(ctx, uri) { report(stage, it * 0.1f) }
        }
        val duration = samples.size / 16000.0
        report("מתמלל מילים...", lyricsStart)
        val tr = LyricsTranscriber(ctx)
        val words = try {
            tr.transcribe(samples) { report("מתמלל מילים...", lyricsStart + it * (1f - lyricsStart)) }
        } finally { tr.release() }
        tr.warning?.let { w -> note = if (note == null) w else note + ". " + w }
        if (words.isEmpty()) throw IllegalStateException("לא זוהו מילים בשיר")
        return KaraokeResult(SheetBuilder.build(words, emptyList(), duration), note, backing)
    }

    override fun toJson(result: KaraokeResult): JSONObject =
        JSONObject().put("lines", Library.linesToJson(result.lines)).put("note", result.note ?: "")

    override fun fromJson(json: JSONObject, backing: File?): KaraokeResult =
        KaraokeResult(Library.linesFromJson(json.getJSONArray("lines")), json.optString("note", "").takeIf { it.isNotEmpty() }, backing)

    override fun backingOf(result: KaraokeResult): File? = result.backing
    override fun showResult(result: KaraokeResult) = view.setLines(result.lines)
    override fun noteFor(result: KaraokeResult) = result.note ?: (if (result.backing != null) "מוכן ✓ (מושמעת המנגינה בלבד)" else null)
    override fun playbackFile(file: File, result: KaraokeResult): File = result.backing ?: file
    override fun onTime(seconds: Double) = view.setTime(seconds)
    override fun onClear() = view.setLines(emptyList())
}

// ---------------------------------------------------------------- chords only

class ChordsResult(val segs: List<ChordSeg>, val note: String? = null)

class ChordsOnlyScreen(app: App, open: String?) : SongScreen<ChordsResult>(app, open) {
    override val screenTitle = "אקורדים בלבד"
    override val subtitle = "האקורד שמתנגן עכשיו, הקודם והבא"
    override val hint = "בחר שיר ותראה את האקורד שמתנגן כרגע בגדול"
    override val kind = Library.CHORDS
    override val engines = listOf(
        Engine("מהשיר המלא", "מזהה אקורדים ישירות מהשיר כמו שהוא. מהיר.", false),
        Engine("הפרדת קול (Spleeter)", "מסיר את הקול ומזהה אקורדים רק מהנגינה. איטי יותר, לרוב מדויק יותר בשירים עם שירה חזקה.", true)
    )
    private val view = ChordsLiveView()

    init { build() }

    override fun createContent(): JComponent = view

    override fun process(file: File, engine: Int, report: (String, Float) -> Unit): ChordsResult {
        val uri = Uri.fromFile(file)
        var audio: FloatArray? = null
        var note: String? = null
        if (engine == 1 && VocalSeparation.available(ctx)) {
            try {
                val sep = "מפריד את הקול מהנגינה..."
                report(sep, 0f)
                val vocals = VocalSeparation.separate(ctx, uri, uri.toString()) { report(sep, it * 0.6f) }
                val acc = "מכין את המנגינה בלי קול..."
                report(acc, 0.6f)
                val backing = VocalSeparation.accompaniment(ctx, uri, uri.toString(), vocals) { report(acc, 0.6f + it * 0.1f) }
                audio = VocalSeparation.toMono16k(backing) { }
            } catch (t: Throwable) {
                t.printStackTrace()
                note = "הפרדת הקול נכשלה (" + (t.message ?: t.javaClass.simpleName) + "). האקורדים זוהו מהשיר המלא"
            }
        } else if (engine == 1) {
            note = "מודל הפרדת הקול לא נמצא. האקורדים זוהו מהשיר המלא"
        }
        val start = if (audio != null) 0.72f else 0.1f
        val samples: FloatArray = audio ?: run {
            val decoding = "מפענח את קובץ האודיו..."
            report(decoding, 0f)
            AudioDecoder.decode(ctx, uri) { report(decoding, it * 0.1f) }
        }
        val stage = "מזהה אקורדים..."
        report(stage, start)
        val raw = ChordDetector.detectSmart(ctx, samples) { report(stage, start + it * (1f - start)) }
        val segs = smooth(raw)
        if (segs.isEmpty()) throw IllegalStateException("לא זוהו אקורדים בשיר")
        return ChordsResult(segs, note)
    }

    override fun toJson(result: ChordsResult): JSONObject =
        JSONObject().put("segs", Library.segsToJson(result.segs)).put("note", result.note ?: "")

    override fun fromJson(json: JSONObject, backing: File?): ChordsResult =
        ChordsResult(Library.segsFromJson(json.getJSONArray("segs")), json.optString("note", "").takeIf { it.isNotEmpty() })

    override fun noteFor(result: ChordsResult) = result.note

    /** Joins neighbours with the same chord and absorbs flickers shorter than 0.3 s into the chord before them. */
    private fun smooth(src: List<ChordSeg>): List<ChordSeg> {
        fun merge(list: List<ChordSeg>): ArrayList<ChordSeg> {
            val out = ArrayList<ChordSeg>()
            for (c in list) {
                val p = out.lastOrNull()
                if (p != null && p.name == c.name) out[out.size - 1] = ChordSeg(p.start, c.end, c.name) else out.add(c)
            }
            return out
        }
        val merged = merge(src)
        val kept = ArrayList<ChordSeg>()
        for (c in merged) {
            val p = kept.lastOrNull()
            if (p != null && c.end - c.start < 0.3) kept[kept.size - 1] = ChordSeg(p.start, c.end, p.name) else kept.add(c)
        }
        return merge(kept)
    }

    override fun showResult(result: ChordsResult) = view.setChords(result.segs)
    override fun onTime(seconds: Double) = view.setTime(seconds)
    override fun onClear() = view.setChords(emptyList())
    override fun onToneChanged(semitones: Int) { view.tone = semitones }
}

// ---------------------------------------------------------------- chord sheet

class SheetResult(val lines: List<SheetLine>, val note: String?, val vocals: File?)

class SheetScreen(app: App, open: String?) : SongScreen<SheetResult>(app, open) {
    override val screenTitle = "דף אקורדים"
    override val subtitle = "אקורדים ומילים מכל שיר"
    override val hint = "בחר שיר ויופיע כאן דף אקורדים"
    override val kind = Library.SHEET
    override val engines = listOf(
        Engine("מהיר", "מתמלל ישירות מהשיר המלא. מסתיים מהר יותר.", false),
        Engine("מדויק", "מפריד קודם את הקול מהנגינה ואז מתמלל רק אותו. איטי משמעותית, מילים מדויקות יותר, ואפשר להשמיע את הקול בלבד.", true)
    )

    private val sheet = SheetPanel()
    private val scroll = styledScroll(sheet)
    private var original: List<SheetLine> = emptyList()
    private var shown: List<SheetLine> = emptyList()
    private var level = 0
    private var scrollMode = 1
    private var vocalsFile: File? = null
    private var touchedAt = 0L
    private var lastTick = 0L
    private var scrollAcc = 0f
    private var targetY = -1
    private lateinit var levels: Segmented
    private lateinit var voiceSeg: Segmented
    private lateinit var speed: Seek
    private val autoScroll = Timer(30) { autoTick() }

    init {
        build()
        val touch = object : java.awt.event.MouseAdapter() {
            override fun mousePressed(e: java.awt.event.MouseEvent) { touchedAt = System.currentTimeMillis() }
            override fun mouseWheelMoved(e: java.awt.event.MouseWheelEvent) { touchedAt = System.currentTimeMillis() }
        }
        scroll.addMouseWheelListener(touch); scroll.verticalScrollBar.addMouseListener(touch); sheet.addMouseListener(touch)
        autoScroll.start()
    }

    override fun createContent(): JComponent = scroll.apply { isOpaque = false }

    override fun extras(): JComponent {
        levels = Segmented(ChordTools.LEVELS.toList(), 0) { level = it; refresh() }
        voiceSeg = Segmented(listOf("שיר מלא", "קול בלבד"), 0) { chooseVoice(it == 1) }
        val modes = Segmented(listOf("בלי גלילה", "לפי השיר", "מהירות קבועה"), 1) { scrollMode = it; speed.isVisible = it == 2 }
        speed = Seek(40, 10) { }.apply { isVisible = false; preferredSize = Dimension(140, 26) }
        fun flow(vararg c: JComponent) = JPanel(FlowLayout(FlowLayout.RIGHT, 6, 2)).apply { isOpaque = false; c.forEach { add(it) } }
        val row1 = flow(levels, chip("קל לנגינה") { easy() }.noFocus(), chip("A+") { sheet.zoom(0.1f) }.noFocus(), chip("A−") { sheet.zoom(-0.1f) }.noFocus(), chip("ייצוא") { export() }.noFocus())
        val row2 = flow(voiceSeg, modes, speed)
        return JPanel().apply { isOpaque = false; layout = BoxLayout(this, BoxLayout.Y_AXIS); row1.alignmentX = 1f; row2.alignmentX = 1f; add(row1); add(row2) }
    }

    override fun process(file: File, engine: Int, report: (String, Float) -> Unit): SheetResult {
        val uri = Uri.fromFile(file)
        val accurate = engine == 1
        // fast: decode 0-10%, chords 10-25%, lyrics 25-100%.  accurate: decode 0-4%, chords 4-12%, vocals 12-62%, lyrics 62-100%
        val decodeEnd = if (accurate) 0.04f else 0.10f
        val chordsEnd = if (accurate) 0.12f else 0.25f
        report("מפענח את קובץ האודיו...", 0f)
        val audio = AudioDecoder.decode(ctx, uri) { report("מפענח את קובץ האודיו...", it * decodeEnd) }
        val duration = audio.size / 16000.0

        report("מזהה אקורדים...", decodeEnd)
        val chords = ChordDetector.detectSmart(ctx, audio) { report("מזהה אקורדים...", decodeEnd + it * (chordsEnd - decodeEnd)) }

        var note: String? = null
        var asrAudio = audio
        var vocals: File? = null
        var lyricsStart = chordsEnd
        if (accurate) {
            val stage = "מפריד את הקול מהנגינה..."
            try {
                report(stage, chordsEnd)
                vocals = VocalSeparation.separate(ctx, uri, uri.toString()) { report(stage, chordsEnd + it * (0.62f - chordsEnd)) }
                report("מכין את הקול לתמלול...", 0.62f)
                asrAudio = VocalSeparation.toMono16k(vocals) { }
                lyricsStart = 0.62f
            } catch (t: Throwable) {
                t.printStackTrace()
                vocals = null; asrAudio = audio
                note = "הפרדת הקול נכשלה (" + (t.message ?: t.javaClass.simpleName) + "). התמלול נעשה מהשיר המלא"
            }
        }

        var words: List<Word> = emptyList()
        report("מתמלל מילים...", lyricsStart)
        try {
            val tr = LyricsTranscriber(ctx)
            try {
                words = tr.transcribe(asrAudio) { report("מתמלל מילים...", lyricsStart + it * (1f - lyricsStart)) }
                tr.warning?.let { w -> note = if (note == null) w else note + ". " + w }
            } finally { tr.release() }
        } catch (t: Throwable) {
            t.printStackTrace()
            words = emptyList()
            note = "התמלול נכשל (" + (t.message ?: t.javaClass.simpleName) + "). מוצגים אקורדים בלבד"
        }
        return SheetResult(SheetBuilder.build(words, chords, duration), note, vocals)
    }

    override fun toJson(result: SheetResult): JSONObject =
        JSONObject().put("lines", Library.linesToJson(result.lines)).put("note", result.note ?: "")

    override fun fromJson(json: JSONObject, backing: File?): SheetResult =
        SheetResult(Library.linesFromJson(json.getJSONArray("lines")), json.optString("note", "").takeIf { it.isNotEmpty() }, null)

    override fun noteFor(result: SheetResult) = result.note

    override fun onClear() {
        original = emptyList(); shown = emptyList(); sheet.setLines(emptyList()); vocalsFile = null
        level = 0; levels.selected = 0; voiceSeg.selected = 0
    }

    override fun showResult(result: SheetResult) {
        original = result.lines
        vocalsFile = result.vocals
        level = 0
        refresh()
        scroll.viewport.viewPosition = Point(0, 0)
    }

    override fun onToneChanged(semitones: Int) { refresh() }

    private fun refresh() {
        shown = ChordTools.apply(original, tone, level)
        sheet.setLines(shown)
        levels.selected = level
    }

    private fun easy() {
        if (original.isEmpty()) return
        level = 2
        val s = ChordTools.easiestShift(original)
        changeTone(s)
        refresh()
        val capo = (12 - s) % 12
        if (Settings.toneAudio(ctx)) { if (s != 0) app.toast("הסולם והשיר הוזזו ב-" + Tone.label(s) + " חצאי טון") }
        else if (capo != 0) app.toast("לנגינה עם השיר: קאפו בסריג $capo")
    }

    override fun onTime(seconds: Double) {
        if (!ready) return
        if (player.isPlaying || player.positionMs > 0) {
            val top = sheet.setTime(seconds)
            if (top >= 0 && scrollMode == 1) targetY = top - scroll.viewport.height / 3
        }
    }

    private fun autoTick() {
        if (!isShowing) return
        val now = System.currentTimeMillis()
        val dt = ((now - lastTick).coerceIn(0L, 100L)) / 1000f
        lastTick = now
        val idle = now - touchedAt > 2500
        val vp = scroll.viewport
        val maxY = max(0, sheet.height - vp.height)
        if (scrollMode == 1 && idle && targetY >= 0) {
            val cur = vp.viewPosition.y
            val goal = targetY.coerceIn(0, maxY)
            if (cur != goal) { val step = ((goal - cur) * 0.18).toInt().let { if (it == 0) (if (goal > cur) 1 else -1) else it }; vp.viewPosition = Point(0, (cur + step).coerceIn(0, maxY)) }
        }
        if (scrollMode == 2 && idle) {
            scrollAcc += (6 + speed.value * 1.2f) * dt
            val px = scrollAcc.toInt()
            if (px > 0) { vp.viewPosition = Point(0, (vp.viewPosition.y + px).coerceIn(0, maxY)); scrollAcc -= px }
        }
    }

    private fun export() {
        if (shown.isEmpty()) return
        Dialogs.choice(app.frame, "ייצוא דף האקורדים", null, listOf(
            Choice("PDF", "קובץ להדפסה", true, true) { save("pdf") },
            Choice("Word", "קובץ docx שאפשר לערוך", true, false) { save("docx") },
            Choice("ביטול", "", true, false)
        ))
    }

    private fun save(ext: String) {
        val base = sourceFile?.nameWithoutExtension ?: "chords"
        val f = app.saveFile("$base.$ext") ?: return
        try {
            f.outputStream().use { if (ext == "pdf") Exporter.pdf(shown, it) else Exporter.docx(shown, it) }
            app.toast("נשמר: " + f.name)
        } catch (t: Throwable) { t.printStackTrace(); app.toast("השמירה נכשלה: " + (t.message ?: "")) }
    }

    /** Switches playback between the full song and the isolated vocals (separating on demand if needed). */
    private fun chooseVoice(only: Boolean) {
        if (!only) { switchSource(false); return }
        if (vocalsFile != null) { switchSource(true); return }
        val src = sourceFile
        if (src == null || busy() || !VocalSeparation.available(ctx)) {
            voiceSeg.selected = 0
            app.toast("אי אפשר להפריד קול כרגע")
            return
        }
        val stage = "מפריד את הקול מהנגינה..."
        setStatus(stage)
        voiceSeg.isEnabled = false
        Thread {
            try {
                val f = VocalSeparation.separate(ctx, Uri.fromFile(src), Uri.fromFile(src).toString()) { report(stage, it) }
                SwingUtilities.invokeLater { if (!alive) return@invokeLater; vocalsFile = f; voiceSeg.isEnabled = true; setStatus("מוכן ✓"); switchSource(true) }
            } catch (t: Throwable) {
                t.printStackTrace()
                SwingUtilities.invokeLater { if (!alive) return@invokeLater; voiceSeg.isEnabled = true; voiceSeg.selected = 0; setStatus("הפרדת הקול נכשלה: " + (t.message ?: t.javaClass.simpleName)) }
            }
        }.start()
    }

    private fun switchSource(only: Boolean) {
        val src = if (only) vocalsFile else sourceFile
        if (src == null) { voiceSeg.selected = 0; return }
        voiceSeg.selected = if (only) 1 else 0
        switchPlayback(src)
    }

    override fun dispose() { autoScroll.stop(); super.dispose() }
}
