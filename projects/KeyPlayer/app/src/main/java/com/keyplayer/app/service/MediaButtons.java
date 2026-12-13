package com.keyplayer.app.service;

import android.annotation.TargetApi;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;

import com.keyplayer.app.data.Prefs;

/**
 * שלב 15: כפתורי אוזניות / בלוטוס (media buttons).
 *  - API 21+: MediaSession פעיל כשיש תור (קולט את הכפתורים). API 19-20: registerMediaButtonEventReceiver.
 *  - לחיצה על כפתור האוזניות (HEADSETHOOK / PLAY_PAUSE): רגילה = נגן/עצור, כפולה = Prefs.hsDouble (ברירת מחדל הבא),
 *    משולשת = Prefs.hsTriple (ברירת מחדל קודם). "כמו לחיצה רגילה" = נגן/עצור.
 *  - הבא/קודם: Prefs.nextPrevMode: 0 דילוג, 1 קצרה מדלגת וארוכה מריצה (בצעד ההרצה), 2 תמיד הרצה.
 *    קדימה/אחורה (FAST_FORWARD/REWIND) תמיד מריצים בצעד ההרצה.
 *  - מניעת הפעלה אוטומטית (Prefs.noAutoplay): פקודת PLAY / נגן-עצור שמגיעה תוך 5 שניות מחיבור מכשיר, כשלא מנגנים, מתעלמת.
 * הכול בתהליכון הראשי (MediaSession.Callback רץ על ה-Handler של הראשי כברירת מחדל).
 */
public final class MediaButtons {
    private static MediaButtons instance;

    static synchronized void attach(PlaybackEngine engine, Context app) {
        if (instance == null) instance = new MediaButtons(engine, app);
    }

    /** מהמקלט של API 19-20. */
    static void deliver(Context c, KeyEvent ev) {
        PlaybackEngine.get(c);   // יוצר את המנוע (ואיתו את המופע) אם צריך
        MediaButtons m;
        synchronized (MediaButtons.class) {
            m = instance;
        }
        if (m != null) m.onKey(ev);
    }

    private static final int CLICK_GAP_MS = 450;
    private static final long AUTOPLAY_BLOCK_MS = 5000L;

    private final PlaybackEngine engine;
    private final Context app;
    private final Handler main = new Handler(Looper.getMainLooper());
    private Object session;
    private int clicks;
    private boolean longDone;

    private final Runnable fire = new Runnable() {
        @Override public void run() {
            int n = clicks;
            clicks = 0;
            if (n <= 1) engine.togglePlayPause();
            else if (n == 2) act(Prefs.hsDouble(app));
            else act(Prefs.hsTriple(app));
        }
    };

    private MediaButtons(PlaybackEngine engine, Context app) {
        this.engine = engine;
        this.app = app;
        if (Build.VERSION.SDK_INT >= 21) session = Sess.create(this, app);
        engine.addListener(new PlaybackEngine.Listener() {
            @Override public void onSongChanged(com.keyplayer.app.data.Song song) { sync(); }

            @Override public void onStateChanged(boolean playing) { sync(); }

            @Override public void onQueueChanged() { sync(); }
        });
        sync();
    }

    private void sync() {
        if (Build.VERSION.SDK_INT >= 21) {
            if (session != null) Sess.sync(session, engine);
        } else {
            try {
                AudioManager am = (AudioManager) app.getSystemService(Context.AUDIO_SERVICE);
                am.registerMediaButtonEventReceiver(new ComponentName(app, MediaButtonReceiver.class));
            } catch (RuntimeException ignored) {
            }
        }
    }

    private boolean autoplayBlocked() {
        return !engine.isPlaying() && Prefs.noAutoplay(app) && ConnectionWatcher.sinceConnectMs() < AUTOPLAY_BLOCK_MS;
    }

    private void act(int what) {
        if (what == 0) engine.next();
        else if (what == 1) engine.previous();
        else engine.togglePlayPause();
    }

    private void click() {
        if (autoplayBlocked()) return;
        boolean multi = Prefs.hsDouble(app) != 2 || Prefs.hsTriple(app) != 2;
        if (!multi) {
            engine.togglePlayPause();
            return;
        }
        clicks++;
        main.removeCallbacks(fire);
        if (clicks >= 3) fire.run();
        else main.postDelayed(fire, CLICK_GAP_MS);
    }

