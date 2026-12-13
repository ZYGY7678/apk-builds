package com.chordsheet.app

import java.awt.*
import kotlin.collections.List
import java.awt.geom.AffineTransform
import javax.swing.JPanel
import javax.swing.Scrollable
import javax.swing.SwingConstants
import kotlin.math.*

private fun Graphics2D.textR(s: String, right: Float, base: Float) = drawString(s, right - fontMetrics.stringWidth(s), base)
private fun Graphics2D.textC(s: String, cx: Float, base: Float) = drawString(s, cx - fontMetrics.stringWidth(s) / 2f, base)

/** The chord sheet: words right to left with the chords above them; the line / word being played is lit. */
class SheetPanel : JPanel(), Scrollable {
    private class Cell(val line: Int, val word: Int, val text: String, val chord: String, val right: Float, val y: Float)

    private var lines: List<SheetLine> = emptyList()
    private var cells: List<Cell> = emptyList()
    private var curLine = -1
    private var curWord = -1
    private var changedAt = 0L
    private var slideTop = -1f
    private var slideBottom = -1f
    private var textScale = 1f
    private var laidWidth = -1
    private var rowH = 0f
    private val pad = 16f

    private fun wf() = Ui.font(21f * textScale)
    private fun cf() = Ui.font(16f * textScale, true)
    private fun fms(): Pair<FontMetrics, FontMetrics> {
        val img = java.awt.image.BufferedImage(1, 1, 1).createGraphics()
        return Pair(img.getFontMetrics(wf()), img.getFontMetrics(cf()))
    }

    init {
        isOpaque = false
        addComponentListener(object : java.awt.event.ComponentAdapter() { override fun componentResized(e: java.awt.event.ComponentEvent) { if (width != laidWidth) relayout() } })
        javax.swing.Timer(30) { if (isShowing && (slideTop >= 0f)) repaint() }.start()
    }

    fun zoom(step: Float) { textScale = (textScale + step).coerceIn(0.7f, 1.8f); relayout() }

    fun setLines(l: List<SheetLine>) { lines = l; curLine = -1; curWord = -1; slideTop = -1f; relayout() }

    private fun relayout() {
        val w = if (width > 0) width else 800
        laidWidth = width
        val (wm, cm) = fms()
        val gap = wm.height * 0.45f
        rowH = cm.height + wm.height + wm.height * 0.1f
        val out = ArrayList<Cell>()
        var y = pad
        for ((li, line) in lines.withIndex()) {
            if (line.kind == SheetLine.SECTION) y += wm.height * 0.4f
            var x = w - pad
            for ((wi, wd) in line.words.withIndex()) {
                val chord = wd.chords.asReversed().joinToString("  ")
                val shown = bidi(wd.text)
                val cw = max(wm.stringWidth(shown), cm.stringWidth(chord)).toFloat()
                if (x - cw < pad && x != w - pad) { x = w - pad; y += rowH }
                out.add(Cell(li, wi, shown, chord, x, y))
                x -= cw + gap
            }
            y += rowH + wm.height * 0.5f
        }
        cells = out
        val h = if (out.isEmpty()) 0 else ceil(out.last().y + rowH + 80).toInt()
        if (preferredSize.height != h) { preferredSize = Dimension(w, h); revalidate() }
        repaint()
    }

    /** Highlights position [t] (seconds). Returns the new line's top when the line changes, else -1. */
    fun setTime(t: Double): Int {
        var li = lines.indexOfLast { it.kind != SheetLine.SECTION && it.words.isNotEmpty() && it.start <= t }
        if (li >= 0 && t > lines[li].end + 1.5) li = -1
        val wi = if (li < 0) -1 else lines[li].words.indexOfLast { it.start <= t }
        if (li == curLine && wi == curWord) return -1
        val newLine = li != curLine
        if (newLine) changedAt = System.currentTimeMillis()
        curLine = li; curWord = wi
        repaint()
        return if (newLine) cells.firstOrNull { it.line == li }?.y?.toInt() ?: -1 else -1
    }

