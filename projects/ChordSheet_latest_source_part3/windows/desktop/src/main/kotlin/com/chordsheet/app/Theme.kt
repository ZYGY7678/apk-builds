package com.chordsheet.app

import java.awt.*
import kotlin.collections.List
import java.awt.event.*
import java.awt.geom.RoundRectangle2D
import javax.swing.*
import javax.swing.plaf.basic.BasicScrollBarUI
import kotlin.math.sin

/** "Stage at night" palette (same colours as the Android app). In light mode AMBER is the violet accent. */
object Pal {
    @Volatile var light = false
    val BG get() = if (light) Color(0xF6F4FF) else Color(0x17142B)
    val SURFACE get() = if (light) Color(0xFFFFFF) else Color(0x221E3D)
    val RAISED get() = if (light) Color(0xE8E4FA) else Color(0x302A55)
    val TEXT get() = if (light) Color(0x1B1730) else Color(0xF4F2FF)
    val MUTED get() = if (light) Color(0x6B6590) else Color(0x9B95BF)
    val AMBER get() = if (light) Color(0x5B4BE1) else Color(0xFFC857)
    val AMBER_SOFT get() = if (light) Color(0x5B, 0x4B, 0xE1, 0x26) else Color(0xFF, 0xC8, 0x57, 0x26)
}

fun alpha(c: Color, a: Float) = Color(c.red, c.green, c.blue, (c.alpha * a).toInt().coerceIn(0, 255))

object Ui {
    @Volatile var scale = 1f
    fun font(size: Float, bold: Boolean = false): Font = Font("Segoe UI", if (bold) Font.BOLD else Font.PLAIN, 12).deriveFont(size * scale)

    fun label(text: String, size: Float, color: () -> Color = { Pal.TEXT }, bold: Boolean = false): JLabel = object : JLabel(text) {
        override fun getForeground(): Color = color()
    }.apply { font = font(size, bold) }

    fun rtl(c: Component) = c.applyComponentOrientation(ComponentOrientation.RIGHT_TO_LEFT)

    fun setup(g: Graphics): Graphics2D {
        val g2 = g as Graphics2D
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
        return g2
    }

    fun fill(g: Graphics2D, x: Float, y: Float, w: Float, h: Float, r: Float, c: Color) {
        g.color = c
        g.fill(RoundRectangle2D.Float(x, y, w, h, r * 2, r * 2))
    }
}

/** Round, focusable button (keyboard friendly: focus ring, Enter/Space press). */
open class RoundButton(text: String, private val primary: Boolean = false, private val radius: Int = 14, action: () -> Unit = {}) : JButton(text) {
    private var hover = false
    var bg: (() -> Color)? = null
    var fg: (() -> Color)? = null

    init {
        isContentAreaFilled = false; isBorderPainted = false; isFocusPainted = false; isOpaque = false
        cursor = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
        font = Ui.font(14f)
        border = BorderFactory.createEmptyBorder(9, 16, 9, 16)
        addActionListener { action() }
        addMouseListener(object : MouseAdapter() {
            override fun mouseEntered(e: MouseEvent) { hover = true; repaint() }
            override fun mouseExited(e: MouseEvent) { hover = false; repaint() }
        })
        addKeyListener(object : KeyAdapter() { override fun keyPressed(e: KeyEvent) { if (e.keyCode == KeyEvent.VK_ENTER) doClick() } })
        addFocusListener(object : FocusAdapter() {
            override fun focusGained(e: FocusEvent) { repaint() }
            override fun focusLost(e: FocusEvent) { repaint() }
        })
    }

    override fun paintComponent(g: Graphics) {
        val g2 = Ui.setup(g)
        var c = bg?.invoke() ?: if (primary) Pal.AMBER else Pal.RAISED
        if (hover && isEnabled) c = if (Pal.light) c.darker() else c.brighter()
        Ui.fill(g2, 0f, 0f, width.toFloat(), height.toFloat(), radius.toFloat(), c)
        if (hasFocus()) {
            g2.color = if (primary) Pal.TEXT else Pal.AMBER
            g2.stroke = BasicStroke(2f)
            g2.draw(RoundRectangle2D.Float(1f, 1f, width - 2f, height - 2f, radius * 2f, radius * 2f))
        }
        g2.font = font
        val fm = g2.fontMetrics
        g2.color = (fg?.invoke() ?: if (primary) Pal.BG else Pal.TEXT).let { if (isEnabled) it else alpha(it, 0.45f) }
        val tw = fm.stringWidth(text)
        g2.drawString(text, (width - tw) / 2, (height - fm.height) / 2 + fm.ascent)
    }
}