    private void nextPrev(KeyEvent ev, boolean forward) {
        int mode = Prefs.nextPrevMode(app);
        int action = ev.getAction();
        boolean repeat = ev.getRepeatCount() > 0 || ev.isLongPress();
        if (mode == 2) {
            if (action == KeyEvent.ACTION_DOWN) seek(forward);
            return;
        }
        if (mode == 1) {
            if (action == KeyEvent.ACTION_DOWN) {
                if (repeat) {
                    longDone = true;
                    seek(forward);
                } else {
                    longDone = false;
                }
            } else if (action == KeyEvent.ACTION_UP) {
                if (!longDone) skip(forward);
                longDone = false;
            }
            return;
        }
        if (action == KeyEvent.ACTION_DOWN && !repeat) skip(forward);
    }

    private void skip(boolean forward) {
        if (forward) engine.next();
        else engine.previous();
    }

    private void seek(boolean forward) {
        if (forward) engine.seekForwardStep();
        else engine.seekBackStep();
    }

    void onKey(KeyEvent ev) {
        if (ev == null) return;
        int code = ev.getKeyCode();
        int action = ev.getAction();
        boolean firstDown = action == KeyEvent.ACTION_DOWN && ev.getRepeatCount() == 0;
        switch (code) {
            case KeyEvent.KEYCODE_HEADSETHOOK:
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                if (firstDown) click();
                break;
            case KeyEvent.KEYCODE_MEDIA_PLAY:
                if (firstDown && !autoplayBlocked()) engine.play();
                break;
            case KeyEvent.KEYCODE_MEDIA_PAUSE:
            case KeyEvent.KEYCODE_MEDIA_STOP:
                if (firstDown) engine.pause();
                break;
            case KeyEvent.KEYCODE_MEDIA_NEXT:
                nextPrev(ev, true);
                break;
            case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
                nextPrev(ev, false);
                break;
            case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:
                if (action == KeyEvent.ACTION_DOWN) engine.seekForwardStep();
                break;
            case KeyEvent.KEYCODE_MEDIA_REWIND:
                if (action == KeyEvent.ACTION_DOWN) engine.seekBackStep();
                break;
            default:
                break;
        }
    }

    /** כל קוד ה-API 21+ כאן, כדי שלא ייטען ב-API 19-20. */
    @TargetApi(21)
    private static final class Sess {
        static Object create(final MediaButtons mb, Context app) {
            try {
                MediaSession s = new MediaSession(app, "KeyPlayer");
                s.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS | MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
                s.setCallback(new MediaSession.Callback() {
                    @Override public boolean onMediaButtonEvent(Intent i) {
                        KeyEvent ev = i == null ? null : (KeyEvent) i.getParcelableExtra(Intent.EXTRA_KEY_EVENT);
                        if (ev == null) return false;
                        mb.onKey(ev);
                        return true;
                    }

                    @Override public void onPlay() { mb.engine.play(); }

                    @Override public void onPause() { mb.engine.pause(); }

                    @Override public void onSkipToNext() { mb.engine.next(); }

                    @Override public void onSkipToPrevious() { mb.engine.previous(); }

                    @Override public void onFastForward() { mb.engine.seekForwardStep(); }

                    @Override public void onRewind() { mb.engine.seekBackStep(); }

                    @Override public void onStop() { mb.engine.pause(); }
                });
                return s;
            } catch (RuntimeException e) {
                return null;
            }
        }

        static void sync(Object o, PlaybackEngine e) {
            MediaSession s = (MediaSession) o;
            boolean has = e.queueSize() > 0;
            try {
                boolean playing = e.isPlaying();
                PlaybackState.Builder b = new PlaybackState.Builder();
                b.setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE
                        | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS
                        | PlaybackState.ACTION_FAST_FORWARD | PlaybackState.ACTION_REWIND | PlaybackState.ACTION_STOP);
                b.setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED,
                        e.position(), playing ? 1f : 0f);
                s.setPlaybackState(b.build());
                if (s.isActive() != has) s.setActive(has);
            } catch (RuntimeException ignored) {
            }
        }
    }
}