    override fun paintComponent(g: Graphics) {
        val g2 = Ui.setup(g)
        if (cells.isEmpty()) return
        val wFont = wf(); val cFont = cf()
        val wm = g2.getFontMetrics(wFont); val cm = g2.getFontMetrics(cFont)
        val instrNow = lines.getOrNull(curLine)?.kind == SheetLine.INSTR
        val active = if (instrNow) emptyList() else cells.filter { it.line == curLine }
        if (active.isNotEmpty()) {
            val a = min(1f, (System.currentTimeMillis() - changedAt) / 300f)
            val tTop = active.first().y - 8; val tBottom = active.last().y + rowH + 6
            if (slideTop < 0f) { slideTop = tTop; slideBottom = tBottom }
            else {
                slideTop += (tTop - slideTop) * 0.3f; slideBottom += (tBottom - slideBottom) * 0.3f
                if (abs(tTop - slideTop) <= 0.5f && abs(tBottom - slideBottom) <= 0.5f) { slideTop = tTop; slideBottom = tBottom }
            }
            Ui.fill(g2, 4f, slideTop, width - 8f, slideBottom - slideTop, 14f, alpha(Pal.RAISED, a))
            Ui.fill(g2, width - 7f, slideTop + 12, 3f, max(0f, slideBottom - slideTop - 24), 2f, Pal.AMBER)
        }
        for (c in cells) {
            val kind = lines.getOrNull(c.line)?.kind ?: SheetLine.LYRICS
            if (kind == SheetLine.SECTION) { header(g2, c, cm); continue }
            val instr = kind == SheetLine.INSTR
            val now = c.line == curLine && c.word == curWord
            val passed = instr && c.line == curLine && c.word < curWord
            if (now && c.text.isNotEmpty()) {
                Ui.fill(g2, c.right - wm.stringWidth(c.text) - 5, c.y + cm.height, wm.stringWidth(c.text) + 10f, rowH - cm.height, 8f, Pal.AMBER_SOFT)
            }
            if (c.chord.isNotEmpty() && (!instr || now)) {
                val cw = cm.stringWidth(c.chord)
                Ui.fill(g2, c.right - cw - 5, c.y, cw + 10f, cm.height.toFloat(), 9f, if (now) Pal.AMBER else Pal.AMBER_SOFT)
            }
            if (c.chord.isNotEmpty() && (!instr || now)) {
                g2.font = cFont
                g2.color = if (now) Pal.BG else if (passed) Pal.MUTED else Pal.AMBER
                g2.textR(c.chord, c.right, c.y + cm.ascent)
            }
            if (c.text.isNotEmpty()) {
                g2.font = wFont; g2.color = Pal.TEXT
                g2.textR(c.text, c.right, c.y + cm.height + wm.ascent)
            }
        }
    }

    private fun header(g2: Graphics2D, c: Cell, cm: FontMetrics) {
        val f = Ui.font(15f * textScale, true)
        g2.font = f
        val fm = g2.fontMetrics
        val w = fm.stringWidth(c.text)
        val top = c.y + cm.height * 0.9f
        Ui.fill(g2, c.right - w - 12, top, w + 22f, fm.height + 6f, 12f, Pal.AMBER_SOFT)
        g2.color = Pal.AMBER
        g2.textR(c.text, c.right, top + 3 + fm.ascent)
    }

    override fun getPreferredScrollableViewportSize() = Dimension(600, 400)
    override fun getScrollableUnitIncrement(r: Rectangle, o: Int, d: Int) = 28
    override fun getScrollableBlockIncrement(r: Rectangle, o: Int, d: Int) = max(100, r.height - 60)
    override fun getScrollableTracksViewportWidth() = true
    override fun getScrollableTracksViewportHeight() = false
}

private class KItem(val line: SheetLine, val tag: String?)

/** Karaoke stage: the sentence being sung big and centred with the sung part filled word by word, previous / next sentence around it. */
class KaraokeView : JPanel() {
    private var items: List<KItem> = emptyList()
    private var t = 0.0
    private var curKey = Int.MIN_VALUE
    private var changedAt = 0L
    init { isOpaque = false }

    fun setLines(l: List<SheetLine>) {
        var tag: String? = null
        val list = ArrayList<KItem>()
        for (line in l) {
            if (line.kind == SheetLine.SECTION) tag = line.words.firstOrNull()?.text
            else if (line.kind == SheetLine.LYRICS && line.words.isNotEmpty()) list.add(KItem(line, tag))
        }
        items = list; t = 0.0; curKey = Int.MIN_VALUE; repaint()
    }

    fun setTime(s: Double) { t = s; repaint() }

    private fun rows(line: SheetLine, fm: FontMetrics, maxW: Float): List<List<Int>> {
        val gap = fm.height * 0.3f
        val out = ArrayList<MutableList<Int>>()
        var x = 0f
        for ((i, w) in line.words.withIndex()) {
            val ww = fm.stringWidth(bidi(w.text))
            if (out.isEmpty() || (x + gap + ww > maxW && out.last().isNotEmpty())) { out.add(ArrayList()); x = 0f }
            if (out.last().isNotEmpty()) x += gap
            x += ww
            out.last().add(i)
        }
        return out
    }

