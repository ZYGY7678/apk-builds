package com.chordsheet.app

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.ClipDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.media.MediaPlayer
import android.net.Uri
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject
import java.io.File

/**
 * Shared screen for the karaoke and chords-only modes: pick a song, process it on a worker thread
 * (with the progress loader), then play it while the mode's own view follows the playback time.
 */
/** One selectable engine: [needsSeparation] engines use the on-device vocal separation model. */
class Engine(val title: String, val body: String, val needsSeparation: Boolean)

abstract class SongActivity<R : Any> : BaseActivity() {
    override val wantsAwake: Boolean get() = true

    companion object {
        private const val REQ_PICK = 2001
    }

    protected abstract val screenTitle: String
    protected abstract val subtitle: String
    protected abstract val hint: String

    protected abstract fun createContent(): View
    /** Library type this screen saves under. */
    protected abstract val kind: String
    /** The processing engines to choose from after a song is picked (a single one = no question). */
    protected open val engines: List<Engine> = emptyList()

    protected abstract fun process(uri: Uri, engine: Int, report: (String, Float) -> Unit): R
    protected abstract fun toJson(result: R): JSONObject
    protected abstract fun fromJson(json: JSONObject, backing: File?): R
    /** Audio file (if any) that is played instead of the song itself and is saved with the result. */
    protected open fun backingOf(result: R): File? = null
    protected abstract fun showResult(result: R)
    protected abstract fun onTime(seconds: Double)
    protected open fun noteFor(result: R): String? = null
    /** What to play once [result] is ready (default: the picked song itself). */
    protected open fun playbackUri(uri: Uri, result: R): Uri = uri
    protected open fun onClear() {}
    /** The key (tone) was changed by [semitones] (0 = original). The song itself is shifted here; subclasses update what they show. */
    protected open fun onToneChanged(semitones: Int) {}

    private lateinit var status: TextView
    private lateinit var songTitle: TextView
    private lateinit var pick: TextView
    private lateinit var loader: LoaderView
    private lateinit var empty: LinearLayout
    private lateinit var content: View
    private lateinit var playBtn: PlayButton
    private lateinit var seek: SeekBar
    private lateinit var timeLabel: TextView
    private lateinit var toneBar: LinearLayout
    private lateinit var toneLabel: TextView
    private var tone = 0
    private var toneWarned = false

    private var player: MediaPlayer? = null
    private var ready = false
    private var d = 1f
    private val handler = Handler(Looper.getMainLooper())

    @Volatile
    private var alive = true
    private var bob: ObjectAnimator? = null

    private fun audioTone() = if (Settings.toneAudio(this)) tone else 0

    /** Changes the key: chord names follow it, and the song is shifted too (Android 6+; the tempo stays the same). */
    private fun setTone(v: Int) {
        tone = v.coerceIn(-Tone.MAX, Tone.MAX)
        toneLabel.text = "טון " + Tone.label(tone)
        onToneChanged(tone)
        if (!Tone.supported && audioTone() != 0 && !toneWarned) {
            toneWarned = true
            Toast.makeText(this, "שינוי הטון בהשמעה דורש אנדרואיד 6 ומעלה. מה שמוצג בכל זאת זז", Toast.LENGTH_LONG).show()
        }
        val p = player
        if (p != null && ready && p.isPlaying) Tone.apply(p, audioTone())
    }

    private fun reveal(v: View) {
        v.alpha = 0f
        v.translationY = 30 * d
        v.animate().alpha(1f).translationY(0f).setDuration(450).setInterpolator(DecelerateInterpolator()).start()
    }

    private fun dp(v: Int) = (v * d).toInt()

    private fun round(color: Int, radius: Int = 22) = GradientDrawable().apply { setColor(color); cornerRadius = radius * d }

    private fun label(value: String, size: Float, color: Int) = TextView(this).apply {
        text = value; textSize = size; setTextColor(color)
    }

