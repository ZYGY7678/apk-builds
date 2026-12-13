package com.chordsheet.app

import android.app.Activity
import android.app.Dialog
import android.graphics.drawable.ColorDrawable
import android.view.Window
import java.io.File
import android.view.MotionEvent
import android.text.TextUtils
import android.provider.OpenableColumns
import android.os.Build
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.ClipDrawable
import android.graphics.drawable.Drawable
import android.graphics.Typeface
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject
import kotlin.math.min

/** Plain Activity (no AndroidX) so the app runs on Android 4.4 and newer. */
class MainActivity : BaseActivity() {
    override val wantsAwake: Boolean get() = true

    companion object {
        private const val REQ_PICK = 1001
        private const val REQ_PDF = 1002
        private const val REQ_DOCX = 1003
        private const val MODE_FAST = 0
        private const val MODE_ACCURATE = 1
        private val SCROLL_MODES = arrayOf("בלי גלילה", "לפי השיר", "מהירות קבועה")
    }

    private class SheetResult(val lines: List<SheetLine>, val note: String?, val vocals: File?)

    private lateinit var pick: TextView
    private lateinit var status: TextView
    private lateinit var keyLabel: TextView
    private lateinit var levels: Segmented
    private lateinit var playBtn: PlayButton
    private lateinit var timeLabel: TextView
    private lateinit var speed: SeekBar
    private lateinit var seek: SeekBar
    private lateinit var scroll: ScrollView
    private lateinit var sheet: SheetView
    private lateinit var loader: LoaderView
    private lateinit var songTitle: TextView
    private lateinit var empty: LinearLayout
    private lateinit var voiceSeg: Segmented

    private var currentUri: Uri? = null
    private var vocalsFile: File? = null
    private var vocalsOnly = false

    private var original: List<SheetLine> = emptyList()
    private var shown: List<SheetLine> = emptyList()
    private var shift = 0
    private var level = 0
    private var scrollMode = 1
    private var player: MediaPlayer? = null
    private var ready = false
    private var touchedAt = 0L
    private var lastTick = 0L
    private var scrollAcc = 0f
    private var d = 1f
    private val handler = Handler(Looper.getMainLooper())

    @Volatile
    private var alive = true

    private fun dp(v: Int) = (v * d).toInt()

    private fun round(color: Int, radius: Int = 22) = GradientDrawable().apply { setColor(color); cornerRadius = radius * d }

    private fun label(value: String, size: Float, color: Int) = TextView(this).apply {
        text = value; textSize = size; setTextColor(color)
    }

    private fun chip(label: String, primary: Boolean = false, action: () -> Unit) = TextView(this).apply {
        text = label
        textSize = 14f
        gravity = Gravity.CENTER
        setSingleLine()
        setTextColor(if (primary) Pal.BG else Pal.TEXT)
        background = round(if (primary) Pal.AMBER else Pal.RAISED)
        setPadding(dp(14), dp(10), dp(14), dp(10))
        setOnTouchListener { v, e ->
            val down = e.action == MotionEvent.ACTION_DOWN
            if (down || e.action == MotionEvent.ACTION_UP || e.action == MotionEvent.ACTION_CANCEL) {
                val s = if (down) 0.93f else 1f
                v.animate().scaleX(s).scaleY(s).setDuration(90).start()
            }
            false
        }
        setOnClickListener { action() }
    }