fun chip(text: String, primary: Boolean = false, action: () -> Unit) = RoundButton(text, primary, 14, action)

/** Panel with a rounded surface. */
open class Card(private val color: () -> Color = { Pal.SURFACE }, private val radius: Int = 20) : JPanel() {
    init { isOpaque = false }
    override fun paintComponent(g: Graphics) {
        Ui.fill(Ui.setup(g), 0f, 0f, width.toFloat(), height.toFloat(), radius.toFloat(), color())
    }
}

/** Plain background panel (follows the theme). */
open class Bg : JPanel() {
    override fun paintComponent(g: Graphics) { g.color = Pal.BG; g.fillRect(0, 0, width, height) }
}

/** Drifting colour blobs behind the screens ("aurora"). Draws the plain background when the effect is off. */
class AuroraPanel : JPanel(BorderLayout()) {
    private val t0 = System.currentTimeMillis()
    private val timer = Timer(60) { if (isShowing && Fx.aurora) repaint() }
    init { isOpaque = true }
    override fun addNotify() { super.addNotify(); timer.start() }
    override fun removeNotify() { timer.stop(); super.removeNotify() }
    override fun paintComponent(g: Graphics) {
        g.color = Pal.BG; g.fillRect(0, 0, width, height)
        if (!Fx.aurora || width < 10) return
        val g2 = Ui.setup(g)
        val t = (System.currentTimeMillis() - t0) / 1000.0
        draw(g2, 0.25 + 0.15 * sin(t * 0.21), 0.2 + 0.1 * sin(t * 0.17), 0.55, Color(0x7C, 0x5C, 0xFF))
        draw(g2, 0.8 + 0.1 * sin(t * 0.13 + 1), 0.7 + 0.12 * sin(t * 0.19), 0.5, Color(0xF4, 0x72, 0xB6))
        draw(g2, 0.55 + 0.2 * sin(t * 0.11 + 2), 0.95 + 0.05 * sin(t * 0.23), 0.45, Color(0x2D, 0xD4, 0xBF))
    }
    private fun draw(g: Graphics2D, fx: Double, fy: Double, fr: Double, c: Color) {
        val r = (maxOf(width, height) * fr).toFloat()
        val cx = (width * fx).toFloat(); val cy = (height * fy).toFloat()
        g.paint = RadialGradientPaint(cx, cy, r, floatArrayOf(0f, 1f), arrayOf(Color(c.red, c.green, c.blue, if (Pal.light) 40 else 55), Color(c.red, c.green, c.blue, 0)))
        g.fillRect(0, 0, width, height)
    }
}

/** A row of mutually exclusive options. */
class Segmented(private val options: List<String>, initial: Int, private val onPick: (Int) -> Unit) : JPanel(GridLayout(1, options.size, 2, 0)) {
    private val buttons = options.mapIndexed { i, s ->
        RoundButton(s, false, 12) { selected = i; onPick(i) }.apply {
            border = BorderFactory.createEmptyBorder(7, 10, 7, 10); font = Ui.font(13f)
            bg = { if (selected == i) Pal.AMBER else Pal.RAISED }
            fg = { if (selected == i) Pal.BG else Pal.MUTED }
        }
    }
    var selected = initial
        set(v) { field = v; repaint() }
    init { isOpaque = false; buttons.forEach { add(it) } }
}

/** Seek / value bar (always left to right). */
class Seek(var max: Int, var value: Int = 0, private val onUser: (Int) -> Unit) : JComponent() {
    var dragging = false
    init {
        preferredSize = Dimension(200, 26)
        cursor = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
        isFocusable = false
        val m = object : MouseAdapter() {
            override fun mousePressed(e: MouseEvent) { dragging = true; set(e.x) }
            override fun mouseDragged(e: MouseEvent) { set(e.x) }
            override fun mouseReleased(e: MouseEvent) { dragging = false }
        }
        addMouseListener(m); addMouseMotionListener(m)
    }
    private fun set(x: Int) {
        if (max <= 0) return
        value = ((x - 8).toDouble() / (width - 16).coerceAtLeast(1) * max).toInt().coerceIn(0, max)
        repaint(); onUser(value)
    }
    fun update(v: Int) { if (!dragging && v != value) { value = v; repaint() } }
    override fun paintComponent(g: Graphics) {
        val g2 = Ui.setup(g)
        val y = height / 2f - 3f
        Ui.fill(g2, 8f, y, width - 16f, 6f, 3f, Pal.RAISED)
        val frac = if (max > 0) value.toFloat() / max else 0f
        Ui.fill(g2, 8f, y, (width - 16f) * frac, 6f, 3f, Pal.AMBER)
        g2.color = Pal.TEXT
        g2.fillOval((8 + (width - 16) * frac - 8).toInt(), height / 2 - 8, 16, 16)
    }
}