    private fun rowWidth(line: SheetLine, row: List<Int>, fm: FontMetrics): Float {
        var w = 0f
        for (i in row) w += fm.stringWidth(bidi(line.words[i].text))
        return w + (row.size - 1).coerceAtLeast(0) * fm.height * 0.3f
    }

    private fun heightOf(rows: List<List<Int>>, fm: FontMetrics) = rows.size * fm.height * 1.15f

    private fun drawLine(g: Graphics2D, line: SheetLine, f: Font, rows: List<List<Int>>, top: Float, lit: Boolean, a: Float): Float {
        g.font = f
        val fm = g.fontMetrics
        val rowH = fm.height * 1.15f
        val gap = fm.height * 0.3f
        var y = top
        val dim = alpha(Pal.TEXT, 0.78f * a)
        val faint = alpha(Pal.TEXT, 0.4f * a)
        for (row in rows) {
            var x = (width + rowWidth(line, row, fm)) / 2f
            val base = y + fm.ascent
            for (i in row) {
                val w = line.words[i]
                val shown = bidi(w.text)
                val ww = fm.stringWidth(shown).toFloat()
                val sung = lit && t >= w.start && t < w.end
                val old: AffineTransform = g.transform
                if (sung) { g.translate((x - ww / 2f).toDouble(), (y + rowH / 2f).toDouble()); g.scale(1.07, 1.07); g.translate(-(x - ww / 2f).toDouble(), -(y + rowH / 2f).toDouble()) }
                g.color = if (lit) dim else faint
                g.textR(shown, x, base)
                if (lit) {
                    val frac = ((t - w.start) / (w.end - w.start).coerceAtLeast(0.05)).coerceIn(0.0, 1.0).toFloat()
                    if (frac > 0f) {
                        val oc = g.clip
                        g.clipRect((x - ww * frac).toInt(), (y - 4).toInt(), (ww * frac + 2).toInt() + 1, (rowH + 8).toInt())
                        g.color = alpha(Pal.AMBER, a)
                        g.textR(shown, x, base)
                        g.clip = oc
                    }
                }
                g.transform = old
                x -= ww + gap
            }
            y += rowH
        }
        return y
    }

    private fun drawTag(g: Graphics2D, text: String, top: Float, a: Float): Float {
        g.font = Ui.font(13f, true)
        val fm = g.fontMetrics
        val s = bidi(text)
        val w = fm.stringWidth(s)
        val h = fm.height + 8f
        Ui.fill(g, (width - w) / 2f - 14, top, w + 28f, h, h / 2f, alpha(Pal.AMBER_SOFT, a))
        g.color = alpha(Pal.AMBER, a)
        g.textC(s, width / 2f, top + 4 + fm.ascent)
        return h
    }

    private fun tagBlock(g: Graphics2D): Float { g.font = Ui.font(13f, true); return g.fontMetrics.height + 8f + 10f }

    private fun drawEqualizer(g: Graphics2D, top: Float, a: Float) {
        val n = 7; val bw = 5f; val gap = 4f
        val now = System.currentTimeMillis() / 1000.0
        var x = (width - (n * bw + (n - 1) * gap)) / 2f
        for (i in 0 until n) {
            val v = 0.35f + 0.65f * (0.5f + 0.5f * sin(now * (3.2 + i * 0.55) + i * 1.7)).toFloat()
            val h = 20f * v
            Ui.fill(g, x, top + 20 - h, bw, h, bw / 2f, alpha(Pal.AMBER, a * 0.9f))
            x += bw + gap
        }
    }

    private fun drawBar(g: Graphics2D, frac: Float, y: Float, w: Float, a: Float) {
        val left = (width - w) / 2f
        Ui.fill(g, left, y, w, 4f, 2f, alpha(Pal.RAISED, a))
        Ui.fill(g, left + w * (1f - frac), y, w * frac, 4f, 2f, alpha(Pal.AMBER, a))      // fills from the right (RTL)
    }

