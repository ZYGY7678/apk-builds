package com.chordsheet.app

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.WindowManager

/** Common base: applies the theme, font size and effects settings, and rebuilds itself when they change. */
open class BaseActivity : Activity() {
    private var stamp = ""

    /** Screens that play a song keep the display on (if the setting allows). */
    protected open val wantsAwake: Boolean get() = false

    override fun attachBaseContext(base: Context) {
        val scale = Settings.fontScale(base)
        if (Build.VERSION.SDK_INT >= 17 && scale != 1f) {
            val cfg = Configuration(base.resources.configuration)
            cfg.fontScale = base.resources.configuration.fontScale * scale
            super.attachBaseContext(base.createConfigurationContext(cfg))
        } else {
            super.attachBaseContext(base)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        Pal.light = Settings.light(this)
        Fx.aurora = Settings.aurora(this)
        Fx.anim = Settings.anim(this)
        stamp = Settings.stamp(this)
        super.onCreate(savedInstanceState)
        if (wantsAwake && Settings.keepOn(this)) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun onResume() {
        super.onResume()
        if (stamp != Settings.stamp(this)) recreate()
    }
}