/** Round play / pause button. */
class PlayButton(action: () -> Unit) : JComponent() {
    var playing = false
        set(v) { if (v != field) { field = v; repaint() } }
    init {
        preferredSize = Dimension(52, 52); cursor = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR); isFocusable = false
        addMouseListener(object : MouseAdapter() { override fun mouseClicked(e: MouseEvent) { action() } })
    }
    override fun paintComponent(g: Graphics) {
        val g2 = Ui.setup(g)
        g2.color = Pal.AMBER; g2.fillOval(2, 2, width - 4, height - 4)
        g2.color = Pal.BG
        val cx = width / 2; val cy = height / 2
        if (playing) { g2.fillRoundRect(cx - 9, cy - 10, 6, 20, 3, 3); g2.fillRoundRect(cx + 3, cy - 10, 6, 20, 3, 3) }
        else g2.fillPolygon(intArrayOf(cx - 6, cx - 6, cx + 10), intArrayOf(cy - 11, cy + 11, cy), 3)
    }
}

/** Animated equalizer + progress ring shown while a song is processed. */
class LoaderPanel : JComponent() {
    var progress = 0f
    private val timer = Timer(33) { if (isShowing) repaint() }
    override fun addNotify() { super.addNotify(); timer.start() }
    override fun removeNotify() { timer.stop(); super.removeNotify() }
    override fun paintComponent(g: Graphics) {
        val g2 = Ui.setup(g)
        val t = System.currentTimeMillis() / 180.0
        val cx = width / 2f; val cy = height / 2f - 10; val r = 72f
        g2.stroke = BasicStroke(6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        g2.color = Pal.RAISED; g2.drawOval((cx - r).toInt(), (cy - r).toInt(), (2 * r).toInt(), (2 * r).toInt())
        g2.color = Pal.AMBER
        g2.drawArc((cx - r).toInt(), (cy - r).toInt(), (2 * r).toInt(), (2 * r).toInt(), 90, (-360 * progress).toInt())
        g2.stroke = BasicStroke(7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        for (i in 0 until 5) {
            val h = (14 + 40 * (0.5 + 0.5 * sin(t + i * 1.1))).toFloat()
            val x = cx + (i - 2) * 16
            g2.drawLine(x.toInt(), (cy - h / 2).toInt(), x.toInt(), (cy + h / 2).toInt())
        }
        g2.font = Ui.font(18f); g2.color = Pal.TEXT
        val s = "${(progress * 100).toInt()}%"
        g2.drawString(s, cx - g2.fontMetrics.stringWidth(s) / 2f, cy + r + 38)
    }
}

class DarkScrollBarUI : BasicScrollBarUI() {
    override fun configureScrollBarColors() {}
    override fun createDecreaseButton(o: Int) = zero()
    override fun createIncreaseButton(o: Int) = zero()
    private fun zero() = JButton().apply { preferredSize = Dimension(0, 0) }
    override fun paintTrack(g: Graphics, c: JComponent, r: Rectangle) {}
    override fun paintThumb(g: Graphics, c: JComponent, r: Rectangle) {
        if (r.isEmpty) return
        Ui.fill(Ui.setup(g), r.x + 2f, r.y + 2f, r.width - 4f, r.height - 4f, 5f, Pal.RAISED)
    }
    override fun getPreferredSize(c: JComponent) = Dimension(12, 12)
}

fun styledScroll(view: Component): JScrollPane = JScrollPane(view).apply {
    border = null; isOpaque = false; viewport.isOpaque = false
    verticalScrollBar.setUI(DarkScrollBarUI()); verticalScrollBar.unitIncrement = 24
    horizontalScrollBar.setUI(DarkScrollBarUI())
}

class Choice(val title: String, val body: String = "", val enabled: Boolean = true, val primary: Boolean = false, val action: () -> Unit = {})

object Dialogs {
    /** Modal list of big options (like showChoice on Android). */
    fun choice(owner: Window?, title: String, sub: String?, choices: List<Choice>) {
        val dlg = JDialog(owner, Dialog.ModalityType.APPLICATION_MODAL)
        dlg.isUndecorated = true
        var picked: Choice? = null
        val box = object : JPanel() {
            override fun paintComponent(g: Graphics) {
                val g2 = Ui.setup(g)
                Ui.fill(g2, 0f, 0f, width.toFloat(), height.toFloat(), 24f, Pal.SURFACE)
                g2.color = Pal.RAISED; g2.stroke = BasicStroke(2f)
                g2.draw(RoundRectangle2D.Float(1f, 1f, width - 2f, height - 2f, 48f, 48f))
            }
        }.apply {
            isOpaque = false
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
            border = BorderFactory.createEmptyBorder(18, 20, 18, 20)
        }
        if (sub != null) box.add(Ui.label(sub, 13f, { Pal.MUTED }).apply { alignmentX = 1f })
        box.add(Ui.label(title, 20f, { Pal.TEXT }, true).apply { alignmentX = 1f; border = BorderFactory.createEmptyBorder(2, 0, 12, 0) })
        for (c in choices) {
            val b = object : RoundButton("", c.primary && c.enabled, 18, {}) {
                override fun getPreferredSize() = Dimension(440, if (c.body.isEmpty()) 52 else 84)
                override fun paintComponent(g: Graphics) {
                    val g2 = Ui.setup(g)
                    val prim = c.primary && c.enabled
                    Ui.fill(g2, 0f, 0f, width.toFloat(), height.toFloat(), 18f, if (prim) Pal.AMBER else Pal.RAISED)
                    if (hasFocus()) { g2.color = if (prim) Pal.TEXT else Pal.AMBER; g2.stroke = BasicStroke(2f); g2.draw(RoundRectangle2D.Float(1f, 1f, width - 2f, height - 2f, 36f, 36f)) }
                    val fg = if (prim) Pal.BG else Pal.TEXT
                    val ml = if (prim) Pal.BG else Pal.MUTED
                    val a = if (c.enabled) 1f else 0.45f
                    g2.font = Ui.font(17f, true); g2.color = alpha(fg, a)
                    g2.drawString(c.title, width - 16 - g2.fontMetrics.stringWidth(c.title), 28)
                    if (c.body.isNotEmpty()) {
                        g2.font = Ui.font(12.5f); g2.color = alpha(ml, a)
                        // simple word wrap, right aligned
                        val fm = g2.fontMetrics; var y = 50; var line = ""
                        for (w in c.body.split(' ')) {
                            val cand = if (line.isEmpty()) w else "$line $w"
                            if (fm.stringWidth(cand) > width - 32 && line.isNotEmpty()) { g2.drawString(line, width - 16 - fm.stringWidth(line), y); y += fm.height; line = w } else line = cand
                        }
                        if (line.isNotEmpty()) g2.drawString(line, width - 16 - fm.stringWidth(line), y)
                    }
                }
            }
            b.isEnabled = c.enabled
            b.addActionListener { picked = c; dlg.dispose() }
            b.alignmentX = 1f
            box.add(b); box.add(Box.createVerticalStrut(10))
        }
        dlg.contentPane = JPanel(BorderLayout()).apply { background = Pal.BG; add(box); border = BorderFactory.createLineBorder(Pal.RAISED, 2) }
        dlg.rootPane.registerKeyboardAction({ dlg.dispose() }, KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW)
        dlg.pack(); dlg.setLocationRelativeTo(owner)
        val first = choices.indexOfFirst { it.primary && it.enabled }.takeIf { it >= 0 } ?: choices.indexOfFirst { it.enabled }
        if (first >= 0) SwingUtilities.invokeLater { (box.components.filterIsInstance<RoundButton>().getOrNull(first))?.requestFocusInWindow() }
        dlg.isVisible = true
        picked?.action?.invoke()
    }

    fun confirm(owner: Window?, title: String, yes: String, body: String? = null, action: () -> Unit) =
        choice(owner, title, null, listOf(Choice(yes, body ?: "", true, true, action), Choice("ביטול", "", true, false)))
}