    private fun style(bar: SeekBar) {
        fun line(color: Int) = InsetDrawable(round(color, 3), 0, dp(4), 0, dp(4))
        val layers = LayerDrawable(arrayOf<Drawable>(line(Pal.RAISED), ClipDrawable(line(Pal.AMBER), Gravity.LEFT, ClipDrawable.HORIZONTAL)))
        layers.setId(0, android.R.id.background)
        layers.setId(1, android.R.id.progress)
        bar.progressDrawable = layers
        bar.thumb = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Pal.TEXT); setSize(dp(16), dp(16)) }
        bar.thumbOffset = dp(8)
        bar.setPadding(dp(10), dp(6), dp(10), dp(6))
        bar.layoutDirection = View.LAYOUT_DIRECTION_LTR
    }

    private fun songName(uri: Uri): String {
        val name = try {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        } catch (e: Exception) {
            null
        }
        return name?.substringBeforeLast('.') ?: "דף אקורדים"
    }

    private fun row(vararg views: View) = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(4), 0, dp(4))
        for (v in views) {
            val stretch = v is SeekBar || v.tag == "stretch"
            val lp = LinearLayout.LayoutParams(if (stretch) 0 else -2, -2, if (stretch) 1f else 0f)
            lp.setMargins(dp(3), 0, dp(3), 0)
            addView(v, lp)
        }
    }

    private fun onSeek(bar: SeekBar, f: (Int) -> Unit) = bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(s: SeekBar, p: Int, fromUser: Boolean) { if (fromUser) f(p) }
        override fun onStartTrackingTouch(s: SeekBar) {}
        override fun onStopTrackingTouch(s: SeekBar) {}
    })

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        d = resources.displayMetrics.density
        if (Build.VERSION.SDK_INT >= 21) {
            window.statusBarColor = Pal.BG
            window.navigationBarColor = Pal.BG
        }

        songTitle = label("דף אקורדים", 22f, Pal.TEXT).apply {
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            setSingleLine()
            ellipsize = TextUtils.TruncateAt.END
        }
        status = label("אקורדים ומילים מכל שיר", 13f, Pal.MUTED)
        val titles = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            tag = "stretch"
            addView(songTitle)
            addView(status)
        }
        pick = chip("בחר שיר", true) { openPicker() }
        keyLabel = label("סולם 0", 14f, Pal.AMBER).apply { gravity = Gravity.CENTER; minWidth = dp(54) }
        sheet = SheetView(this)
        scroll = ScrollView(this).apply {
            addView(sheet)
            isVerticalFadingEdgeEnabled = true
            setFadingEdgeLength(dp(24))
            setOnTouchListener { _, _ -> touchedAt = SystemClock.uptimeMillis(); false }
        }
        loader = LoaderView(this).apply { visibility = View.GONE }
        empty = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(16), dp(24), dp(16))
            val note = label("♫", 54f, Pal.AMBER).apply {
                gravity = Gravity.CENTER
                background = round(Pal.AMBER_SOFT, 60)
            }
            addView(note, LinearLayout.LayoutParams(dp(112), dp(112)))
            addView(label("מה מנגנים היום?", 24f, Pal.TEXT).apply { gravity = Gravity.CENTER; setPadding(0, dp(18), 0, dp(6)) })
            addView(label("בחר שיר מהמכשיר ויופיע כאן דף אקורדים", 14f, Pal.MUTED).apply { gravity = Gravity.CENTER })
            addView(chip("בחר שיר", true) { openPicker() }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(20) })
        }
        val stage = FrameLayout(this).apply {
            background = round(Pal.SURFACE, 24)
            setPadding(0, dp(8), 0, dp(8))
            addView(scroll)
            addView(empty, FrameLayout.LayoutParams(-1, -1))
            addView(loader)
        }
        speed = SeekBar(this).apply { max = 100; progress = 20; visibility = View.GONE }
        style(speed)
        levels = Segmented(this, ChordTools.LEVELS, 0) { level = it; refresh() }
        val scrolling = Segmented(this, SCROLL_MODES, scrollMode) {
            scrollMode = it
            speed.visibility = if (it == 2) View.VISIBLE else View.GONE
        }
        voiceSeg = Segmented(this, arrayOf("השיר המלא", "קול בלבד"), 0) { chooseVoice(it == 1) }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = round(Pal.SURFACE, 20)
            setPadding(dp(10), dp(8), dp(10), dp(10))
            visibility = View.GONE
            addView(label("השמעה", 13f, Pal.MUTED))
            addView(voiceSeg, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(6) })
            addView(row(
                chip("−") { shift = if (shift <= -11) 0 else shift - 1; refresh() },
                keyLabel,
                chip("+") { shift = if (shift >= 11) 0 else shift + 1; refresh() },
                label("", 1f, Pal.MUTED).apply { tag = "stretch" },
                chip("קל לנגינה") { easy() }
            ))
            addView(row(
                label("גודל טקסט", 14f, Pal.MUTED).apply { tag = "stretch" },
                chip("א−") { sheet.zoom(-0.1f) },
                chip("א+") { sheet.zoom(0.1f) }
            ))
            addView(levels, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })
            addView(scrolling, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
            addView(speed, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
        }
        val tune = chip("כוונון") {
            if (panel.visibility == View.VISIBLE) { panel.visibility = View.GONE }
            else {
                panel.visibility = View.VISIBLE
                panel.alpha = 0f
                panel.translationY = -12 * d
                panel.animate().alpha(1f).translationY(0f).setDuration(200).start()
            }
        }
        playBtn = PlayButton(this).apply { setOnClickListener { togglePlay() } }
        seek = SeekBar(this)
        style(seek)
        onSeek(seek) { if (ready) player?.seekTo(it) }
        timeLabel = label("0:00", 13f, Pal.MUTED)
        val playerRow = row(playBtn, seek, timeLabel).apply { layoutDirection = View.LAYOUT_DIRECTION_LTR }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setBackgroundColor(Pal.BG)
            setPadding(dp(10), dp(8), dp(10), dp(8))
            addView(row(titles, tune, chip("יצוא") { export() }, pick))
            addView(panel, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })
            addView(stage, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(6); bottomMargin = dp(6) })
            addView(playerRow)
        }
        setContentView(root)
        root.alpha = 0f
        root.animate().alpha(1f).setDuration(450).start()
        handler.post(ticker)
        intent?.getStringExtra("open")?.let { name -> handler.post { openSaved(name) } }
    }

    private val ticker = object : Runnable {
        override fun run() {
            val now = SystemClock.uptimeMillis()
            val dt = (now - lastTick).coerceIn(0L, 100L) / 1000f
            lastTick = now
            val idle = now - touchedAt > 2500
            val p = player
            if (p != null && ready) {
                val ms = p.currentPosition
                seek.progress = ms
                timeLabel.text = String.format("%d:%02d / %d:%02d", ms / 60000, ms / 1000 % 60, seek.max / 60000, seek.max / 1000 % 60)
                playBtn.playing = p.isPlaying
                if (p.isPlaying || ms > 0) {
                    val top = sheet.setTime(ms / 1000.0)
                    if (top >= 0 && scrollMode == 1 && idle) scroll.smoothScrollTo(0, top - scroll.height / 3)
                }
            }
            if (scrollMode == 2 && idle) {
                scrollAcc += (4 + speed.progress * 0.8f) * d * dt
                val px = scrollAcc.toInt()
                if (px > 0) { scroll.scrollBy(0, px); scrollAcc -= px }
            }
            handler.postDelayed(this, 30)
        }
    }

    /** Semitones the song itself is shifted by: follows the key shown on the sheet (can be switched off in the settings). */
    private fun audioTone() = if (Settings.toneAudio(this)) shift else 0

    private var toneWarned = false

    private fun applyTone() {
        val p = player
        if (p == null || !ready || !p.isPlaying) return
        if (!Tone.supported && audioTone() != 0 && !toneWarned) {
            toneWarned = true
            Toast.makeText(this, "שינוי הטון בהשמעה דורש אנדרואיד 6 ומעלה. האקורדים מוצגים בסולם החדש", Toast.LENGTH_LONG).show()
        }
        Tone.apply(p, audioTone())
    }

    private fun togglePlay() {
        val p = player
        if (p == null || !ready) return
        if (p.isPlaying) p.pause() else { touchedAt = 0L; p.start(); applyTone() }
    }

    private fun releasePlayer() {
        ready = false
        player?.release()
        player = null
        playBtn.playing = false
        seek.progress = 0
    }

    private fun preparePlayer(uri: Uri, startMs: Int = 0, autoplay: Boolean = false) {
        try {
            val p = MediaPlayer()
            player = p
            p.setDataSource(this, uri)
            p.setOnPreparedListener {
                seek.max = it.duration
                if (startMs > 0) it.seekTo(min(startMs, it.duration))
                ready = true
                if (autoplay) { it.start(); applyTone() }
            }
            p.prepareAsync()
        } catch (e: Exception) {
            releasePlayer()
            Toast.makeText(this, "לא ניתן להשמיע את הקובץ", Toast.LENGTH_LONG).show()
        }
    }

    private fun refresh() {
        shown = ChordTools.apply(original, shift, level)
        sheet.setLines(shown)
        keyLabel.text = "סולם " + (if (shift > 0) "+$shift" else "$shift")
        levels.selected = level
        applyTone()
    }

    private fun easy() {
        if (original.isEmpty()) return
        shift = ChordTools.easiestShift(original)
        level = 2
        refresh()
        val capo = (12 - shift) % 12
        if (Settings.toneAudio(this) && Tone.supported) {
            if (shift != 0) Toast.makeText(this, "הסולם והשיר הוזזו ב-" + Tone.label(shift) + " חצאי טון", Toast.LENGTH_LONG).show()
        } else if (capo != 0) Toast.makeText(this, "לנגינה עם השיר: קאפו בסריג $capo", Toast.LENGTH_LONG).show()
    }

    private fun export() {
        if (shown.isEmpty()) return
        AlertDialog.Builder(this).setItems(arrayOf("PDF", "Word (docx)", "שיתוף כטקסט")) { _, i ->
            if (i == 2) {
                val s = Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, SheetBuilder.toChordPro(shown))
                startActivity(Intent.createChooser(s, null))
            } else {
                val c = Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType(if (i == 0) "application/pdf"
                        else "application/vnd.openxmlformats-officedocument.wordprocessingml.document")
                    .putExtra(Intent.EXTRA_TITLE, if (i == 0) "chords.pdf" else "chords.docx")
                try {
                    startActivityForResult(c, if (i == 0) REQ_PDF else REQ_DOCX)
                } catch (e: ActivityNotFoundException) {
                    Toast.makeText(this, "לא נמצאה אפליקציית קבצים", Toast.LENGTH_LONG).show()
                }
            }
        }.show()
    }

    private fun save(uri: Uri, isPdf: Boolean) {
        val lines = shown
        Thread {
            val msg = try {
                contentResolver.openOutputStream(uri)!!.use {
                    if (isPdf) Exporter.pdf(lines, it) else Exporter.docx(lines, it)
                }
                "הקובץ נשמר ✓"
            } catch (t: Throwable) {
                "השמירה נכשלה: " + t.message
            }
            runOnUiThread { Toast.makeText(this, msg, Toast.LENGTH_LONG).show() }
        }.start()
    }

    override fun onPause() {
        if (ready && player?.isPlaying == true) player?.pause()
        super.onPause()
    }

    override fun onDestroy() {
        alive = false
        VocalSeparation.cancel()
        handler.removeCallbacks(ticker)
        releasePlayer()
        super.onDestroy()
    }

    private fun openPicker() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "audio/*"
        }
        try {
            startActivityForResult(i, REQ_PICK)
        } catch (e: ActivityNotFoundException) {
            status.text = "שגיאה: לא נמצאה אפליקציית קבצים לבחירת שיר"
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data ?: return
        if (resultCode != RESULT_OK) return
        if (requestCode == REQ_PICK) afterPick(uri) else save(uri, requestCode == REQ_PDF)
    }

    /** A song that was already processed here is offered from the library before processing again. */
    private fun afterPick(uri: Uri) {
        val name = songName(uri)
        if (Library.exists(this, Library.SHEET, name)) {
            showChoice("\"$name\" כבר שמור", Library.kindTitle(Library.SHEET), listOf(
                Choice("פתח את השמור", "נטען מיד, בלי עיבוד מחדש", true, true) { openSaved(name) },
                Choice("עבד מחדש", "מחליף את הגרסה השמורה", true, false) { askMode(uri) }
            ))
        } else askMode(uri)
    }

    private fun openSaved(name: String) {
        pick.isEnabled = false
        releasePlayer()
        vocalsFile = null
        vocalsOnly = false
        voiceSeg.selected = 0
        empty.visibility = View.GONE
        songTitle.text = name
        original = emptyList()
        shift = 0
        level = 0
        refresh()
        scroll.scrollTo(0, 0)
        loader.progress = 0f
        loader.visibility = View.VISIBLE
        status.text = "טוען שיר שמור..."
        Thread {
            try {
                val json = Library.data(this, Library.SHEET, name) ?: throw IllegalStateException("השיר השמור לא נמצא")
                val lines = Library.linesFromJson(json.getJSONArray("lines"))
                val src = Library.audio(this, Library.SHEET, name)?.let { Uri.fromFile(it) }
                runOnUiThread {
                    if (!alive) return@runOnUiThread
                    currentUri = src
                    original = lines
                    refresh()
                    finishLoading()
                    sheet.alpha = 0f
                    sheet.translationY = 40 * d
                    sheet.animate().alpha(1f).translationY(0f).setDuration(500).start()
                    status.text = "נטען מהשמורים ✓"
                    if (src != null) preparePlayer(src)
                }
            } catch (t: Throwable) {
                t.printStackTrace()
                runOnUiThread {
                    if (!alive) return@runOnUiThread
                    status.text = "שגיאה: " + (t.message ?: t.javaClass.simpleName)
                    empty.visibility = View.VISIBLE
                    finishLoading()
                }
            }
        }.start()
    }

    private fun report(stage: String, p: Float) {
        runOnUiThread {
            if (!alive) return@runOnUiThread
            status.text = stage
            loader.progress = p
        }
    }

    private fun finishLoading() {
        loader.visibility = View.GONE
        pick.isEnabled = true
    }

    private fun start(uri: Uri, requested: Int) {
        val mode = if (Settings.weak(this)) MODE_FAST else requested
        pick.isEnabled = false
        releasePlayer()
        currentUri = uri
        vocalsFile = null
        vocalsOnly = false
        voiceSeg.selected = 0
        empty.visibility = View.GONE
        songTitle.text = songName(uri)
        original = emptyList()
        shift = 0
        level = 0
        refresh()
        scroll.scrollTo(0, 0)
        loader.progress = 0f
        loader.visibility = View.VISIBLE
        val saveName = songName(uri)
        Thread {
            try {
                val res = pipeline(uri, mode)
                try {
                    val data = JSONObject().put("lines", Library.linesToJson(res.lines)).put("note", res.note ?: "")
                    if (Settings.autoSave(this)) Library.save(this, Library.SHEET, saveName, if (mode == MODE_ACCURATE) "מדויק" else "מהיר", data, uri, null)
                } catch (t: Throwable) {
                    t.printStackTrace()
                }
                runOnUiThread {
                    if (!alive) return@runOnUiThread
                    original = res.lines
                    refresh()
                    finishLoading()
                    sheet.alpha = 0f
                    sheet.translationY = 40 * d
                    sheet.animate().alpha(1f).translationY(0f).setDuration(500).start()
                    vocalsFile = res.vocals
                    status.text = res.note ?: (if (res.vocals != null) "מוכן ✓ (קול בלבד: בכוונון)" else "מוכן ✓")
                    preparePlayer(uri)
                }
            } catch (t: Throwable) {
                t.printStackTrace()
                runOnUiThread {
                    if (!alive) return@runOnUiThread
                    status.text = "שגיאה: " + (t.message ?: t.javaClass.simpleName)
                    empty.visibility = View.VISIBLE
                    finishLoading()
                }
            }
        }.start()
    }

    private fun pipeline(uri: Uri, mode: Int): SheetResult {
        val accurate = mode == MODE_ACCURATE
        // fast: decode 0-10%, chords 10-25%, lyrics 25-100%.  accurate: decode 0-4%, chords 4-12%, vocals 12-62%, lyrics 62-100%
        val decodeEnd = if (accurate) 0.04f else 0.10f
        val chordsEnd = if (accurate) 0.12f else 0.25f
        report("מפענח את קובץ האודיו...", 0f)
        val audio = AudioDecoder.decode(this, uri) { report("מפענח את קובץ האודיו...", it * decodeEnd) }
        val duration = audio.size / 16000.0

        report("מזהה אקורדים...", decodeEnd)
        val chords = ChordDetector.detectSmart(this, audio) { report("מזהה אקורדים...", decodeEnd + it * (chordsEnd - decodeEnd)) }

        var note: String? = null
        var asrAudio = audio
        var vocals: File? = null
        var lyricsStart = chordsEnd
        if (accurate) {
            val stage = "מפריד את הקול מהנגינה..."
            try {
                report(stage, chordsEnd)
                vocals = VocalSeparation.separate(this, uri, uri.toString()) { report(stage, chordsEnd + it * (0.62f - chordsEnd)) }
                report("מכין את הקול לתמלול...", 0.62f)
                asrAudio = VocalSeparation.toMono16k(vocals) { }
                lyricsStart = 0.62f
            } catch (t: Throwable) {
                t.printStackTrace()
                vocals = null
                asrAudio = audio
                note = "הפרדת הקול נכשלה (" + (t.message ?: t.javaClass.simpleName) + "). התמלול נעשה מהשיר המלא"
            }
        }

        // Lyrics need the native sherpa-onnx library. If it cannot run on this device
        // (e.g. very old Android), fall back to a chords-only sheet instead of failing.
        var words: List<Word> = emptyList()
        report("מתמלל מילים...", lyricsStart)
        if (Settings.weak(this)) System.gc()
        try {
            val tr = LyricsTranscriber(this)
            try {
                words = tr.transcribe(asrAudio) { report("מתמלל מילים...", lyricsStart + it * (1f - lyricsStart)) }
                tr.warning?.let { w -> note = if (note == null) w else note + ". " + w }
            } finally {
                tr.release()
            }
        } catch (t: Throwable) {
            t.printStackTrace()
            words = emptyList()
            note = "התמלול נכשל (" + (t.message ?: t.javaClass.simpleName) + "). מוצגים אקורדים בלבד"
        }

        val lines = SheetBuilder.build(words, chords, duration)
        return SheetResult(lines, note, vocals)
    }

    /** The screen shown right after a song is picked: fast (full mix) or accurate (separate the voice first). */
    private fun askMode(uri: Uri) {
        val canSeparate = VocalSeparation.available(this)
        if (Settings.weak(this)) { start(uri, MODE_FAST); return }
        val preset = Settings.defMode(this)
        if (preset == 1) { start(uri, MODE_FAST); return }
        if (preset == 2 && canSeparate) { start(uri, MODE_ACCURATE); return }
        val dlg = Dialog(this)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dlg.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        fun option(title: String, body: String, enabled: Boolean, primary: Boolean, mode: Int) = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = round(if (primary && enabled) Pal.AMBER else Pal.RAISED, 18)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            alpha = if (enabled) 1f else 0.45f
            val fg = if (primary && enabled) Pal.BG else Pal.TEXT
            addView(label(title, 17f, fg).apply { typeface = Typeface.DEFAULT_BOLD })
            addView(label(body, 13f, if (primary && enabled) Pal.BG else Pal.MUTED).apply { setPadding(0, dp(3), 0, 0) })
            if (enabled) setOnClickListener { dlg.dismiss(); start(uri, mode) }
        }

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = round(Pal.SURFACE, 24)
            setPadding(dp(16), dp(16), dp(16), dp(16))
            addView(label(songName(uri), 13f, Pal.MUTED).apply { setSingleLine(); ellipsize = TextUtils.TruncateAt.END })
            addView(label("איך לתמלל את המילים?", 20f, Pal.TEXT).apply { setPadding(0, dp(2), 0, dp(12)) })
            addView(option("מהיר", "מתמלל ישירות מהשיר המלא. מסתיים מהר יותר.", true, true, MODE_FAST),
                LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
            addView(option("מדויק", if (canSeparate) "מפריד קודם את הקול מהנגינה ואז מתמלל רק אותו. איטי משמעותית, מילים מדויקות יותר, ואפשר להשמיע את הקול בלבד."
                else "מודל הפרדת הקול לא נמצא בהתקנה הזו.", canSeparate, false, MODE_ACCURATE))
        }
        dlg.setContentView(box)
        dlg.show()
        dlg.window?.setLayout((resources.displayMetrics.widthPixels * 0.92f).toInt(), WindowManager.LayoutParams.WRAP_CONTENT)
    }

    /** Switches playback between the full song and the isolated vocals (separating on demand if needed). */
    private fun chooseVoice(only: Boolean) {
        if (!only) { switchSource(false); return }
        if (vocalsFile != null) { switchSource(true); return }
        val uri = currentUri
        if (uri == null || !pick.isEnabled || !VocalSeparation.available(this)) {
            voiceSeg.selected = 0
            Toast.makeText(this, "אי אפשר להפריד קול כרגע", Toast.LENGTH_SHORT).show()
            return
        }
        pick.isEnabled = false
        loader.progress = 0f
        loader.visibility = View.VISIBLE
        val stage = "מפריד את הקול מהנגינה..."
        report(stage, 0f)
        Thread {
            try {
                val f = VocalSeparation.separate(this, uri, uri.toString()) { report(stage, it) }
                runOnUiThread {
                    if (!alive) return@runOnUiThread
                    vocalsFile = f
                    finishLoading()
                    status.text = "מוכן ✓"
                    switchSource(true)
                }
            } catch (t: Throwable) {
                t.printStackTrace()
                runOnUiThread {
                    if (!alive) return@runOnUiThread
                    finishLoading()
                    voiceSeg.selected = 0
                    status.text = "הפרדת הקול נכשלה: " + (t.message ?: t.javaClass.simpleName)
                }
            }
        }.start()
    }

    private fun switchSource(only: Boolean) {
        val src = if (only) vocalsFile?.let { Uri.fromFile(it) } else currentUri
        if (src == null) { voiceSeg.selected = 0; return }
        vocalsOnly = only
        voiceSeg.selected = if (only) 1 else 0
        val p = player
        val pos = if (p != null && ready) p.currentPosition else 0
        val resume = p != null && ready && p.isPlaying
        releasePlayer()
        preparePlayer(src, pos, resume)
    }

    override fun finish() {
        super.finish()
        if (Fx.anim) overridePendingTransition(R.anim.hold, R.anim.slide_out)
    }
}