    private fun chip(text: String, primary: Boolean = false, action: () -> Unit) = TextView(this).apply {
        this.text = text
        textSize = 14f
        gravity = Gravity.CENTER
        setSingleLine()
        setTextColor(if (primary) Pal.BG else Pal.TEXT)
        background = round(if (primary) Pal.AMBER else Pal.RAISED)
        setPadding(dp(14), dp(10), dp(14), dp(10))
        setOnClickListener { action() }
        pressScale()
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

    private fun songName(uri: Uri): String {
        val name = try {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        } catch (e: Exception) {
            null
        }
        return name?.substringBeforeLast('.') ?: screenTitle
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        d = resources.displayMetrics.density
        if (Build.VERSION.SDK_INT >= 21) {
            window.statusBarColor = Pal.BG
            window.navigationBarColor = Pal.BG
        }

        songTitle = label(screenTitle, 22f, Pal.TEXT).apply {
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            setSingleLine()
            ellipsize = TextUtils.TruncateAt.END
        }
        status = label(subtitle, 13f, Pal.MUTED)
        val titles = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            tag = "stretch"
            addView(songTitle)
            addView(status)
        }
        pick = chip("בחר שיר", true) { openPicker() }

        content = createContent().apply { visibility = View.GONE }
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
            bob = ObjectAnimator.ofFloat(note, "translationY", -6 * d, 6 * d).apply {
                duration = 1700
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
                interpolator = AccelerateDecelerateInterpolator()
                start()
            }
            addView(label(screenTitle, 24f, Pal.TEXT).apply { gravity = Gravity.CENTER; setPadding(0, dp(18), 0, dp(6)) })
            addView(label(hint, 14f, Pal.MUTED).apply { gravity = Gravity.CENTER })
            addView(chip("בחר שיר", true) { openPicker() }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(20) })
        }
        val stage = FrameLayout(this).apply {
            background = round(Pal.SURFACE, 24)
            setPadding(0, dp(8), 0, dp(8))
            addView(content)
            addView(empty, FrameLayout.LayoutParams(-1, -1))
            addView(loader)
        }

        playBtn = PlayButton(this).apply { setOnClickListener { togglePlay() }; pressScale() }
        seek = SeekBar(this)
        style(seek)
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar, p: Int, fromUser: Boolean) { if (fromUser && ready) player?.seekTo(p) }
            override fun onStartTrackingTouch(s: SeekBar) {}
            override fun onStopTrackingTouch(s: SeekBar) {}
        })
        timeLabel = label("0:00", 13f, Pal.MUTED)
        val playerRow = row(playBtn, seek, timeLabel).apply { layoutDirection = View.LAYOUT_DIRECTION_LTR }
        toneLabel = label("טון 0", 15f, Pal.AMBER).apply { typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; minWidth = dp(72) }
        toneBar = row(
            chip("−") { setTone(tone - 1) },
            toneLabel,
            chip("+") { setTone(tone + 1) },
            label("", 1f, Pal.MUTED).apply { tag = "stretch" },
            chip("איפוס") { setTone(0) }
        ).apply { visibility = View.GONE }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setBackgroundColor(Pal.BG)
            setPadding(dp(10), dp(8), dp(10), dp(8))
            addView(row(titles, pick))
            addView(stage, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(6); bottomMargin = dp(6) })
            addView(toneBar)
            addView(playerRow)
        }
        setContentView(root)
        handler.post(ticker)
        intent?.getStringExtra("open")?.let { name -> handler.post { openSaved(name) } }
    }

    private val ticker = object : Runnable {
        override fun run() {
            val p = player
            if (p != null && ready) {
                val ms = p.currentPosition
                seek.progress = ms
                timeLabel.text = String.format("%d:%02d / %d:%02d", ms / 60000, ms / 1000 % 60, seek.max / 60000, seek.max / 1000 % 60)
                playBtn.playing = p.isPlaying
                onTime(ms / 1000.0)
            }
            handler.postDelayed(this, 30)
        }
    }

    private fun togglePlay() {
        val p = player
        if (p == null || !ready) return
        if (p.isPlaying) p.pause() else { p.start(); Tone.apply(p, audioTone()) }
    }

    private fun releasePlayer() {
        ready = false
        player?.release()
        player = null
        playBtn.playing = false
        seek.progress = 0
    }

    private fun preparePlayer(uri: Uri) {
        try {
            val p = MediaPlayer()
            player = p
            p.setDataSource(this, uri)
            p.setOnPreparedListener {
                seek.max = it.duration
                ready = true
            }
            p.prepareAsync()
        } catch (e: Exception) {
            releasePlayer()
            Toast.makeText(this, "לא ניתן להשמיע את הקובץ", Toast.LENGTH_LONG).show()
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val p = player
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                if (p != null && ready) togglePlay() else if (pick.isEnabled) openPicker()
                return true
            }
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                if (toneBar.visibility == View.VISIBLE) {
                    setTone(tone + if (keyCode == KeyEvent.KEYCODE_DPAD_UP) 1 else -1)
                    return true
                }
            }
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (p != null && ready) {
                    val delta = if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) 10000 else -10000
                    p.seekTo((p.currentPosition + delta).coerceIn(0, p.duration))
                    return true
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onPause() {
        if (ready && player?.isPlaying == true) player?.pause()
        super.onPause()
    }

    override fun onDestroy() {
        alive = false
        bob?.cancel()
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
        if (requestCode != REQ_PICK || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        afterPick(uri)
    }

    /** A song that was already processed with this screen is offered from the library before processing again. */
    private fun afterPick(uri: Uri) {
        val name = songName(uri)
        if (Library.exists(this, kind, name)) {
            showChoice("\"$name\" כבר שמור", Library.kindTitle(kind), listOf(
                Choice("פתח את השמור", "נטען מיד, בלי עיבוד מחדש", true, true) { openSaved(name) },
                Choice("עבד מחדש", "מחליף את הגרסה השמורה", true, false) { chooseEngine(uri) }
            ))
        } else chooseEngine(uri)
    }

    private fun chooseEngine(uri: Uri) {
        if (engines.size < 2) { start(uri, 0); return }
        val fast = engines.indexOfFirst { !it.needsSeparation }.coerceAtLeast(0)
        if (Settings.weak(this)) { start(uri, fast); return }
        val preset = Settings.defMode(this)
        if (preset == 1) { start(uri, fast); return }
        if (preset == 2) {
            val acc = engines.indexOfFirst { it.needsSeparation }
            if (acc >= 0 && VocalSeparation.available(this)) { start(uri, acc); return }
        }
        val prefs = getSharedPreferences("ui", MODE_PRIVATE)
        val last = prefs.getInt("engine_$kind", 0)
        val canSeparate = VocalSeparation.available(this)
        showChoice("באיזה מנוע לעבד?", songName(uri), engines.mapIndexed { i, e ->
            val ok = !e.needsSeparation || canSeparate
            Choice(e.title, if (ok) e.body else "מודל הפרדת הקול לא נמצא בהתקנה הזו.", ok, i == last && ok) {
                prefs.edit().putInt("engine_$kind", i).apply()
                start(uri, i)
            }
        })
    }

    private fun openSaved(name: String) {
        pick.isEnabled = false
        releasePlayer()
        onClear()
        toneBar.visibility = View.GONE
        setTone(0)
        songTitle.text = name
        empty.visibility = View.GONE
        content.visibility = View.GONE
        loader.progress = 0f
        loader.visibility = View.VISIBLE
        status.text = "טוען שיר שמור..."
        Thread {
            try {
                val json = Library.data(this, kind, name) ?: throw IllegalStateException("השיר השמור לא נמצא")
                val backing = Library.backing(this, kind, name)
                val res = fromJson(json, backing)
                val src = (Library.audio(this, kind, name) ?: backing)?.let { Uri.fromFile(it) }
                runOnUiThread {
                    if (!alive) return@runOnUiThread
                    loader.visibility = View.GONE
                    pick.isEnabled = true
                    content.visibility = View.VISIBLE
                    reveal(content)
                    showResult(res)
                    toneBar.visibility = View.VISIBLE
                    status.text = noteFor(res) ?: "נטען מהשמורים ✓"
                    if (src != null) preparePlayer(playbackUri(src, res))
                }
            } catch (t: Throwable) {
                t.printStackTrace()
                runOnUiThread {
                    if (!alive) return@runOnUiThread
                    status.text = "שגיאה: " + (t.message ?: t.javaClass.simpleName)
                    loader.visibility = View.GONE
                    pick.isEnabled = true
                    empty.visibility = View.VISIBLE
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

    private fun start(uri: Uri, requested: Int) {
        val engine = if (Settings.weak(this) && engines.getOrNull(requested)?.needsSeparation == true)
            engines.indexOfFirst { !it.needsSeparation }.coerceAtLeast(0) else requested
        val saveName = songName(uri)
        val engineName = engines.getOrNull(engine)?.title ?: ""
        pick.isEnabled = false
        releasePlayer()
        onClear()
        toneBar.visibility = View.GONE
        setTone(0)
        songTitle.text = songName(uri)
        empty.visibility = View.GONE
        content.visibility = View.GONE
        loader.progress = 0f
        loader.visibility = View.VISIBLE
        Thread {
            try {
                val res = process(uri, engine) { stage, p -> report(stage, p) }
                try {
                    if (Settings.autoSave(this)) Library.save(this, kind, saveName, engineName, toJson(res), uri, backingOf(res))
                } catch (t: Throwable) {
                    t.printStackTrace()
                }
                runOnUiThread {
                    if (!alive) return@runOnUiThread
                    loader.visibility = View.GONE
                    pick.isEnabled = true
                    content.visibility = View.VISIBLE
                    reveal(content)
                    showResult(res)
                    toneBar.visibility = View.VISIBLE
                    status.text = noteFor(res) ?: "מוכן ✓"
                    preparePlayer(playbackUri(uri, res))
                }
            } catch (t: Throwable) {
                t.printStackTrace()
                runOnUiThread {
                    if (!alive) return@runOnUiThread
                    status.text = "שגיאה: " + (t.message ?: t.javaClass.simpleName)
                    loader.visibility = View.GONE
                    pick.isEnabled = true
                    empty.visibility = View.VISIBLE
                }
            }
        }.start()
    }

    override fun finish() {
        super.finish()
        if (Fx.anim) overridePendingTransition(com.chordsheet.app.R.anim.hold, com.chordsheet.app.R.anim.slide_out)
    }
}
