package com.chordsheet.app

import android.net.Uri
import org.json.JSONObject
import java.awt.*
import java.awt.event.KeyEvent
import java.io.File
import javax.swing.*
import kotlin.collections.List

/** One selectable engine: [needsSeparation] engines use the vocal separation model. */
class Engine(val title: String, val body: String, val needsSeparation: Boolean)

fun <T : AbstractButton> T.noFocus(): T { isFocusable = false; return this }

/**
 * Shared screen of all song modes: pick a song, process it on a worker thread (progress loader), then play it while the
 * mode's own view follows the playback time. Port of the Android SongActivity (+ the player part of MainActivity).
 */
abstract class SongScreen<R : Any>(val app: App, private val openName: String?) : Bg() {
    protected val ctx get() = app.ctx

    protected abstract val screenTitle: String
    protected abstract val subtitle: String
    protected abstract val hint: String
    protected abstract val kind: String
    protected abstract val engines: List<Engine>

    protected abstract fun createContent(): JComponent
    protected abstract fun process(file: File, engine: Int, report: (String, Float) -> Unit): R
    protected abstract fun toJson(result: R): JSONObject
    protected abstract fun fromJson(json: JSONObject, backing: File?): R
    protected open fun backingOf(result: R): File? = null
    protected abstract fun showResult(result: R)
    protected abstract fun onTime(seconds: Double)
    protected open fun noteFor(result: R): String? = null
    protected open fun playbackFile(file: File, result: R): File = file
    protected open fun onClear() {}
    protected open fun onToneChanged(semitones: Int) {}
    protected open fun extras(): JComponent? = null
    protected open fun onResultShown(result: R) {}

    @Volatile protected var alive = true
    protected val player = Player()
    protected var ready = false
    protected var tone = 0
    protected var sourceFile: File? = null
    protected lateinit var statusLabel: JLabel
    private lateinit var titleLabel: JLabel
    private lateinit var pickBtn: RoundButton
    private lateinit var toneBox: JPanel
    private lateinit var toneLabel: JLabel
    private lateinit var playBtn: PlayButton
    private lateinit var seek: Seek
    private lateinit var timeLabel: JLabel
    private lateinit var loader: LoaderPanel
    private val cards = CardLayout()
    private lateinit var stage: JPanel
    private var baseAudio: File? = null
    private var renderGen = 0
    private var toneTimer: Timer? = null
    private val ticker = Timer(30) { tick() }

    protected fun audioTone() = if (Settings.toneAudio(ctx)) tone else 0
    protected fun busy() = !pickBtn.isEnabled

