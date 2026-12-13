package com.chordsheet.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.SystemClock
import android.view.View
import org.json.JSONObject
import java.io.File
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.max
import kotlin.math.min

class KaraokeResult(val lines: List<SheetLine>, val note: String?, val backing: File?)

/**
 * Karaoke: the engine you choose (none / on-device vocal separation) prepares the audio, the transcription engine writes
 * the words, and one sentence at a time is shown with the part being sung lit up according to the song's timing.
 */
class KaraokeActivity : SongActivity<KaraokeResult>() {
    override val screenTitle = "קריוקי"
    override val subtitle = "מילים שמוארות לפי השיר"
    override val hint = "בחר שיר ותראה את המילים מוארות בזמן שהזמר שר"
    override val kind = Library.KARAOKE
    override val engines = listOf(
        Engine("בלי הפרדה", "מתמלל ישירות מהשיר המלא ומשמיע אותו כמו שהוא. מהיר.", false),
        Engine("הפרדת קול (Spleeter)", "מפריד את הקול מהנגינה: מתמלל רק את הקול ומשמיע רק את המנגינה. איטי יותר, מילים מדויקות יותר.", true)
    )

    private lateinit var view: KaraokeView

    override fun createContent(): View {
        view = KaraokeView(this)
        return view
    }

