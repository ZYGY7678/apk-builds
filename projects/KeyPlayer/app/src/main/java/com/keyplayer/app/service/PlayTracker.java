package com.keyplayer.app.service;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.keyplayer.app.data.Library;
import com.keyplayer.app.data.Prefs;
import com.keyplayer.app.data.Song;

/**
 * שלב 8: סופר השמעות. מתחבר למנוע פעם אחת (בבנייתו) ולכן ממשיך לעבוד גם כשהמסך סגור והשירות מנגן ברקע.
 *
 * השמעה נספרת כשהמשתמש האזין לשיר לפחות Prefs.playCountSec שניות (ברירת מחדל 30), ולא יותר מחצי ממשך השיר.
 * זמן האזנה = התקדמות אמיתית של המיקום בין שני טיקים (קפיצה/חיפוש גדולים לא נספרים, והשהיה לא מתקדמת).
 * כל התחלת שיר (גם חזרה על אותו שיר, גם "שיר אחד" בחזרה) היא מופע חדש שנספר פעם אחת.
 * הכתיבה למסד (play_log + song_stats) נעשית ב-Library.recordPlay בתהליכון רקע.
 * הטיקים רצים רק בזמן ניגון, כדי לא לצרוך סוללה.
 */
final class PlayTracker extends PlaybackEngine.Listener {
    private static final int TICK_MS = 1000;
    private static final int MAX_STEP_MS = 3000;   // התקדמות גדולה מזה = חיפוש, לא האזנה

    private final Context app;
    private final PlaybackEngine engine;
    private final Handler main = new Handler(Looper.getMainLooper());

    private long songId = -1;
    private int lastPos = -1;
    private long listenedMs;
    private boolean counted;

    private final Runnable tick = new Runnable() {
        @Override public void run() { onTick(); }
    };

    static void attach(PlaybackEngine engine, Context app) {
        engine.addListener(new PlayTracker(engine, app));
    }

    private PlayTracker(PlaybackEngine engine, Context app) {
        this.engine = engine;
        this.app = app;
    }

    @Override
    public void onSongChanged(Song song) {
        songId = song == null ? -1 : song.id;
        lastPos = -1;
        listenedMs = 0;
        counted = false;
        schedule();
    }

    @Override
    public void onStateChanged(boolean playing) {
        lastPos = -1;   // אחרי השהיה/המשך אין לחשב הפרש מהמיקום הישן
        if (playing) schedule();
        else main.removeCallbacks(tick);
    }

    private void schedule() {
        main.removeCallbacks(tick);
        if (songId >= 0 && !counted && engine.isPlaying()) main.postDelayed(tick, TICK_MS);
    }

    private void onTick() {
        if (songId < 0 || counted || !engine.isPlaying()) return;
        Song cur = engine.current();
        if (cur == null || cur.id != songId) return;   // onSongChanged יאפס ויתזמן מחדש

        int pos = engine.position();
        if (lastPos >= 0) {
            int d = pos - lastPos;
            if (d > 0 && d <= MAX_STEP_MS) listenedMs += d;
        }
        lastPos = pos;

        long need = Prefs.playCountSec(app) * 1000L;
        int dur = engine.duration();
        if (dur > 0) need = Math.min(need, Math.max(1000L, dur / 2));
        if (listenedMs >= need) {
            counted = true;
            Library.get(app).recordPlay(songId);
            return;
        }
        main.postDelayed(tick, TICK_MS);
    }
}