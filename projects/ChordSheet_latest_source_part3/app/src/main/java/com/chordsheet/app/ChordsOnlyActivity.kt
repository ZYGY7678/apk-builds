package com.chordsheet.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.SystemClock
import android.view.View
import org.json.JSONObject
import java.io.File
import kotlin.math.min

class ChordsResult(val segs: List<ChordSeg>, val note: String? = null)

/** Chords only: the chord engine runs, and the chord playing now is shown big, the previous one on the right, the next one on the left. */
class ChordsOnlyActivity : SongActivity<ChordsResult>() {
    override val screenTitle = "אקורדים בלבד"
    override val subtitle = "האקורד שמתנגן עכשיו, הקודם והבא"
    override val hint = "בחר שיר ותראה את האקורד שמתנגן כרגע בגדול"
    override val kind = Library.CHORDS
    override val engines = listOf(
        Engine("מהשיר המלא", "מזהה אקורדים ישירות מהשיר כמו שהוא. מהיר.", false),
        Engine("הפרדת קול (Spleeter)", "מסיר את הקול ומזהה אקורדים רק מהנגינה. איטי יותר, לרוב מדויק יותר בשירים עם שירה חזקה.", true)
    )

    private lateinit var view: ChordsLiveView

    override fun createContent(): View {
        view = ChordsLiveView(this)
        return view
    }

    override fun process(uri: Uri, engine: Int, report: (String, Float) -> Unit): ChordsResult {
        var audio: FloatArray? = null
        var note: String? = null
        if (engine == 1 && VocalSeparation.available(this)) {
            try {
                val sep = "מפריד את הקול מהנגינה..."
                report(sep, 0f)
                val vocals = VocalSeparation.separate(this, uri, uri.toString()) { report(sep, it * 0.6f) }
                val acc = "מכין את המנגינה בלי קול..."
                report(acc, 0.6f)
                val backing = VocalSeparation.accompaniment(this, uri, uri.toString(), vocals) { report(acc, 0.6f + it * 0.1f) }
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
            AudioDecoder.decode(this, uri) { report(decoding, it * 0.1f) }
        }
        val stage = "מזהה אקורדים..."
        report(stage, start)
        val raw = ChordDetector.detectSmart(this, samples) { report(stage, start + it * (1f - start)) }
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

class ChordsLiveView(ctx: Context) : View(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private val sp = ctx.resources.displayMetrics.scaledDensity
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
    private val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; color = Pal.MUTED }
    private val bar = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()
    private val aurora = Aurora()
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val side get() = Color.argb(0xC0, Color.red(Pal.TEXT), Color.green(Pal.TEXT), Color.blue(Pal.TEXT))

    private var segs: List<ChordSeg> = emptyList()

    /** Key shift in semitones: the chord names are transposed when drawn. */
    var tone = 0
        set(v) { if (v != field) { field = v; invalidate() } }

    private fun shownName(n: String) = if (tone == 0) n else ChordTools.convert(n, tone, 0)
    private var t = 0.0
    private var idx = -1
    private var changedAt = 0L

    fun setChords(l: List<ChordSeg>) {
        segs = l
        t = 0.0
        idx = -1
        invalidate()
    }

    fun setTime(seconds: Double) {
        t = seconds
        val i = segs.indexOfLast { it.start <= seconds }
        if (i != idx) {
            idx = i
            changedAt = SystemClock.uptimeMillis()
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        if (width == 0) return
        aurora.draw(canvas, width, height, SystemClock.uptimeMillis(), 0.85f)
        if (segs.isEmpty()) return
        val w = width.toFloat()
        val h = height.toFloat()
        val sideW = w * 0.22f
        val centerW = w - 2 * sideW
        val cx = w / 2f
        val cy = h / 2f

        // constant size so the chord does not jump around: fit the widest name ("Abm") into the middle
        paint.textSize = 100f
        val size = min(100f * centerW * 0.95f / paint.measureText("Abm"), h * 0.5f)
        val sideSize = size * 0.38f

        // current chord (with a small pop when it changes)
        val age = min(1f, (SystemClock.uptimeMillis() - changedAt) / 180f)
        val pop = 1f + 0.18f * (1f - age)
        paint.textSize = size
        paint.color = Pal.AMBER
        canvas.save()
        canvas.scale(pop, pop, cx, cy)
        canvas.drawText(if (idx >= 0) shownName(segs[idx].name) else "—", cx, cy - (paint.ascent() + paint.descent()) / 2f, paint)
        canvas.restore()
        if (age < 1f) postInvalidateOnAnimation()

        // a ring spreads out from the chord every time it changes
        val ringAge = (SystemClock.uptimeMillis() - changedAt) / 650f
        if (idx >= 0 && ringAge < 1f) {
            ring.strokeWidth = (1f + 3f * (1f - ringAge)) * d
            ring.color = Pal.AMBER
            ring.alpha = ((1f - ringAge) * 170).toInt()
            canvas.drawCircle(cx, cy, size * (0.45f + 0.85f * ringAge), ring)
            postInvalidateOnAnimation()
        }

        // time left in the current chord
        if (idx >= 0) {
            val start = segs[idx].start
            val end = if (idx + 1 < segs.size) segs[idx + 1].start else segs[idx].end
            val frac = ((t - start) / (end - start).coerceAtLeast(0.1)).coerceIn(0.0, 1.0).toFloat()
            val y = cy + size * 0.62f
            bar.color = Pal.RAISED
            box.set(cx - centerW / 2f, y, cx + centerW / 2f, y + 5 * d)
            canvas.drawRoundRect(box, 3 * d, 3 * d, bar)
            bar.color = Pal.AMBER
            box.set(cx - centerW / 2f, y, cx - centerW / 2f + centerW * frac, y + 5 * d)
            canvas.drawRoundRect(box, 3 * d, 3 * d, bar)
        }

        // previous on the right, next on the left
        paint.textSize = sideSize
        paint.color = side
        val sy = cy - (paint.ascent() + paint.descent()) / 2f
        segs.getOrNull(idx - 1)?.let { canvas.drawText(shownName(it.name), w - sideW / 2f, sy, paint) }
        segs.getOrNull(idx + 1)?.let { canvas.drawText(shownName(it.name), sideW / 2f, sy, paint) }
        tagPaint.textSize = 12 * sp
        val ty = cy + sideSize * 0.9f
        canvas.drawText("קודם", w - sideW / 2f, ty, tagPaint)
        canvas.drawText("הבא", sideW / 2f, ty, tagPaint)
    }
}
