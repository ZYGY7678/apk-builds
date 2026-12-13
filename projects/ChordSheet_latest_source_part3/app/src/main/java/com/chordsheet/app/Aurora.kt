package com.chordsheet.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.SystemClock
import android.view.View
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** Three soft colour blobs drifting slowly behind a screen. Cheap: the gradients are cached and moved with the canvas. */
class Aurora {
    private val colors = intArrayOf(
        Color.argb(0x4A, 0x8B, 0x5C, 0xF6),
        Color.argb(0x36, 0xF4, 0x72, 0xB6),
        Color.argb(0x30, 0xFF, 0xC8, 0x57)
    )
    private val paints = Array(3) { Paint(Paint.ANTI_ALIAS_FLAG) }
    private var w = 0
    private var h = 0
    private var radius = 0f

    fun draw(canvas: Canvas, width: Int, height: Int, timeMs: Long, strength: Float = 1f) {
        if (!Fx.aurora || width == 0 || height == 0) return
        if (width != w || height != h) {
            w = width
            h = height
            radius = max(width, height) * 0.6f
            for (i in 0..2) paints[i].shader = RadialGradient(0f, 0f, radius, colors[i], Color.TRANSPARENT, Shader.TileMode.CLAMP)
        }
        val t = timeMs / 1000.0
        for (i in 0..2) {
            val x = width * (0.5 + 0.4 * sin(t * (0.21 + 0.07 * i) + i * 2.1)).toFloat()
            val y = height * (0.5 + 0.36 * cos(t * (0.17 + 0.05 * i) + i * 1.3)).toFloat()
            paints[i].alpha = (255 * strength).toInt().coerceIn(0, 255)
            canvas.save()
            canvas.translate(x, y)
            canvas.drawCircle(0f, 0f, radius, paints[i])
            canvas.restore()
        }
    }
}

/** Full-size animated aurora (about 30 frames a second while on screen). */
class AuroraView(ctx: Context) : View(ctx) {
    private val aurora = Aurora()
    private var running = false
    private val tick = Runnable { invalidate() }

    override fun onDraw(canvas: Canvas) {
        aurora.draw(canvas, width, height, SystemClock.uptimeMillis())
        if (running && Fx.aurora) postDelayed(tick, 33)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        running = true
        invalidate()
    }

    override fun onDetachedFromWindow() {
        running = false
        removeCallbacks(tick)
        super.onDetachedFromWindow()
    }
}