    override fun process(uri: Uri, engine: Int, report: (String, Float) -> Unit): KaraokeResult {
        var note: String? = null
        var voice: FloatArray? = null
        var backing: File? = null
        if (engine == 1 && VocalSeparation.available(this)) {
            val stage = "מפריד את הקול מהנגינה..."
            try {
                report(stage, 0f)
                val vocals = VocalSeparation.separate(this, uri, uri.toString()) { report(stage, it * 0.5f) }
                try {
                    val accStage = "מכין את המנגינה בלי קול..."
                    report(accStage, 0.5f)
                    backing = VocalSeparation.accompaniment(this, uri, uri.toString(), vocals) { report(accStage, 0.5f + it * 0.1f) }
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
            AudioDecoder.decode(this, uri) { report(stage, it * 0.1f) }
        }
        val duration = samples.size / 16000.0

        report("מתמלל מילים...", lyricsStart)
        if (Settings.weak(this)) System.gc()
        val tr = LyricsTranscriber(this)
        val words = try {
            tr.transcribe(samples) { report("מתמלל מילים...", lyricsStart + it * (1f - lyricsStart)) }
        } finally {
            tr.release()
        }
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

    override fun playbackUri(uri: Uri, result: KaraokeResult): Uri = result.backing?.let { Uri.fromFile(it) } ?: uri

    override fun onTime(seconds: Double) = view.setTime(seconds)

    override fun onClear() = view.setLines(emptyList())

    override fun onDestroy() {
        VocalSeparation.cancel()
        super.onDestroy()
    }
}

private class KItem(val line: SheetLine, val tag: String?)

/**
 * Karaoke stage: the section tag (verse / chorus) on top, the sentence being sung big and centred with the sung part filled
 * word by word, the previous sentence faint above and the next one below. In an instrumental break it says so and counts down.
 */
class KaraokeView(ctx: Context) : View(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private val sp = ctx.resources.displayMetrics.scaledDensity
    private val white get() = Pal.TEXT
    private val big = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.RIGHT }
    private val small = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.RIGHT }
    private val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()
    private val aurora = Aurora()

    private var items: List<KItem> = emptyList()
    private var t = 0.0
    private var curKey = Int.MIN_VALUE
    private var changedAt = 0L

    fun setLines(l: List<SheetLine>) {
        var tag: String? = null
        val list = ArrayList<KItem>()
        for (line in l) {
            if (line.kind == SheetLine.SECTION) tag = line.words.firstOrNull()?.text
            else if (line.kind == SheetLine.LYRICS && line.words.isNotEmpty()) list.add(KItem(line, tag))
        }
        items = list
        t = 0.0
        curKey = Int.MIN_VALUE
        invalidate()
    }

    fun setTime(seconds: Double) {
        t = seconds
        invalidate()
    }

    private fun alpha(color: Int, a: Float) = Color.argb((Color.alpha(color) * a).toInt().coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

    private fun rows(line: SheetLine, p: Paint, maxW: Float): List<List<Int>> {
        val gap = p.textSize * 0.3f
        val out = ArrayList<MutableList<Int>>()
        var x = 0f
        for ((i, w) in line.words.withIndex()) {
            val ww = p.measureText(bidi(w.text))
            if (out.isEmpty() || (x + gap + ww > maxW && out.last().isNotEmpty())) {
                out.add(ArrayList())
                x = 0f
            }
            if (out.last().isNotEmpty()) x += gap
            x += ww
            out.last().add(i)
        }
        return out
    }

    private fun rowWidth(line: SheetLine, row: List<Int>, p: Paint): Float {
        var w = 0f
        for (i in row) w += p.measureText(bidi(line.words[i].text))
        return w + (row.size - 1).coerceAtLeast(0) * p.textSize * 0.3f
    }

    private fun heightOf(rows: List<List<Int>>, p: Paint) = rows.size * p.fontSpacing * 1.15f

    /** Draws the rows from [top]; returns the bottom. [lit] enables the per-word fill. */
    private fun drawLine(canvas: Canvas, line: SheetLine, p: Paint, rows: List<List<Int>>, top: Float, lit: Boolean, a: Float): Float {
        val rowH = p.fontSpacing * 1.15f
        val gap = p.textSize * 0.3f
        var y = top
        val dim = alpha(white, 0.78f * a)
        val faint = alpha(white, 0.4f * a)
        for (row in rows) {
            var x = (width + rowWidth(line, row, p)) / 2f
            val base = y - p.ascent()
            for (i in row) {
                val w = line.words[i]
                val shown = bidi(w.text)
                val ww = p.measureText(shown)
                val sung = lit && t >= w.start && t < w.end
                if (sung) { canvas.save(); canvas.scale(1.07f, 1.07f, x - ww / 2f, y + rowH / 2f) }   // the word being sung pops
                p.color = if (lit) dim else faint
                canvas.drawText(shown, x, base, p)
                if (lit) {
                    val frac = ((t - w.start) / (w.end - w.start).coerceAtLeast(0.05)).coerceIn(0.0, 1.0).toFloat()
                    if (frac > 0f) {
                        canvas.save()
                        canvas.clipRect(x - ww * frac, y - 4 * d, x + 2 * d, y + rowH + 4 * d)
                        p.color = alpha(Pal.AMBER, a)
                        p.setShadowLayer(12 * d, 0f, 0f, alpha(Pal.AMBER, 0.85f * a))
                        canvas.drawText(shown, x, base, p)
                        p.clearShadowLayer()
                        canvas.restore()
                    }
                }
                if (sung) canvas.restore()
                x -= ww + gap
            }
            y += rowH
        }
        return y
    }

    /** A small pill with the section name, centred; returns its height. */
    private fun drawTag(canvas: Canvas, text: String, top: Float, a: Float): Float {
        tagPaint.textSize = 13 * sp
        val w = tagPaint.measureText(bidi(text))
        val h = tagPaint.fontSpacing + 8 * d
        fill.color = alpha(Pal.AMBER_SOFT, a)
        box.set((width - w) / 2f - 14 * d, top, (width + w) / 2f + 14 * d, top + h)
        canvas.drawRoundRect(box, h / 2f, h / 2f, fill)
        tagPaint.color = alpha(Pal.AMBER, a)
        canvas.drawText(bidi(text), width / 2f, top + 4 * d - tagPaint.ascent(), tagPaint)
        return h
    }

    private fun tagBlock(): Float {
        tagPaint.textSize = 13 * sp
        return tagPaint.fontSpacing + 8 * d + 10 * d
    }

    /** Seven bouncing bars: the music is playing. */
    private fun drawEqualizer(canvas: Canvas, top: Float, a: Float) {
        val n = 7
        val bw = 5 * d
        val gap = 4 * d
        val now = SystemClock.uptimeMillis() / 1000.0
        var x = (width - (n * bw + (n - 1) * gap)) / 2f
        for (i in 0 until n) {
            val v = 0.35f + 0.65f * (0.5f + 0.5f * sin(now * (3.2 + i * 0.55) + i * 1.7)).toFloat()
            val h = 20 * d * v
            fill.color = alpha(Pal.AMBER, a * 0.9f)
            box.set(x, top + 20 * d - h, x + bw, top + 20 * d)
            canvas.drawRoundRect(box, bw / 2f, bw / 2f, fill)
            x += bw + gap
        }
    }

    private fun drawBar(canvas: Canvas, frac: Float, y: Float, w: Float, a: Float) {
        val left = (width - w) / 2f
        fill.color = alpha(Pal.RAISED, a)
        box.set(left, y, left + w, y + 4 * d)
        canvas.drawRoundRect(box, 2 * d, 2 * d, fill)
        fill.color = alpha(Pal.AMBER, a)
        box.set(left + w * (1f - frac), y, left + w, y + 4 * d)         // fills from the right (RTL)
        canvas.drawRoundRect(box, 2 * d, 2 * d, fill)
    }

    override fun onDraw(canvas: Canvas) {
        if (width == 0) return
        aurora.draw(canvas, width, height, SystemClock.uptimeMillis(), 1f)
        if (items.isEmpty()) return

        val last = items.indexOfLast { it.line.start <= t }
        var cur = -1
        var gapNext = -1
        var from = 0.0
        if (last >= 0 && t <= items[last].line.end + 0.8) cur = last
        else {
            val next = last + 1
            if (next < items.size) {
                from = if (last >= 0) items[last].line.end else 0.0
                val to = items[next].line.start
                if (last < 0) { if (to >= 1.0 && t < to - 0.05) gapNext = next else cur = next }   // opening: count down until the singing starts
                else if (to - from >= 2.5 && t < to - 0.7) gapNext = next else cur = next
            } else cur = last
        }
        if (cur < 0 && gapNext < 0) return

        val key = if (gapNext >= 0) -1000 - gapNext else cur
        val now = SystemClock.uptimeMillis()
        if (key != curKey) { curKey = key; changedAt = now }
        val age = min(1f, (now - changedAt) / 280f)
        val ease = 1f - (1f - age) * (1f - age)
        val o = age - 1f
        val slide = o * o * (2.4f * o + 1.4f) + 1f          // overshoots a little, then settles
        val a = 0.3f + 0.7f * ease

        val maxW = width - 32 * d
        big.textSize = (width / 8.5f).coerceIn(16 * sp, 38 * sp)
        small.textSize = big.textSize * 0.58f
        canvas.save()
        canvas.translate(0f, (1f - slide) * 22 * d)

        if (gapNext >= 0) {
            val nextItem = items[gapNext]
            val to = nextItem.line.start
            big.textSize = big.textSize * 0.9f
            big.color = alpha(Pal.AMBER, a)
            val intro = gapNext == 0
            val title = if (intro) "♪ פתיחה ♪" else "♪ מנגינה ♪"
            val nextRows = rows(nextItem.line, small, maxW)
            val total = big.fontSpacing + 36 * d + 24 * d + 26 * d + (if (intro) big.fontSpacing else 0f) + (if (nextItem.tag != null) tagBlock() else 0f) + heightOf(nextRows, small)
            var y = ((height - total) / 2f).coerceAtLeast(8 * d)
            canvas.drawText(title, width / 2f + big.measureText(title) / 2f, y - big.ascent(), big)
            y += big.fontSpacing + 10 * d
            drawEqualizer(canvas, y, a)
            y += 26 * d
            val frac = ((t - from) / (to - from).coerceAtLeast(0.1)).coerceIn(0.0, 1.0).toFloat()
            drawBar(canvas, 1f - frac, y, min(width * 0.5f, 220 * d), a)
            y += 24 * d
            small.color = alpha(Pal.MUTED, a)
            val secs = ceil(to - t).toInt().coerceAtLeast(1)
            if (intro) {
                val digit = secs.toString()
                big.color = alpha(Pal.TEXT, a)
                val within = ((to - t) - floor(to - t)).toFloat()      // 1 right after the digit changes
                val pop = 1f + 0.35f * within * within * within
                canvas.save()
                canvas.scale(pop, pop, width / 2f, y + big.fontSpacing / 2f)
                canvas.drawText(digit, width / 2f + big.measureText(digit) / 2f, y - big.ascent(), big)
                canvas.restore()
                y += big.fontSpacing + 16 * d
            } else {
                val count = "עוד $secs"
                canvas.drawText(count, width / 2f + small.measureText(count) / 2f, y - small.ascent(), small)
                y += small.fontSpacing + 22 * d
            }
            if (nextItem.tag != null) { drawTag(canvas, nextItem.tag, y, a); y += tagBlock() }
            drawLine(canvas, nextItem.line, small, nextRows, y, false, a)
            canvas.restore()
            return
        }

        val item = items[cur]
        val bigRows = rows(item.line, big, maxW)
        val prevItem = items.getOrNull(cur - 1)
        val nextItem = items.getOrNull(cur + 1)
        small.textSize = big.textSize * 0.58f
        val nextRows = if (nextItem != null) rows(nextItem.line, small, maxW) else emptyList()
        var prevRows = if (prevItem != null) rows(prevItem.line, small, maxW) else emptyList()
        val tagH = if (item.tag != null) tagBlock() else 0f
        val bigH = heightOf(bigRows, big)
        val nextH = heightOf(nextRows, small)
        val gapH = if (nextRows.isEmpty()) 0f else 30 * d
        var prevH = heightOf(prevRows, small) + 18 * d
        if (tagH + prevH + bigH + 16 * d + gapH + nextH > height) { prevRows = emptyList(); prevH = 0f }
        val total = tagH + prevH + bigH + 16 * d + gapH + nextH
        var y = ((height - total) / 2f).coerceAtLeast(8 * d)
        if (item.tag != null) { drawTag(canvas, item.tag, y, a); y += tagH }
        if (prevItem != null && prevRows.isNotEmpty()) y = drawLine(canvas, prevItem.line, small, prevRows, y, false, a * 0.7f) + 18 * d
        y = drawLine(canvas, item.line, big, bigRows, y, true, a)
        val lineFrac = ((t - item.line.start) / (item.line.end - item.line.start).coerceAtLeast(0.2)).coerceIn(0.0, 1.0).toFloat()
        drawBar(canvas, lineFrac, y + 6 * d, min(width * 0.35f, 140 * d), a)
        if (nextItem != null) drawLine(canvas, nextItem.line, small, nextRows, y + 16 * d + gapH, false, a)
        canvas.restore()
    }
}
