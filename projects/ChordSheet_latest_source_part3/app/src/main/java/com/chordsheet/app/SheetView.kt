package com.chordsheet.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.SystemClock
import android.view.View
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** "Stage at night" palette: aubergine surfaces, amber light on the chords. */
object Pal {
    /** Light theme switch (set by BaseActivity before any view is built). In light mode AMBER is the violet accent. */
    @Volatile var light = false
    val BG get() = if (light) Color.rgb(0xF6, 0xF4, 0xFF) else Color.rgb(0x17, 0x14, 0x2B)
    val SURFACE get() = if (light) Color.rgb(0xFF, 0xFF, 0xFF) else Color.rgb(0x22, 0x1E, 0x3D)
    val RAISED get() = if (light) Color.rgb(0xE8, 0xE4, 0xFA) else Color.rgb(0x30, 0x2A, 0x55)
    val TEXT get() = if (light) Color.rgb(0x1B, 0x17, 0x30) else Color.rgb(0xF4, 0xF2, 0xFF)
    val MUTED get() = if (light) Color.rgb(0x6B, 0x65, 0x90) else Color.rgb(0x9B, 0x95, 0xBF)
    val AMBER get() = if (light) Color.rgb(0x5B, 0x4B, 0xE1) else Color.rgb(0xFF, 0xC8, 0x57)
    val AMBER_SOFT get() = if (light) Color.argb(0x26, 0x5B, 0x4B, 0xE1) else Color.argb(0x26, 0xFF, 0xC8, 0x57)
}

class Cell(val line: Int, val word: Int, val text: String, val chord: String, val right: Float, val y: Float, val w: Float)

/** Right-to-left flow layout, shared by the screen and the PDF export. */
fun layoutSheet(lines: List<SheetLine>, width: Float, pad: Float, wp: Paint, cp: Paint): List<Cell> {
    val gap = wp.textSize * 0.6f
    val rowH = rowHeight(wp, cp)
    val out = ArrayList<Cell>()
    var y = pad
    for ((li, line) in lines.withIndex()) {
        if (line.kind == SheetLine.SECTION) y += wp.textSize * 0.5f
        var x = width - pad
        for ((wi, w) in line.words.withIndex()) {
            // chords are LTR text: reverse so the first one is on the right
            val chord = w.chords.asReversed().joinToString("  ")
            val shown = bidi(w.text)
            val cw = max(wp.measureText(shown), cp.measureText(chord))
            if (x - cw < pad && x != width - pad) { x = width - pad; y += rowH }
            out.add(Cell(li, wi, shown, chord, x, y, cw))
            x -= cw + gap
        }
        y += rowH + wp.textSize * 0.7f
    }
    return out
}

fun rowHeight(wp: Paint, cp: Paint) = cp.fontSpacing + wp.fontSpacing + wp.textSize * 0.2f

fun drawCell(canvas: Canvas, c: Cell, y: Float, wp: Paint, cp: Paint) {
    if (c.chord.isNotEmpty()) canvas.drawText(c.chord, c.right, y - cp.ascent(), cp)
    if (c.text.isNotEmpty()) canvas.drawText(c.text, c.right, y + cp.fontSpacing - wp.ascent(), wp)
}

fun wordPaint(size: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textSize = size; color = Color.rgb(0x1F, 0x23, 0x37); textAlign = Paint.Align.RIGHT
}

fun chordPaint(size: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textSize = size; color = Color.rgb(0x5B, 0x4B, 0xE1); typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.RIGHT
}

