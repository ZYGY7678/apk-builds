package com.chordsheet.app

import android.content.Context

/** App settings (SharedPreferences "settings"). Read anywhere with a Context. */
object Settings {
    val FONT_SCALES = floatArrayOf(0.85f, 1f, 1.2f, 1.45f, 1.75f)
    val FONT_NAMES = arrayOf("קטן", "רגיל", "גדול", "גדול מאוד", "ענק")
    val SHIFTS = doubleArrayOf(-1.0, -0.75, -0.5, -0.25, 0.0, 0.25)
    const val DEFAULT_SHIFT_IDX = 2

    private fun p(ctx: Context) = ctx.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun bool(ctx: Context, key: String, def: Boolean) = p(ctx).getBoolean(key, def)
    fun setBool(ctx: Context, key: String, v: Boolean) = p(ctx).edit().putBoolean(key, v).apply()
    fun int(ctx: Context, key: String, def: Int) = p(ctx).getInt(key, def)
    fun setInt(ctx: Context, key: String, v: Int) = p(ctx).edit().putInt(key, v).apply()
    fun reset(ctx: Context) = p(ctx).edit().clear().apply()

    /** Weak / old phone: lighter transcription, no vocal separation, no animations. */
    fun weak(ctx: Context) = bool(ctx, "weak", false)
    fun light(ctx: Context) = bool(ctx, "light", false)
    fun fontIdx(ctx: Context) = int(ctx, "fontIdx", 1).coerceIn(0, FONT_SCALES.size - 1)
    fun fontScale(ctx: Context) = FONT_SCALES[fontIdx(ctx)]
    fun anim(ctx: Context) = !weak(ctx) && bool(ctx, "anim", true)
    fun aurora(ctx: Context) = !weak(ctx) && bool(ctx, "aurora", true)
    fun keepOn(ctx: Context) = bool(ctx, "keepOn", true)
    fun autoSave(ctx: Context) = bool(ctx, "autoSave", true)

    /** 0 = ask every time, 1 = fast, 2 = accurate. */
    fun defMode(ctx: Context) = int(ctx, "defMode", 0).coerceIn(0, 2)

    /** Key (tone) changes also move the song itself, not only the chord names (needs Android 6+). */
    fun toneAudio(ctx: Context) = bool(ctx, "toneAudio", true)

    fun shiftIdx(ctx: Context) = int(ctx, "shiftIdx", DEFAULT_SHIFT_IDX).coerceIn(0, SHIFTS.size - 1)
    fun shift(ctx: Context) = SHIFTS[shiftIdx(ctx)]

    /** Changes whenever something that needs the screens to be rebuilt changes. */
    fun stamp(ctx: Context) = "${light(ctx)}|${fontIdx(ctx)}|${anim(ctx)}|${aurora(ctx)}"
}

/** Effects switches read from the drawing code (set by [BaseActivity]). */
object Fx {
    @Volatile var aurora = true
    @Volatile var anim = true
}
