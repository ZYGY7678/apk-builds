package com.chordsheet.app

import android.content.Context
import java.awt.*
import java.io.File
import javax.swing.*
import kotlin.system.exitProcess

/** The application window: one screen at a time, a back stack, toasts, file dialogs. */
class App {
    val ctx: Context = DesktopEnv.context()
    val frame = JFrame("דף אקורדים")
    private val holder = JPanel(BorderLayout())
    private val stack = ArrayList<() -> JComponent>()
    private var current: JComponent? = null
    private val toastText = JLabel()
    private var toastTimer: Timer? = null

    private val glass = object : JComponent() {
        override fun contains(x: Int, y: Int) = false
        override fun paintComponent(g: Graphics) {
            val t = toastText.text
            if (t.isNullOrEmpty()) return
            val g2 = Ui.setup(g)
            g2.font = Ui.font(15f)
            val fm = g2.fontMetrics
            val w = fm.stringWidth(t) + 40; val h = fm.height + 22
            val x = (width - w) / 2f; val y = height - h - 34f
            Ui.fill(g2, x, y, w.toFloat(), h.toFloat(), 18f, Color(0x22, 0x1E, 0x3D, 235))
            g2.color = Color(0xF4, 0xF2, 0xFF)
            g2.drawString(t, x + 20, y + 11 + fm.ascent)
        }
    }

    init {
        applyLook()
        frame.defaultCloseOperation = WindowConstants.DO_NOTHING_ON_CLOSE
        frame.addWindowListener(object : java.awt.event.WindowAdapter() { override fun windowClosing(e: java.awt.event.WindowEvent) { quit() } })
        frame.size = Dimension(1040, 760)
        frame.minimumSize = Dimension(760, 560)
        frame.setLocationRelativeTo(null)
        frame.contentPane = holder
        frame.glassPane = glass
        glass.isVisible = true
        loadIcon()?.let { frame.iconImage = it }
        stack.add { HomeScreen(this) }
        show(stack.last())
        frame.isVisible = true
        SwingUtilities.invokeLater { firstRun() }
    }

    private fun loadIcon() = try { javax.imageio.ImageIO.read(App::class.java.classLoader.getResourceAsStream("icon.png")) } catch (e: Throwable) { null }

    fun applyLook() {
        Pal.light = Settings.light(ctx)
        Ui.scale = Settings.fontScale(ctx)
        Fx.anim = Settings.anim(ctx)
        Fx.aurora = Settings.aurora(ctx)
        holder.background = Pal.BG
        UIManager.put("ProgressBar.foreground", Pal.AMBER)
        UIManager.put("ProgressBar.background", Pal.RAISED)
        UIManager.put("ProgressBar.selectionForeground", Pal.TEXT)
        UIManager.put("ProgressBar.selectionBackground", Pal.TEXT)
    }

    private fun show(factory: () -> JComponent) {
        (current as? SongScreen<*>)?.dispose()
        val c = factory()
        current = c
        holder.removeAll()
        holder.add(c, BorderLayout.CENTER)
        Ui.rtl(holder)
        holder.revalidate(); holder.repaint()
        SwingUtilities.invokeLater { c.requestFocusInWindow() }
    }

    fun push(factory: () -> JComponent) { stack.add(factory); show(factory) }

    fun back() { if (stack.size > 1) { stack.removeAt(stack.size - 1); show(stack.last()) } }

    /** Re-reads the look settings (theme, font size, effects) and rebuilds the current screen. */
    fun rebuild() { applyLook(); show(stack.last()) }

    fun toast(msg: String) {
        SwingUtilities.invokeLater {
            toastText.text = msg
            glass.repaint()
            toastTimer?.stop()
            toastTimer = Timer(3500) { toastText.text = ""; glass.repaint() }.apply { isRepeats = false; start() }
        }
    }

    fun pickFile(title: String, pattern: String): File? {
        val d = FileDialog(frame, title, FileDialog.LOAD)
        d.file = pattern
        d.isVisible = true
        val n = d.file ?: return null
        return File(d.directory, n)
    }

    fun pickAudio(): File? = pickFile("בחר שיר", "*.mp3;*.m4a;*.wav;*.flac;*.ogg;*.aac;*.wma;*.opus;*.mp4;*.mkv;*.webm")

    fun saveFile(name: String): File? {
        val d = FileDialog(frame, "שמירה", FileDialog.SAVE)
        d.file = name
        d.isVisible = true
        val n = d.file ?: return null
        return File(d.directory, n)
    }

    /** First start: offer to download the models (transcription + vocal separation). */
    private fun firstRun() {
        val missing = ModelDownloader.missing(ctx)
        if (missing.isEmpty() || Settings.bool(ctx, "askedModels", false)) return
        Settings.setBool(ctx, "askedModels", true)
        Dialogs.choice(frame, "מודלים להורדה", "פעם אחת בלבד", listOf(
            Choice("הורד עכשיו", "מוריד את מודל התמלול והפרדת הקול (כמה מאות MB). אחר כך הכול עובד בלי אינטרנט.", true, true) {
                runJob(this, "מוריד מודלים", { cancel, stage, progress -> ModelDownloader.download(ctx, missing, cancel, stage, progress) }) { err ->
                    if (err == null) toast("המודלים מוכנים") else toast(if (err is DownloadCancelled) "בוטל. אפשר להוריד שוב בהגדרות" else "ההורדה נכשלה: " + (err.message ?: err.javaClass.simpleName))
                }
            },
            Choice("אחר כך", "אפשר להוריד או לייבא בכל זמן דרך ההגדרות", true, false)
        ))
    }

    fun quit() {
        (current as? SongScreen<*>)?.dispose()
        frame.dispose()
        exitProcess(0)
    }
}

fun main() {
    System.setProperty("file.encoding", "UTF-8")
    try { UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName()) } catch (e: Exception) {}
    SwingUtilities.invokeLater { App() }
}