class SheetView(ctx: Context) : View(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private val sp = ctx.resources.displayMetrics.scaledDensity
    private val wp = wordPaint(21 * sp).apply { color = Pal.TEXT }
    private val cp = chordPaint(16 * sp).apply { color = Pal.AMBER }
    private val hi = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()
    private var lines: List<SheetLine> = emptyList()
    private var cells: List<Cell> = emptyList()
    private var curLine = -1
    private var curWord = -1
    private var changedAt = 0L
    private var slideTop = -1f
    private var slideBottom = -1f

    private var textScale = 1f

    fun zoom(step: Float) {
        textScale = (textScale + step).coerceIn(0.7f, 1.8f)
        wp.textSize = 21 * sp * textScale
        cp.textSize = 16 * sp * textScale
        requestLayout()
        invalidate()
    }

    fun setLines(l: List<SheetLine>) {
        lines = l; curLine = -1; curWord = -1; slideTop = -1f
        requestLayout(); invalidate()
    }

    /** Highlights position [t] (seconds). Returns the new line's top when the line changes, else -1. */
    fun setTime(t: Double): Int {
        var li = lines.indexOfLast { it.kind != SheetLine.SECTION && it.words.isNotEmpty() && it.start <= t }
        if (li >= 0 && t > lines[li].end + 1.5) li = -1
        val wi = if (li < 0) -1 else lines[li].words.indexOfLast { it.start <= t }
        if (li == curLine && wi == curWord) return -1
        val newLine = li != curLine
        if (newLine) changedAt = SystemClock.uptimeMillis()
        curLine = li; curWord = wi
        invalidate()
        return if (newLine) cells.firstOrNull { it.line == li }?.y?.toInt() ?: -1 else -1
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val w = MeasureSpec.getSize(widthSpec)
        cells = layoutSheet(lines, w.toFloat(), 16 * d, wp, cp)
        val h = cells.lastOrNull()?.let { ceil(it.y + rowHeight(wp, cp) + 80 * d).toInt() } ?: 0
        setMeasuredDimension(w, h)
    }

    override fun onDraw(canvas: Canvas) {
        val rowH = rowHeight(wp, cp)
        val instrNow = lines.getOrNull(curLine)?.kind == SheetLine.INSTR
        val active = if (instrNow) emptyList() else cells.filter { it.line == curLine }
        if (active.isNotEmpty()) {
            val a = min(1f, (SystemClock.uptimeMillis() - changedAt) / 300f)
            hi.color = Pal.RAISED
            hi.alpha = (255 * a).toInt()
            val tTop = active.first().y - 8 * d
            val tBottom = active.last().y + rowH + 6 * d
            // the highlight glides from line to line instead of jumping
            if (slideTop < 0f) { slideTop = tTop; slideBottom = tBottom }
            else {
                slideTop += (tTop - slideTop) * 0.3f
                slideBottom += (tBottom - slideBottom) * 0.3f
                if (abs(tTop - slideTop) > 0.5f || abs(tBottom - slideBottom) > 0.5f) postInvalidateOnAnimation()
                else { slideTop = tTop; slideBottom = tBottom }
            }
            val top = slideTop
            val bottom = slideBottom
            box.set(4 * d, top, width - 4 * d, bottom)
            canvas.drawRoundRect(box, 14 * d, 14 * d, hi)
            hi.color = Pal.AMBER
            box.set(width - 7 * d, top + 12 * d, width - 4 * d, bottom - 12 * d)
            canvas.drawRoundRect(box, 2 * d, 2 * d, hi)
            if (a < 1f) postInvalidateOnAnimation()
        }
        for (c in cells) {
            val kind = lines.getOrNull(c.line)?.kind ?: SheetLine.LYRICS
            if (kind == SheetLine.SECTION) { drawHeader(canvas, c); continue }
            val instr = kind == SheetLine.INSTR
            val now = c.line == curLine && c.word == curWord
            val passed = instr && c.line == curLine && c.word < curWord
            if (now && c.text.isNotEmpty()) {
                hi.color = Pal.AMBER_SOFT
                box.set(c.right - wp.measureText(c.text) - 5 * d, c.y + cp.fontSpacing, c.right + 5 * d, c.y + rowH)
                canvas.drawRoundRect(box, 8 * d, 8 * d, hi)
            }
            if (c.chord.isNotEmpty() && (!instr || now)) {
                hi.color = if (now) Pal.AMBER else Pal.AMBER_SOFT
                box.set(c.right - cp.measureText(c.chord) - 5 * d, c.y, c.right + 5 * d, c.y + cp.fontSpacing)
                canvas.drawRoundRect(box, 9 * d, 9 * d, hi)
            }
            cp.color = if (now) Pal.BG else if (passed) Pal.MUTED else Pal.AMBER
            drawCell(canvas, c, c.y, wp, cp)
        }
    }

    private val hp = chordPaint(15 * sp).apply { color = Pal.AMBER }

    /** Section name (verse / chorus / instrumental label) as a small pill. */
    private fun drawHeader(canvas: Canvas, c: Cell) {
        hp.textSize = cp.textSize * 0.95f
        val w = hp.measureText(c.text)
        val top = c.y + cp.fontSpacing * 0.9f
        hi.color = Pal.AMBER_SOFT
        box.set(c.right - w - 12 * d, top, c.right + 10 * d, top + hp.fontSpacing + 6 * d)
        canvas.drawRoundRect(box, 12 * d, 12 * d, hi)
        hp.color = Pal.AMBER
        canvas.drawText(c.text, c.right, top + 3 * d - hp.ascent(), hp)
    }
}

/** Animated equalizer + progress bar shown while a song is processed. */
class LoaderView(ctx: Context) : View(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val r = RectF()
    var progress = 0f

    override fun onDraw(canvas: Canvas) {
        val time = SystemClock.uptimeMillis() / 180.0
        val cx = width / 2f
        val cy = height / 2f
        val rad = 72 * d
        r.set(cx - rad, cy - rad, cx + rad, cy + rad)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 6 * d
        p.strokeCap = Paint.Cap.ROUND
        p.color = Pal.RAISED
        canvas.drawOval(r, p)
        p.color = Pal.AMBER
        canvas.drawArc(r, -90f, 360f * progress, false, p)
        p.strokeWidth = 7 * d
        for (i in 0 until 5) {
            val h = (14 + 40 * (0.5 + 0.5 * sin(time + i * 1.1))).toFloat() * d
            val x = cx + (i - 2) * 16 * d
            canvas.drawLine(x, cy - h / 2, x, cy + h / 2, p)
        }
        p.style = Paint.Style.FILL
        p.color = Pal.TEXT
        p.textSize = 18 * d
        p.textAlign = Paint.Align.CENTER
        canvas.drawText("${(progress * 100).toInt()}%", cx, cy + rad + 34 * d, p)
        postInvalidateOnAnimation()
    }
}