    protected fun build() {
        layout = BorderLayout(0, 6)
        border = BorderFactory.createEmptyBorder(10, 14, 10, 14)
        Ui.rtl(this)

        titleLabel = Ui.label(screenTitle, 22f, { Pal.TEXT }).apply { horizontalAlignment = SwingConstants.RIGHT }
        statusLabel = Ui.label(subtitle, 13f, { Pal.MUTED }).apply { horizontalAlignment = SwingConstants.RIGHT }
        val titles = JPanel(GridLayout(2, 1)).apply { isOpaque = false; add(titleLabel); add(statusLabel) }
        pickBtn = chip("בחר שיר", true) { openPicker() }.noFocus()
        val back = chip("חזרה ›") { app.back() }.noFocus()
        val head = JPanel(BorderLayout(10, 0)).apply {
            isOpaque = false
            add(back, BorderLayout.EAST); add(titles, BorderLayout.CENTER); add(pickBtn, BorderLayout.WEST)
        }
        add(head, BorderLayout.NORTH)

        val content = createContent()
        val empty = JPanel(GridBagLayout()).apply {
            isOpaque = false
            val box = JPanel().apply {
                isOpaque = false; layout = BoxLayout(this, BoxLayout.Y_AXIS)
                val note = object : JComponent() {
                    init { preferredSize = Dimension(112, 112); maximumSize = preferredSize; alignmentX = 0.5f }
                    override fun paintComponent(g: Graphics) {
                        val g2 = Ui.setup(g); g2.color = Pal.AMBER_SOFT; g2.fillOval(0, 0, 112, 112)
                        g2.font = Ui.font(54f); g2.color = Pal.AMBER; val fm = g2.fontMetrics
                        g2.drawString("♫", (112 - fm.stringWidth("♫")) / 2, (112 - fm.height) / 2 + fm.ascent)
                    }
                }
                add(note)
                add(Box.createVerticalStrut(16))
                add(Ui.label(screenTitle, 24f, { Pal.TEXT }).apply { alignmentX = 0.5f })
                add(Box.createVerticalStrut(6))
                add(Ui.label(hint, 14f, { Pal.MUTED }).apply { alignmentX = 0.5f })
                add(Box.createVerticalStrut(20))
                add(chip("בחר שיר", true) { openPicker() }.noFocus().apply { alignmentX = 0.5f })
            }
            add(box)
        }
        loader = LoaderPanel()
        stage = Card({ Pal.SURFACE }, 24).apply {
            layout = cards; border = BorderFactory.createEmptyBorder(8, 0, 8, 0)
            add(empty, "empty"); add(loader, "loader"); add(content, "content")
        }
        cards.show(stage, "empty")
        add(stage, BorderLayout.CENTER)

        playBtn = PlayButton { togglePlay() }
        seek = Seek(1) { if (ready) player.seek(it) }
        timeLabel = Ui.label("0:00 / 0:00", 13f, { Pal.MUTED })
        val playerRow = JPanel(BorderLayout(8, 0)).apply {
            isOpaque = false; componentOrientation = ComponentOrientation.LEFT_TO_RIGHT
            add(playBtn, BorderLayout.WEST); add(seek, BorderLayout.CENTER); add(timeLabel, BorderLayout.EAST)
        }
        toneLabel = Ui.label("טון 0", 15f, { Pal.AMBER }, true).apply { horizontalAlignment = SwingConstants.CENTER; preferredSize = Dimension(80, 30) }
        toneBox = JPanel(FlowLayout(FlowLayout.RIGHT, 6, 2)).apply {
            isOpaque = false; isVisible = false
            add(chip("−") { changeTone(tone - 1) }.noFocus()); add(toneLabel); add(chip("+") { changeTone(tone + 1) }.noFocus())
            add(chip("איפוס") { changeTone(0) }.noFocus())
        }
        val south = JPanel().apply {
            isOpaque = false; layout = BoxLayout(this, BoxLayout.Y_AXIS)
            extras()?.let { it.alignmentX = 1f; add(it) }
            toneBox.alignmentX = 1f; add(toneBox); playerRow.alignmentX = 1f; add(playerRow)
        }
        add(south, BorderLayout.SOUTH)

        keys()
        ticker.start()
        if (openName != null) SwingUtilities.invokeLater { openSaved(openName) }
    }

