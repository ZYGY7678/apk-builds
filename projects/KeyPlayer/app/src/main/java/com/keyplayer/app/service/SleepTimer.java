package com.keyplayer.app.service;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import com.keyplayer.app.data.Prefs;
import com.keyplayer.app.data.Song;

import java.util.concurrent.CopyOnWriteArrayList;

/**
 * שלב 13: טיימר שינה. בסיומו משהה את ההשמעה (עם הדעיכה של pause()).
 * אם \"סיים את השיר הנוכחי\" פעיל, בסיום הזמן ממתינים לסוף השיר ואז משהים.
 * חי כל עוד התהליך חי (בזמן ניגון השירות הקדמי מחזיק אותו). כל הקריאות בתהליכון הראשי.
 */
public final class SleepTimer {
    public interface Listener {
        /** פעם בשנייה כשהטיימר רץ. */
        void onTick();

        /** הטיימר הסתיים או בוטל. message = null כשבוטל. */
        void onStopped(String message);
    }

    private static SleepTimer instance;

    public static synchronized SleepTimer get(Context c) {
        if (instance == null) instance = new SleepTimer(c.getApplicationContext());
        return instance;
    }

    private final Context app;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final CopyOnWriteArrayList<Listener> listeners = new CopyOnWriteArrayList<Listener>();
    private boolean active;
    private boolean waitingEnd;
    private boolean finishSong;
    private long deadline;

    private final PlaybackEngine.Listener engineL = new PlaybackEngine.Listener() {
        @Override public void onSongChanged(Song song) {
            if (active && waitingEnd) finish();
        }
    };

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!active) return;
            if (!waitingEnd) {
                long rem = deadline - SystemClock.elapsedRealtime();
                if (rem <= 0) {
                    if (finishSong && engine().isPlaying() && engine().queueSize() > 0) {
                        waitingEnd = true;
                    } else {
                        finish();
                        return;
                    }
                }
            }
            if (waitingEnd) {
                PlaybackEngine e = engine();
                int left = e.duration() - e.position();
                if (!e.isPlaying() || left <= 1200) {
                    finish();
                    return;
                }
            }
            fireTick();
            main.postDelayed(this, waitingEnd ? 400 : 1000);
        }
    };

    private SleepTimer(Context app) {
        this.app = app;
    }

    private PlaybackEngine engine() {
        return PlaybackEngine.get(app);
    }

    public void addListener(Listener l) {
        if (!listeners.contains(l)) listeners.add(l);
    }

    public void removeListener(Listener l) {
        listeners.remove(l);
    }

    public boolean isActive() { return active; }

    /** הזמן הנקבע נגמר ומחכים לסוף השיר. */
    public boolean isWaitingEnd() { return active && waitingEnd; }

    public long remainingMs() {
        if (!active) return 0;
        return waitingEnd ? 0 : Math.max(0, deadline - SystemClock.elapsedRealtime());
    }

    public void start(int minutes, boolean finishCurrentSong) {
        cancelQuiet();
        if (minutes < 1) minutes = 1;
        Prefs.setSleepMinutes(app, minutes);
        Prefs.setSleepFinishSong(app, finishCurrentSong);
        finishSong = finishCurrentSong;
        deadline = SystemClock.elapsedRealtime() + minutes * 60000L;
        active = true;
        waitingEnd = false;
        engine().addListener(engineL);
        main.removeCallbacks(tick);
        main.post(tick);
    }

    public void addMinutes(int minutes) {
        if (!active) return;
        if (waitingEnd) {
            waitingEnd = false;
            deadline = SystemClock.elapsedRealtime();
        }
        deadline += minutes * 60000L;
        fireTick();
    }

    public void cancel() {
        boolean was = active;
        cancelQuiet();
        if (was) fireStopped(null);
    }

    private void cancelQuiet() {
        active = false;
        waitingEnd = false;
        main.removeCallbacks(tick);
        engine().removeListener(engineL);
    }

    private void finish() {
        cancelQuiet();
        PlaybackEngine e = engine();
        if (e.isPlaying()) e.pause();
        fireStopped("טיימר השינה הסתיים");
    }

    private void fireTick() {
        for (Listener l : listeners) l.onTick();
    }

    private void fireStopped(String message) {
        for (Listener l : listeners) l.onStopped(message);
    }
}