    override fun paintComponent(g0: Graphics) {
        if (width == 0 || items.isEmpty()) return
        val g = Ui.setup(g0)
        val last = items.indexOfLast { it.line.start <= t }
        var cur = -1; var gapNext = -1; var from = 0.0
        if (last >= 0 && t <= items[last].line.end + 0.8) cur = last
        else {
            val next = last + 1
            if (next < items.size) {
                from = if (last >= 0) items[last].line.end else 0.0
                val to = items[next].line.start
                if (last < 0) { if (to >= 1.0 && t < to - 0.05) gapNext = next else cur = next }
                else if (to - from >= 2.5 && t < to - 0.7) gapNext = next else cur = next
            } else cur = last
        }
        if (cur < 0 && gapNext < 0) return

        val key = if (gapNext >= 0) -1000 - gapNext else cur
        val now = System.currentTimeMillis()
        if (key != curKey) { curKey = key; changedAt = now }
        val age = min(1f, (now - changedAt) / 280f)
        val ease = 1f - (1f - age) * (1f - age)
        val o = age - 1f
        val slide = o * o * (2.4f * o + 1.4f) + 1f
        val a = 0.3f + 0.7f * ease

        val maxW = width - 32f
        val bigSize = (width / 8.5f).coerceIn(16f * Ui.scale, 38f * Ui.scale * 1.4f)
        var bigF = Font("Segoe UI", Font.BOLD, 12).deriveFont(bigSize)
        var smallF = Font("Segoe UI", Font.PLAIN, 12).deriveFont(bigSize * 0.58f)
        val smallM = g.getFontMetrics(smallF)
        val old = g.transform
        g.translate(0.0, ((1f - slide) * 22f).toDouble())

        if (gapNext >= 0) {
            val nextItem = items[gapNext]
            val to = nextItem.line.start
            bigF = bigF.deriveFont(bigSize * 0.9f)
            val bm = g.getFontMetrics(bigF)
            val intro = gapNext == 0
            val title = if (intro) "♪ פתיחה ♪" else "♪ מנגינה ♪"
            val nextRows = rows(nextItem.line, smallM, maxW)
            val total = bm.height + 36f + 24f + 26f + (if (intro) bm.height else 0) + (if (nextItem.tag != null) tagBlock(g) else 0f) + heightOf(nextRows, smallM)
            var y = ((height - total) / 2f).coerceAtLeast(8f)
            g.font = bigF; g.color = alpha(Pal.AMBER, a)
            g.textC(title, width / 2f, y + bm.ascent)
            y += bm.height + 10f
            drawEqualizer(g, y, a); y += 26f
            val frac = ((t - from) / (to - from).coerceAtLeast(0.1)).coerceIn(0.0, 1.0).toFloat()
            drawBar(g, 1f - frac, y, min(width * 0.5f, 220f), a); y += 24f
            val secs = ceil(to - t).toInt().coerceAtLeast(1)
            if (intro) {
                val within = ((to - t) - floor(to - t)).toFloat()
                val pop = 1f + 0.35f * within * within * within
                val o2 = g.transform
                g.translate(width / 2.0, (y + bm.height / 2f).toDouble()); g.scale(pop.toDouble(), pop.toDouble()); g.translate(-width / 2.0, -(y + bm.height / 2f).toDouble())
                g.font = bigF; g.color = alpha(Pal.TEXT, a)
                g.textC(secs.toString(), width / 2f, y + bm.ascent)
                g.transform = o2
                y += bm.height + 16f
            } else {
                g.font = smallF; g.color = alpha(Pal.MUTED, a)
                g.textC("עוד $secs", width / 2f, y + smallM.ascent)
                y += smallM.height + 22f
            }
            if (nextItem.tag != null) { drawTag(g, nextItem.tag, y, a); y += tagBlock(g) }
            drawLine(g, nextItem.line, smallF, nextRows, y, false, a)
            g.transform = old
            return
        }

        val item = items[cur]
        val bm = g.getFontMetrics(bigF)
        val bigRows = rows(item.line, bm, maxW)
        val prevItem = items.getOrNull(cur - 1)
        val nextItem = items.getOrNull(cur + 1)
        val nextRows = if (nextItem != null) rows(nextItem.line, smallM, maxW) else emptyList()
        var prevRows = if (prevItem != null) rows(prevItem.line, smallM, maxW) else emptyList()
        val tagH = if (item.tag != null) tagBlock(g) else 0f
        val bigH = heightOf(bigRows, bm)
        val nextH = heightOf(nextRows, smallM)
        val gapH = if (nextRows.isEmpty()) 0f else 30f
        var prevH = heightOf(prevRows, smallM) + 18f
        if (tagH + prevH + bigH + 16f + gapH + nextH > height) { prevRows = emptyList(); prevH = 0f }
        val total = tagH + prevH + bigH + 16f + gapH + nextH
        var y = ((height - total) / 2f).coerceAtLeast(8f)
        if (item.tag != null) { drawTag(g, item.tag, y, a); y += tagH }
        if (prevItem != null && prevRows.isNotEmpty()) y = drawLine(g, prevItem.line, smallF, prevRows, y, false, a * 0.7f) + 18f
        y = drawLine(g, item.line, bigF, bigRows, y, true, a)
        val lineFrac = ((t - item.line.start) / (item.line.end - item.line.start).coerceAtLeast(0.2)).coerceIn(0.0, 1.0).toFloat()
        drawBar(g, lineFrac, y + 6f, min(width * 0.35f, 140f), a)
        if (nextItem != null) drawLine(g, nextItem.line, smallF, nextRows, y + 16f + gapH, false, a)
        g.transform = old
    }
}