    private fun keys() {
        fun bind(code: Int, name: String, f: () -> Unit) {
            getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(code, 0), name)
            actionMap.put(name, object : AbstractAction() { override fun actionPerformed(e: java.awt.event.ActionEvent) { f() } })
        }
        bind(KeyEvent.VK_SPACE, "play") { if (ready) togglePlay() else if (!busy()) openPicker() }
        bind(KeyEvent.VK_ENTER, "play2") { if (ready) togglePlay() else if (!busy()) openPicker() }
        bind(KeyEvent.VK_UP, "toneUp") { if (toneBox.isVisible) changeTone(tone + 1) }
        bind(KeyEvent.VK_DOWN, "toneDown") { if (toneBox.isVisible) changeTone(tone - 1) }
        bind(KeyEvent.VK_RIGHT, "fwd") { if (ready) player.seek((player.positionMs + 10000).coerceAtMost(player.durationMs)) }
        bind(KeyEvent.VK_LEFT, "rew") { if (ready) player.seek((player.positionMs - 10000).coerceAtLeast(0)) }
        bind(KeyEvent.VK_ESCAPE, "back") { app.back() }
    }

    private fun tick() {
        if (!ready) return
        val ms = player.positionMs
        seek.update(ms)
        val dur = player.durationMs
        timeLabel.text = String.format("%d:%02d / %d:%02d", ms / 60000, ms / 1000 % 60, dur / 60000, dur / 1000 % 60)
        playBtn.playing = player.isPlaying
        onTime(ms / 1000.0)
    }

    protected fun togglePlay() {
        if (!ready) return
        if (player.isPlaying) player.pause() else player.play()
    }

    protected fun changeTone(v: Int) {
        tone = v.coerceIn(-Tone.MAX, Tone.MAX)
        toneLabel.text = "טון " + Tone.label(tone)
        onToneChanged(tone)
        if (baseAudio != null && Settings.toneAudio(ctx)) {
            toneTimer?.stop()
            toneTimer = Timer(450) { reloadAudio() }.apply { isRepeats = false; start() }
        }
    }

    protected fun releasePlayer() {
        renderGen++
        ready = false
        player.close()
        playBtn.playing = false
        seek.update(0); seek.max = 1
        timeLabel.text = "0:00 / 0:00"
    }

    private fun reloadAudio() { baseAudio?.let { loadAudio(it, keepPosition = true) } }

    /** Renders [base] (key shifted when needed) to a WAV on a worker thread and starts the player on it. */
    protected fun loadAudio(base: File, startMs: Int = 0, autoplay: Boolean = false, keepPosition: Boolean = false) {
        baseAudio = base
        val gen = ++renderGen
        val semis = audioTone()
        val needsWork = semis != 0 || !base.extension.equals("wav", true)
        if (needsWork) statusLabel.text = "מכין השמעה..."
        Thread {
            try {
                val wav = Player.wavFor(ctx, base, semis)
                SwingUtilities.invokeLater {
                    if (!alive || gen != renderGen) return@invokeLater
                    val pos = if (keepPosition && ready) player.positionMs else startMs
                    val play = if (keepPosition && ready) player.isPlaying else autoplay
                    if (player.open(wav, pos, play)) {
                        ready = true; seek.max = player.durationMs.coerceAtLeast(1)
                        if (needsWork) statusLabel.text = lastStatus
                    } else { ready = false; app.toast("לא ניתן להשמיע את הקובץ") }
                }
            } catch (t: Throwable) {
                t.printStackTrace()
                SwingUtilities.invokeLater { if (alive && gen == renderGen) { statusLabel.text = lastStatus; app.toast("שגיאה בהכנת ההשמעה: " + (t.message ?: "")) } }
            }
        }.start()
    }

    /** Switches what is played (e.g. vocals only) keeping the position. */
    protected fun switchPlayback(file: File) {
        val pos = if (ready) player.positionMs else 0
        val was = ready && player.isPlaying
        loadAudio(file, pos, was)
    }

    private var lastStatus = ""
    protected fun setStatus(s: String) { lastStatus = s; statusLabel.text = s }

    private fun lockUi(b: Boolean) { pickBtn.isEnabled = !b }

    private fun songName(f: File) = f.nameWithoutExtension

    fun openPicker() {
        val f = app.pickAudio() ?: return
        afterPick(f)
    }

    private fun afterPick(file: File) {
        val name = songName(file)
        if (Library.exists(ctx, kind, name)) {
            Dialogs.choice(app.frame, "\"$name\" כבר שמור", Library.kindTitle(kind), listOf(
                Choice("פתח את השמור", "נטען מיד, בלי עיבוד מחדש", true, true) { openSaved(name) },
                Choice("עבד מחדש", "מחליף את הגרסה השמורה", true, false) { chooseEngine(file) }
            ))
        } else chooseEngine(file)
    }

    private fun chooseEngine(file: File) {
        if (engines.size < 2) { start(file, 0); return }
        val fast = engines.indexOfFirst { !it.needsSeparation }.coerceAtLeast(0)
        if (Settings.weak(ctx)) { start(file, fast); return }
        val preset = Settings.defMode(ctx)
        if (preset == 1) { start(file, fast); return }
        val canSeparate = VocalSeparation.available(ctx)
        if (preset == 2) {
            val acc = engines.indexOfFirst { it.needsSeparation }
            if (acc >= 0 && canSeparate) { start(file, acc); return }
        }
        val last = Settings.int(ctx, "engine_$kind", 0)
        Dialogs.choice(app.frame, "באיזה מנוע לעבד?", songName(file), engines.mapIndexed { i, e ->
            val ok = !e.needsSeparation || canSeparate
            Choice(e.title, if (ok) e.body else "מודל הפרדת הקול לא נמצא בהתקנה הזו.", ok, i == last && ok) {
                Settings.setInt(ctx, "engine_$kind", i)
                start(file, i)
            }
        })
    }

    private fun beginLoading(title: String) {
        lockUi(true)
        releasePlayer(); baseAudio = null
        onClear()
        toneBox.isVisible = false
        tone = 0; toneLabel.text = "טון 0"
        titleLabel.text = title
        loader.progress = 0f
        cards.show(stage, "loader")
    }

    private fun failed(t: Throwable) {
        t.printStackTrace()
        if (!alive) return
        setStatus("שגיאה: " + (t.message ?: t.javaClass.simpleName))
        lockUi(false)
        cards.show(stage, "empty")
    }

    protected fun report(stage: String, p: Float) {
        SwingUtilities.invokeLater { if (alive) { setStatus(stage); loader.progress = p.coerceIn(0f, 1f) } }
    }

    fun openSaved(name: String) {
        beginLoading(name)
        setStatus("טוען שיר שמור...")
        Thread {
            try {
                val json = Library.data(ctx, kind, name) ?: throw IllegalStateException("השיר השמור לא נמצא")
                val backing = Library.backing(ctx, kind, name)
                val res = fromJson(json, backing)
                val src = Library.audio(ctx, kind, name)
                SwingUtilities.invokeLater {
                    if (!alive) return@invokeLater
                    sourceFile = src
                    finishShow(res, noteFor(res) ?: "נטען מהשמורים ✓", if (src != null || backing != null) playbackFile((src ?: backing)!!, res) else null)
                }
            } catch (t: Throwable) { SwingUtilities.invokeLater { failed(t) } }
        }.start()
    }

    private fun finishShow(res: R, status: String, play: File?) {
        lockUi(false)
        cards.show(stage, "content")
        showResult(res)
        toneBox.isVisible = true
        setStatus(status)
        onResultShown(res)
        if (play != null) loadAudio(play)
        requestFocusInWindow()
    }

    private fun start(file: File, requested: Int) {
        val engine = if (Settings.weak(ctx) && engines.getOrNull(requested)?.needsSeparation == true)
            engines.indexOfFirst { !it.needsSeparation }.coerceAtLeast(0) else requested
        val saveName = songName(file)
        val engineName = engines.getOrNull(engine)?.title ?: ""
        beginLoading(saveName)
        sourceFile = file
        Thread {
            try {
                val res = process(file, engine) { stage, p -> report(stage, p) }
                try {
                    if (Settings.autoSave(ctx)) Library.save(ctx, kind, saveName, engineName, toJson(res), Uri.fromFile(file), backingOf(res))
                } catch (t: Throwable) { t.printStackTrace() }
                SwingUtilities.invokeLater {
                    if (!alive) return@invokeLater
                    finishShow(res, noteFor(res) ?: "מוכן ✓", playbackFile(file, res))
                }
            } catch (t: Throwable) { SwingUtilities.invokeLater { failed(t) } }
        }.start()
    }

    /** Called by [App] when the screen is left. */
    open fun dispose() {
        alive = false
        ticker.stop(); toneTimer?.stop()
        VocalSeparation.cancel()
        releasePlayer()
    }
}
