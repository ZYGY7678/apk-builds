package com.keyplayer.app.service;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.keyplayer.app.data.Prefs;

/**
 * שלב 15: סגירה אוטומטית אחרי זמן ללא מוזיקה (Prefs.autoCloseMin, 0 = כבוי).
 * הטיימר מתחיל כשהמנוע לא מנגן (גם מפתיחת האפליקציה) ונעצר כשמתחילים לנגן. בסיומו: אם האפליקציה גלויה
 * בודקים שוב בעוד דקה (לא סוגרים מול המשתמש); אחרת המנוע נסגר (שמירה, שחרור, עצירת שירות) וה-Activity
 * נסגר דרך closeHook.
 */
public final class IdleCloser extends PlaybackEngine.Listener {
    /** MainActivity מעדכן ב-onStart/onStop. */
    public static volatile boolean appVisible;
    /** נקרא (בתהליכון הראשי) אחרי סגירת המנוע, כדי לסגור את ה-Activity. */
    public static volatile Runnable closeHook;

    private static IdleCloser instance;

    static synchronized void attach(PlaybackEngine engine, Context app) {
        if (instance != null) return;
        instance = new IdleCloser(engine, app);
        engine.addListener(instance);
        instance.schedule();
    }

    /** נקרא אחרי שינוי ההגדרה. */
    public static synchronized void refresh() {
        if (instance != null) instance.schedule();
    }

    private final PlaybackEngine engine;
    private final Context app;
    private final Handler main = new Handler(Looper.getMainLooper());

    private final Runnable fire = new Runnable() {
        @Override public void run() {
            if (engine.isPlaying() || Prefs.autoCloseMin(app) <= 0) return;
            if (appVisible) {
                main.postDelayed(this, 60000L);
                return;
            }
            Runnable hook = closeHook;
            engine.shutdown();
            if (hook != null) hook.run();
        }
    };

    private IdleCloser(PlaybackEngine engine, Context app) {
        this.engine = engine;
        this.app = app;
    }

    private void schedule() {
        main.removeCallbacks(fire);
        int m = Prefs.autoCloseMin(app);
        if (m <= 0 || engine.isPlaying()) return;
        main.postDelayed(fire, m * 60000L);
    }

    @Override
    public void onStateChanged(boolean playing) {
        schedule();
    }
}