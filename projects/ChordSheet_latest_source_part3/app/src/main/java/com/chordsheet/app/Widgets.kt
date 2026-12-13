package com.chordsheet.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/** A row of mutually exclusive options. */
class Segmented(ctx: Context, options: Array<String>, initial: Int, onPick: (Int) -> Unit) : LinearLayout(ctx) {
    private val d = ctx.resources.displayMetrics.density
    var selected = initial
        set(v) { field = v; paintItems() }

    private val items: List<TextView> = options.mapIndexed { i, label ->
        TextView(ctx).apply {
            text = label
            textSize = 13f
            gravity = Gravity.CENTER
            setPadding(0, (9 * d).toInt(), 0, (9 * d).toInt())
            setOnClickListener { selected = i; onPick(i) }
        }
    }

    init {
        background = pill(Pal.BG)
        val p = (3 * d).toInt()
        setPadding(p, p, p, p)
        items.forEach { addView(it, LinearLayout.LayoutParams(0, -2, 1f)) }
        paintItems()
    }

    private fun pill(color: Int) = GradientDrawable().apply { setColor(color); cornerRadius = 20 * d }

    private fun paintItems() = items.forEachIndexed { i, t ->
        t.background = if (i == selected) pill(Pal.AMBER) else null
        t.setTextColor(if (i == selected) Pal.BG else Pal.MUTED)
    }
}

/** Round play / pause button with drawn icons (no emoji fonts). */
class PlayButton(ctx: Context) : View(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val r = RectF()
    var playing = false
        set(v) { if (v != field) { field = v; invalidate() } }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val s = (56 * d).toInt()
        setMeasuredDimension(s, s)
    }

    override fun onDraw(canvas: Canvas) {
        val c = width / 2f
        val base = c * 0.84f
        if (playing) {
            // a soft ring that expands and fades while the song plays
            val ph = (SystemClock.uptimeMillis() % 1600L) / 1600f
            p.color = Pal.AMBER
            p.alpha = ((1f - ph) * 110).toInt()
            canvas.drawCircle(c, c, base + (c - base) * ph, p)
            postInvalidateOnAnimation()
        }
        p.color = Pal.AMBER
        canvas.drawCircle(c, c, base, p)
        p.color = Pal.BG
        if (playing) {
            for (x in floatArrayOf(-9f, 3f)) {
                r.set(c + x * d, c - 10 * d, c + (x + 6) * d, c + 10 * d)
                canvas.drawRoundRect(r, 2 * d, 2 * d, p)
            }
        } else {
            path.reset()
            path.moveTo(c - 6 * d, c - 11 * d)
            path.lineTo(c + 12 * d, c)
            path.lineTo(c - 6 * d, c + 11 * d)
            path.close()
            canvas.drawPath(path, p)
        }
    }
}

/** Round-square badge with a drawn icon: 0 chord sheet, 1 karaoke (microphone), 2 chords only, 3 library, 4 about, 5 settings. */
class IconView(ctx: Context, private val kind: Int, private val tint: Int) : View(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val r = RectF()

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val s = (52 * d).toInt()
        setMeasuredDimension(s, s)
    }

    override fun onDraw(canvas: Canvas) {
        val s = width.toFloat()
        p.style = Paint.Style.FILL
        p.color = Color.argb(0x2E, Color.red(tint), Color.green(tint), Color.blue(tint))
        r.set(0f, 0f, s, s)
        canvas.drawRoundRect(r, 16 * d, 16 * d, p)
        p.color = tint
        p.strokeWidth = 2.5f * d
        p.strokeCap = Paint.Cap.ROUND
        when (kind) {
            0 -> {
                val widths = floatArrayOf(0.5f, 0.36f, 0.44f)
                for (i in 0..2) {
                    val y = s * (0.27f + 0.18f * i)
                    r.set(s * 0.78f - s * widths[i], y, s * 0.78f, y + 4 * d)
                    canvas.drawRoundRect(r, 2 * d, 2 * d, p)
                }
            }
            1 -> {
                r.set(s * 0.39f, s * 0.16f, s * 0.61f, s * 0.5f)
                canvas.drawRoundRect(r, 8 * d, 8 * d, p)
                p.style = Paint.Style.STROKE
                r.set(s * 0.29f, s * 0.3f, s * 0.71f, s * 0.64f)
                canvas.drawArc(r, 0f, 180f, false, p)
                canvas.drawLine(s * 0.5f, s * 0.64f, s * 0.5f, s * 0.79f, p)
                canvas.drawLine(s * 0.38f, s * 0.79f, s * 0.62f, s * 0.79f, p)
            }
            2 -> {
                p.style = Paint.Style.STROKE
                p.strokeWidth = 2f * d
                for (i in 0..3) canvas.drawLine(s * (0.28f + 0.147f * i), s * 0.24f, s * (0.28f + 0.147f * i), s * 0.76f, p)
                for (i in 0..3) canvas.drawLine(s * 0.28f, s * (0.24f + 0.173f * i), s * 0.72f, s * (0.24f + 0.173f * i), p)
                p.style = Paint.Style.FILL
                canvas.drawCircle(s * 0.428f, s * 0.41f, 4 * d, p)
                canvas.drawCircle(s * 0.575f, s * 0.585f, 4 * d, p)
            }
            3 -> {
                for (i in 0..2) {
                    p.alpha = 255 - i * 70
                    val y = s * (0.24f + 0.19f * i)
                    r.set(s * 0.24f, y, s * 0.76f, y + s * 0.14f)
                    canvas.drawRoundRect(r, 5 * d, 5 * d, p)
                }
            }
            5 -> {
                // settings: three sliders
                val ys = floatArrayOf(0.30f, 0.50f, 0.70f)
                val ks = floatArrayOf(0.62f, 0.38f, 0.56f)
                for (i in 0..2) {
                    p.style = Paint.Style.STROKE
                    canvas.drawLine(s * 0.24f, s * ys[i], s * 0.76f, s * ys[i], p)
                    p.style = Paint.Style.FILL
                    canvas.drawCircle(s * ks[i], s * ys[i], 4.5f * d, p)
                }
            }
            else -> {
                p.style = Paint.Style.STROKE
                canvas.drawCircle(s / 2f, s / 2f, s * 0.26f, p)
                p.style = Paint.Style.FILL
                canvas.drawCircle(s / 2f, s * 0.38f, 2.2f * d, p)
                r.set(s / 2f - 1.3f * d, s * 0.47f, s / 2f + 1.3f * d, s * 0.64f)
                canvas.drawRoundRect(r, 1.3f * d, 1.3f * d, p)
            }
        }
    }
}
