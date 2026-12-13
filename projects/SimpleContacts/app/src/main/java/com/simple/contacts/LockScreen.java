package com.simple.contacts;

import android.app.Activity;
import android.view.Window;
import android.view.WindowManager;

/** Makes the in-call screen appear above the lock screen and wake the display. */
final class LockScreen {
    private LockScreen() {
    }

    static void prepare(Activity a) {
        try {
            Window w = a.getWindow();
            w.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
                | WindowManager.LayoutParams.FLAG_ALLOW_LOCK_WHILE_SCREEN_ON);
        } catch (Throwable ignored) {
        }
        // Android 8.1+ preferred API (the window flags above are deprecated there).
        try {
            Activity.class.getMethod("setShowWhenLocked", boolean.class).invoke(a, Boolean.TRUE);
        } catch (Throwable ignored) {
        }
        try {
            Activity.class.getMethod("setTurnScreenOn", boolean.class).invoke(a, Boolean.TRUE);
        } catch (Throwable ignored) {
        }
    }
}