/** Chords only: the chord playing now in huge letters, the previous one on the right, the next one on the left. */
class ChordsLiveView : JPanel() {
    private var segs: List<ChordSeg> = emptyList()
    var tone = 0
        set(v) { if (v != field) { field = v; repaint() } }
    private var t = 0.0
    private var idx = -1
    private var changedAt = 0L
    init { isOpaque = false }

    private fun shown(n: String) = if (tone == 0) n else ChordTools.convert(n, tone, 0)

    fun setChords(l: List<ChordSeg>) { segs = l; t = 0.0; idx = -1; repaint() }

    fun setTime(s: Double) {
        t = s
        val i = segs.indexOfLast { it.start <= s }
        if (i != idx) { idx = i; changedAt = System.currentTimeMillis() }
        repaint()
    }

    private fun bold(size: Float) = Font("Segoe UI", Font.BOLD, 12).deriveFont(size)

    override fun paintComponent(g0: Graphics) {
        if (width == 0 || segs.isEmpty()) return
        val g = Ui.setup(g0)
        val w = width.toFloat(); val h = height.toFloat()
        val sideW = w * 0.22f
        val centerW = w - 2 * sideW
        val cx = w / 2f; val cy = h / 2f

        // constant size so the chord does not jump around: fit the widest name ("Abm") into the middle
        val ref = g.getFontMetrics(bold(100f)).stringWidth("Abm")
        val size = min(100f * centerW * 0.95f / ref, h * 0.5f)
        val sideSize = size * 0.38f

        val age = min(1f, (System.currentTimeMillis() - changedAt) / 180f)
        val pop = 1f + 0.18f * (1f - age)
        g.font = bold(size)
        var fm = g.fontMetrics
        val name = if (idx >= 0) shown(segs[idx].name) else "—"
        val old = g.transform
        g.translate(cx.toDouble(), cy.toDouble()); g.scale(pop.toDouble(), pop.toDouble()); g.translate(-cx.toDouble(), -cy.toDouble())
        g.color = Pal.AMBER
        g.textC(name, cx, cy + (fm.ascent - fm.descent) / 2f)
        g.transform = old

        val ringAge = (System.currentTimeMillis() - changedAt) / 650f
        if (idx >= 0 && ringAge < 1f) {
            g.stroke = BasicStroke(1f + 3f * (1f - ringAge))
            g.color = alpha(Pal.AMBER, (1f - ringAge) * 0.66f)
            val r = size * (0.45f + 0.85f * ringAge)
            g.drawOval((cx - r).toInt(), (cy - r).toInt(), (2 * r).toInt(), (2 * r).toInt())
        }

        if (idx >= 0) {
            val start = segs[idx].start
            val end = if (idx + 1 < segs.size) segs[idx + 1].start else segs[idx].end
            val frac = ((t - start) / (end - start).coerceAtLeast(0.1)).coerceIn(0.0, 1.0).toFloat()
            val y = cy + size * 0.62f
            Ui.fill(g, cx - centerW / 2f, y, centerW, 5f, 3f, Pal.RAISED)
            Ui.fill(g, cx - centerW / 2f, y, centerW * frac, 5f, 3f, Pal.AMBER)
        }

        g.font = bold(sideSize)
        fm = g.fontMetrics
        val sy = cy + (fm.ascent - fm.descent) / 2f
        g.color = alpha(Pal.TEXT, 0.75f)
        segs.getOrNull(idx - 1)?.let { g.textC(shown(it.name), w - sideW / 2f, sy) }
        segs.getOrNull(idx + 1)?.let { g.textC(shown(it.name), sideW / 2f, sy) }
        g.font = Ui.font(12f); g.color = Pal.MUTED
        val ty = cy + sideSize * 0.9f
        g.textC("קודם", w - sideW / 2f, ty)
        g.textC("הבא", sideW / 2f, ty)
    }
}
