package com.keyplayer.app.service;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;

import com.keyplayer.app.data.Library;
import com.keyplayer.app.data.Prefs;
import com.keyplayer.app.data.Song;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * מנוע ההשמעה (שלב 3). אובייקט יחיד בתהליך (PlaybackEngine.get), כל הקריאות והקריאות-חוזרות בתהליכון הראשי.
 * PlaybackService רק מחזיק את התהליך בחיים (שירות קדמי + התראה) לפי מצב המנוע.
 *
 * מה יש כאן:
 *  - תור: original (הסדר שהמשתמש בנה) ו-active (סדר ההשמעה בפועל; שונה כשהערבוב פעיל), index בתוך active.
 *  - חזרה (כבוי / הכל / שיר אחד) וערבוב. הבא/קודם ידניים עוטפים בסוף התור.
 *  - השמעה רציפה (gapless): שחקן שני נטען מראש ומחובר ב-setNextMediaPlayer. אם החיבור לא הצליח במכשיר, יש נפילה
 *    רכה להתחלה רגילה של השיר הבא.
 *  - מיקוד שמע: אובדן קבוע = השהיה, זמני = השהיה והמשך כשחוזר, "הנמכה" = עוצמה נמוכה.
 *  - עלייה והנמכה הדרגתית של עוצמה בהשהיה/המשך (Prefs.fadeMs). בדילוג בין שירים אין פייד.
 *  - ניתוק אוזניות (BECOMING_NOISY) משהה.
 *  - זכירת תור, שיר ומיקום (Prefs.pq_*), שחזור ב-restore(). המיקום נשמר כל 5 שניות בזמן ניגון.
 *  - שיר שלא ניתן לנגן (קובץ חסר, כרטיס שנשלף, שגיאת פענוח): הודעה, ודילוג לבא. אם כל התור כושל, עוצרים.
 *
 * "isPlaying" = כוונת המשתמש (מנגן או עומד להתחיל), לא מצב השחקן הפנימי.
 * הערה לשלבים הבאים: ספירת השמעות והיסטוריה (שלב 8) מתחברות ל-Listener.onSongChanged; בורר תורים (שלב 10)
 * מרחיב את מבנה התור כאן; כפתורי התראה (שלב 16) קוראים לאותן פעולות ציבוריות.
 */
public final class PlaybackEngine {

    public static final int REPEAT_OFF = 0, REPEAT_ALL = 1, REPEAT_ONE = 2;

    /** מחלקה (לא ממשק) כדי שמאזין יוכל לדרוס רק מה שמעניין אותו. */
    public static abstract class Listener {
        /** השיר הנוכחי השתנה (גם null כשהתור התרוקן). */
        public void onSongChanged(Song song) {}

        /** מנגן/מושהה השתנה (או שהשחקן סיים להיטען). */
        public void onStateChanged(boolean playing) {}

        /** תוכן התור או הסדר שלו השתנו. */
        public void onQueueChanged() {}

        /** ערבוב או חזרה השתנו. */
        public void onModeChanged() {}

        /** הודעת שגיאה קצרה להצגה למשתמש. */
        public void onError(String message) {}
    }

    private static PlaybackEngine instance;

    public static synchronized PlaybackEngine get(Context c) {
        if (instance == null) instance = new PlaybackEngine(c.getApplicationContext());
        return instance;
    }

    private static final int BACK_RESTART_MS = 3000;     // "קודם" אחרי יותר מזה = חזרה להתחלת השיר
    private static final float DUCK_VOLUME = 0.2f;
    private static final int SAVE_EVERY_MS = 5000;

    private final Context app;
    private final AudioManager am;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Random rnd = new Random();
    private final CopyOnWriteArrayList<Listener> listeners = new CopyOnWriteArrayList<Listener>();

    // תור
    private ArrayList<Song> original = new ArrayList<Song>();
    private ArrayList<Song> active = new ArrayList<Song>();
    private int index = -1;
    private boolean shuffle;
    private int repeat;

    // שחקנים
    private MediaPlayer cur, next;
    private boolean curReady, nextReady, linked;
    private int nextIndex = -1;
    private int pendingSeekMs;            // מיקום לאחר טעינה (שחזור / דילוג כשעוד אין שחקן)
    private boolean prepFadeIn;

    // מצב
    private boolean userPlaying;
    private boolean focusPaused;
    private boolean ducked;
    private boolean hasFocus;
    private float gain = 1f;
    private int failStreak;
    private boolean restored;

    // פייד
    private float fadeFrom, fadeTarget;
    private long fadeStart;
    private int fadeDur;
    private Runnable fadeDone;

    private boolean noisyRegistered;

    private PlaybackEngine(Context app) {
        this.app = app;
        this.am = (AudioManager) app.getSystemService(Context.AUDIO_SERVICE);
        this.shuffle = Prefs.shuffle(app);
        this.repeat = Prefs.repeatMode(app);
    }

    public void addListener(Listener l) {
        if (!listeners.contains(l)) listeners.add(l);
    }

    public void removeListener(Listener l) {
        listeners.remove(l);
    }

    // ================================================================ מצב לקריאה

    public boolean isPlaying() { return userPlaying; }

    public Song current() {
        return index >= 0 && index < active.size() ? active.get(index) : null;
    }

    public int queueSize() { return active.size(); }

    /** האינדקס של השיר הנוכחי בסדר ההשמעה (מ-0), או -1. */
    public int queueIndex() { return index; }

    public Song songAt(int i) { return i >= 0 && i < active.size() ? active.get(i) : null; }

    /** העתק של סדר ההשמעה הנוכחי. */
    public List<Song> queueSnapshot() { return new ArrayList<Song>(active); }

    public long queueDurationMs() {
        long t = 0;
        for (Song s : active) t += s.durationMs;
        return t;
    }

    public boolean isShuffle() { return shuffle; }

    public int repeatMode() { return repeat; }

    /** המנוע לא מחזיק שחקן (אחרי סוף תור, עצירה או לפני הניגון הראשון): אין סיבה להחזיק שירות. */
    public boolean isIdle() { return cur == null; }

    public int position() {
        if (cur != null && curReady) {
            try {
                return cur.getCurrentPosition();
            } catch (IllegalStateException ignored) {
            }
        }
        return pendingSeekMs;
    }

    public int duration() {
        if (cur != null && curReady) {
            try {
                int d = cur.getDuration();
                if (d > 0) return d;
            } catch (IllegalStateException ignored) {
            }
        }
        Song s = current();
        return s == null ? 0 : s.durationMs;
    }

    public int volumeIndex() { return am.getStreamVolume(AudioManager.STREAM_MUSIC); }

    public int volumeMax() { return am.getStreamMaxVolume(AudioManager.STREAM_MUSIC); }

    // ================================================================ בניית תור

    /**
     * מחליף את התור ומתחיל לנגן מהשיר startIndex של הרשימה (כפי שהמשתמש רואה אותה).
     * כשהערבוב פעיל, שיר ההתחלה מנוגן ראשון והשאר בסדר אקראי.
     */
    public void playSongs(List<Song> songs, int startIndex) {
        setQueue(songs, startIndex, true);
    }

    /** מדליק ערבוב ומנגן את הרשימה מנקודה אקראית. */
    public void playShuffled(List<Song> songs) {
        if (songs == null || songs.isEmpty()) return;
        shuffle = true;
        Prefs.setShuffle(app, true);
        fireMode();
        setQueue(songs, rnd.nextInt(songs.size()), true);
    }

    /** מחליף תור בלי להתחיל לנגן. */
    public void setQueue(List<Song> songs, int startIndex, boolean startPlaying) {
        releaseAll();
        original = new ArrayList<Song>(songs);
        if (original.isEmpty()) {
            active = new ArrayList<Song>();
            index = -1;
            pendingSeekMs = 0;
            userPlaying = false;
            persistQueue();
            fireQueue();
            fireSong();
            fireState();
            return;
        }
        int start = Math.max(0, Math.min(startIndex, original.size() - 1));
        rebuildActive(original.get(start), start);
        pendingSeekMs = 0;
        failStreak = 0;
        userPlaying = startPlaying;
        focusPaused = false;
        persistQueue();
        fireQueue();
        fireSong();
        if (startPlaying) startCurrent(false);
        fireState();
    }

    /** מוסיף לסוף התור. */
    public void addToEnd(List<Song> songs) {
        if (songs == null || songs.isEmpty()) return;
        boolean wasEmpty = active.isEmpty();
        original.addAll(songs);
        active.addAll(songs);
        if (wasEmpty) {
            index = 0;
            pendingSeekMs = 0;
            fireSong();
        }
        afterQueueEdit();
    }

    /** מוסיף מיד אחרי השיר הנוכחי ("נגן אחרי הנוכחי"). */
    public void playNext(List<Song> songs) {
        if (songs == null || songs.isEmpty()) return;
        if (active.isEmpty()) {
            addToEnd(songs);
            return;
        }
        Song c = current();
        int at = Math.min(index + 1, active.size());
        active.addAll(at, songs);
        int oat = c == null ? original.size() : original.indexOf(c) + 1;
        if (oat <= 0) oat = original.size();
        original.addAll(Math.min(oat, original.size()), songs);
        afterQueueEdit();
    }

    private void afterQueueEdit() {
        // השיר הבא אולי השתנה: טוענים מחדש
        releaseNext();
        prepareNext();
        persistQueue();
        fireQueue();
    }

    private void rebuildActive(Song keep, int keepOriginalIndex) {
        if (!shuffle) {
            active = new ArrayList<Song>(original);
            index = keepOriginalIndex;
        } else {
            ArrayList<Song> rest = new ArrayList<Song>(original);
            rest.remove(keepOriginalIndex);
            Collections.shuffle(rest, rnd);
            active = new ArrayList<Song>(rest.size() + 1);
            active.add(keep);
            active.addAll(rest);
            index = 0;
        }
    }

    // ================================================================ שליטה בניגון

    public void play() {
        if (active.isEmpty()) {
            fireError("אין שיר בתור");
            return;
        }
        userPlaying = true;
        focusPaused = false;
        if (cur == null) {
            startCurrent(true);
        } else if (curReady) {
            boolean running = false;
            try {
                running = cur.isPlaying();
            } catch (IllegalStateException ignored) {
            }
            if (running) fadeTo(1f, Prefs.fadeMs(app), null);   // הפסקה הדרגתית שנקטעה באמצע
            else startPlayback(true);
        }
        fireState();
    }

    public void pause() {
        focusPaused = false;
        if (!userPlaying) return;
        userPlaying = false;
        doPause(true);
        fireState();
    }

    public void togglePlayPause() {
        if (userPlaying) pause();
        else play();
    }

    /** עוצר לגמרי ומשחרר את השחקנים (התור נשמר). */
    public void stop() {
        userPlaying = false;
        focusPaused = false;
        persistCurrent();
        releaseAll();
        abandonFocus();
        unregisterNoisy();
        stopSaver();
        gain = 1f;
        fireState();
    }

    /** סגירת יישום: עוצר, שומר ומשחרר. */
    public void shutdown() {
        stop();
        PlaybackService.stopIfRunning(app);
    }

    public void next() {
        if (active.isEmpty()) return;
        userPlaying = true;
        focusPaused = false;
        switchTo(index + 1 < active.size() ? index + 1 : 0);
    }

    public void previous() {
        if (active.isEmpty()) return;
        if (position() > BACK_RESTART_MS) {
            seekTo(0);
            return;
        }
        userPlaying = true;
        focusPaused = false;
        switchTo(index - 1 >= 0 ? index - 1 : active.size() - 1);
    }

    /** קופץ לשיר מסוים בתור ומנגן. */
    public void playIndex(int i) {
        if (i < 0 || i >= active.size()) return;
        userPlaying = true;
        focusPaused = false;
        switchTo(i);
    }

    public void seekBy(int deltaMs) {
        seekTo(position() + deltaMs);
    }

    public void seekBackStep() { seekBy(-Prefs.seekStepSec(app) * 1000); }

    public void seekForwardStep() { seekBy(Prefs.seekStepSec(app) * 1000); }

    public void seekTo(int ms) {
        if (active.isEmpty()) return;
        int dur = duration();
        int target = Math.max(0, ms);
        if (dur > 0) target = Math.min(target, Math.max(0, dur - 200));
        if (cur != null && curReady) {
            try {
                cur.seekTo(target);
            } catch (IllegalStateException ignored) {
            }
        } else {
            pendingSeekMs = target;
        }
        persistCurrentSoon();
    }

    // ---------------------------------------------------------------- עוצמה (מקשים 2 ו-8)

    /** מעלה את עוצמת המוזיקה של המערכת בשלב אחד. מחזיר את הרמה החדשה. */
    public int volumeUp() {
        am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, 0);
        return volumeIndex();
    }

    public int volumeDown() {
        am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, 0);
        return volumeIndex();
    }

    // ---------------------------------------------------------------- ערבוב וחזרה

    public void setShuffle(boolean on) {
        if (on == shuffle) return;
        Song c = current();
        shuffle = on;
        Prefs.setShuffle(app, on);
        if (!active.isEmpty() && c != null) {
            int oi = original.indexOf(c);
            if (oi < 0) oi = 0;
            rebuildActive(c, oi);
            releaseNext();
            prepareNext();
            persistQueue();
            fireQueue();
        }
        fireMode();
    }

    public void toggleShuffle() { setShuffle(!shuffle); }

    public void setRepeat(int mode) {
        repeat = ((mode % 3) + 3) % 3;
        Prefs.setRepeatMode(app, repeat);
        releaseNext();
        prepareNext();
        fireMode();
    }

    /** כבוי, הכל, שיר אחד, וחוזר חלילה. */
    public void cycleRepeat() { setRepeat(repeat + 1); }

    // ================================================================ שחזור

    /** טוען את התור האחרון מהמסד, בלי להתחיל לנגן. מספיק לקרוא פעם אחת בפתיחת האפליקציה. */
    public void restore() {
        if (restored) return;
        restored = true;
        final String idsText = Prefs.savedQueueIds(app);
        final String orderText = Prefs.savedQueueOrder(app);
        if (idsText.length() == 0) return;
        final ArrayList<Long> ids = parseIds(idsText);
        final ArrayList<Long> order = orderText.length() == 0 ? ids : parseIds(orderText);
        final int savedIndex = Prefs.savedIndex(app);
        final long savedId = Prefs.savedCurrentId(app);
        final int savedPos = Prefs.savedPositionMs(app);
        Library.get(app).loadSongsByIds(ids, new Library.Callback<List<Song>>() {
            @Override public void done(List<Song> songs) {
                if (!active.isEmpty() || songs.isEmpty()) return;     // המשתמש כבר בנה תור בינתיים
                java.util.HashMap<Long, Song> byId = new java.util.HashMap<Long, Song>();
                for (Song s : songs) byId.put(Long.valueOf(s.id), s);
                ArrayList<Song> orig = new ArrayList<Song>();
                for (Long id : ids) {
                    Song s = byId.get(id);
                    if (s != null) orig.add(s);
                }
                ArrayList<Song> act = new ArrayList<Song>();
                for (Long id : order) {
                    Song s = byId.get(id);
                    if (s != null) act.add(s);
                }
                if (act.size() != orig.size()) act = new ArrayList<Song>(orig);
                if (act.isEmpty()) return;
                int idx = -1;
                if (savedIndex >= 0 && savedIndex < act.size() && act.get(savedIndex).id == savedId) idx = savedIndex;
                if (idx < 0) {
                    for (int i = 0; i < act.size(); i++) {
                        if (act.get(i).id == savedId) {
                            idx = i;
                            break;
                        }
                    }
                }
                boolean sameSong = idx >= 0;
                if (idx < 0) idx = 0;
                original = orig;
                active = act;
                index = idx;
                pendingSeekMs = sameSong ? Math.max(0, savedPos) : 0;
                fireQueue();
                fireSong();
                fireState();
            }
        });
    }

    private static ArrayList<Long> parseIds(String text) {
        ArrayList<Long> out = new ArrayList<Long>();
        for (String p : text.split(",")) {
            if (p.length() == 0) continue;
            try {
                out.add(Long.valueOf(Long.parseLong(p)));
            } catch (NumberFormatException ignored) {
            }
        }
        return out;
    }

    // ================================================================ שחקנים

    private MediaPlayer open(Song s) throws IOException {
        File f = new File(s.path);
        if (!f.exists()) throw new FileNotFoundException(s.path);
        MediaPlayer mp = new MediaPlayer();
        FileInputStream in = null;
        try {
            mp.setAudioStreamType(AudioManager.STREAM_MUSIC);
            try {
                mp.setWakeMode(app, PowerManager.PARTIAL_WAKE_LOCK);
            } catch (RuntimeException ignored) {
                // בלי הרשאת WAKE_LOCK: ממשיכים (השירות הקדמי עדיין מחזיק את התהליך)
            }
            in = new FileInputStream(f);
            mp.setDataSource(in.getFD());
            mp.setOnPreparedListener(preparedL);
            mp.setOnCompletionListener(completionL);
            mp.setOnErrorListener(errorL);
            return mp;
        } catch (IOException e) {
            mp.release();
            throw e;
        } catch (RuntimeException e) {
            mp.release();
            throw e;
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    private void releaseQuiet(MediaPlayer mp) {
        if (mp == null) return;
        try {
            mp.setOnPreparedListener(null);
            mp.setOnCompletionListener(null);
            mp.setOnErrorListener(null);
        } catch (RuntimeException ignored) {
        }
        try {
            mp.release();
        } catch (RuntimeException ignored) {
        }
    }

    private void releaseNext() {
        if (next == null) return;
        if (linked && cur != null) {
            try {
                cur.setNextMediaPlayer(null);
            } catch (RuntimeException ignored) {
            }
        }
        releaseQuiet(next);
        next = null;
        nextReady = false;
        linked = false;
        nextIndex = -1;
    }

    private void releaseCur() {
        if (cur == null) return;
        if (linked) {
            try {
                cur.setNextMediaPlayer(null);
            } catch (RuntimeException ignored) {
            }
        }
        releaseQuiet(cur);
        cur = null;
        curReady = false;
    }

    private void releaseAll() {
        main.removeCallbacks(fadeStep);
        fadeDone = null;
        releaseNext();
        releaseCur();
    }

    /** טוען את השיר הנוכחי בשחקן חדש. ההתחלה בפועל ב-onPrepared (אם userPlaying). */
    private void startCurrent(boolean fadeIn) {
        releaseNext();
        releaseCur();
        Song s = current();
        if (s == null) return;
        prepFadeIn = fadeIn;
        try {
            cur = open(s);
            curReady = false;
            applyVolume();
            cur.prepareAsync();
        } catch (IOException e) {
            releaseCur();
            onBadSong();
        } catch (RuntimeException e) {
            releaseCur();
            onBadSong();
        }
    }

    /** מעבר מיידי לשיר i (דילוג ידני). משתמש בשחקן שנטען מראש אם זה בדיוק השיר המבוקש. */
    private void switchTo(int i) {
        main.removeCallbacks(fadeStep);
        fadeDone = null;
        gain = 1f;
        ducked = false;
        pendingSeekMs = 0;
        failStreak = 0;
        index = i;
        if (next != null && nextReady && nextIndex == i) {
            MediaPlayer old = cur;
            if (linked && old != null) {
                try {
                    old.setNextMediaPlayer(null);
                } catch (RuntimeException ignored) {
                }
            }
            cur = next;
            curReady = true;
            next = null;
            nextReady = false;
            linked = false;
            nextIndex = -1;
            releaseQuiet(old);
            applyVolume();
            fireSong();
            persistCurrent();
            startPlayback(false);
            prepareNext();
        } else {
            fireSong();
            persistCurrent();
            startCurrent(false);
        }
        fireState();
    }

    /** יש שחקן מוכן והמשתמש רוצה ניגון: מבקש מיקוד ומתחיל. */
    private void startPlayback(boolean fadeIn) {
        if (cur == null || !curReady) return;
        if (!requestFocus()) {
            userPlaying = false;
            fireError("לא התקבל מיקוד שמע (שיחה פעילה?)");
            fireState();
            return;
        }
        main.removeCallbacks(fadeStep);
        fadeDone = null;
        int fadeMs = Prefs.fadeMs(app);
        boolean doFade = fadeIn && fadeMs > 0;
        gain = doFade ? 0f : 1f;
        applyVolume();
        try {
            cur.start();
        } catch (IllegalStateException e) {
            releaseCur();
            onBadSong();
            return;
        }
        if (doFade) fadeTo(1f, fadeMs, null);
        registerNoisy();
        startSaver();
        PlaybackService.start(app);
    }

    private void doPause(boolean fade) {
        stopSaver();
        if (cur == null || !curReady) {
            fireState();
            return;
        }
        final MediaPlayer p = cur;
        final Runnable act = new Runnable() {
            @Override public void run() {
                if (p != cur || userPlaying) return;
                try {
                    if (p.isPlaying()) p.pause();
                } catch (IllegalStateException ignored) {
                }
                gain = 1f;
                applyVolume();
                persistCurrent();
                if (!focusPaused) abandonFocus();
                unregisterNoisy();
                fireState();
            }
        };
        boolean running = false;
        try {
            running = p.isPlaying();
        } catch (IllegalStateException ignored) {
        }
        int fadeMs = Prefs.fadeMs(app);
        if (fade && running && fadeMs > 0) fadeTo(0f, fadeMs, act);
        else {
            main.removeCallbacks(fadeStep);
            fadeDone = null;
            act.run();
        }
    }

    // ---------------------------------------------------------------- השמעה רציפה

    /** טוען מראש את השיר שיבוא אחרי הנוכחי ומחבר אליו (gapless). */
    private void prepareNext() {
        releaseNext();
        if (cur == null || !curReady || !Prefs.gapless(app)) return;
        int ni = autoNextIndex();
        if (ni < 0 || ni >= active.size()) return;
        try {
            MediaPlayer mp = open(active.get(ni));
            next = mp;
            nextIndex = ni;
            nextReady = false;
            linked = false;
            applyVolume();
            mp.prepareAsync();
        } catch (IOException e) {
            releaseNext();        // הנפילה הרכה בסוף השיר תדווח על השגיאה
        } catch (RuntimeException e) {
            releaseNext();
        }
    }

    private void linkNext() {
        if (cur == null || !curReady || next == null || !nextReady || linked) return;
        try {
            cur.setNextMediaPlayer(next);
            linked = true;
        } catch (RuntimeException e) {
            linked = false;
        }
    }

    /** האינדקס שאליו עוברים אוטומטית בסוף שיר. -1 = סוף התור. */
    private int autoNextIndex() {
        if (active.isEmpty() || index < 0) return -1;
        if (repeat == REPEAT_ONE) return index;
        if (index + 1 < active.size()) return index + 1;
        if (repeat == REPEAT_ALL) return 0;
        return -1;
    }

    private final MediaPlayer.OnPreparedListener preparedL = new MediaPlayer.OnPreparedListener() {
        @Override public void onPrepared(MediaPlayer mp) {
            if (mp == cur) {
                curReady = true;
                failStreak = 0;
                int seek = pendingSeekMs;
                pendingSeekMs = 0;
                if (seek > 0) {
                    try {
                        cur.seekTo(seek);
                    } catch (IllegalStateException ignored) {
                    }
                }
                applyVolume();
                if (userPlaying && !focusPaused) startPlayback(prepFadeIn);
                prepFadeIn = false;
                prepareNext();
                fireState();
            } else if (mp == next) {
                nextReady = true;
                applyVolume();
                linkNext();
            } else {
                releaseQuiet(mp);
            }
        }
    };

    private final MediaPlayer.OnCompletionListener completionL = new MediaPlayer.OnCompletionListener() {
        @Override public void onCompletion(MediaPlayer mp) {
            if (mp != cur) return;
            if (!userPlaying) return;        // איתות מאוחר אחרי השהיה/דילוג
            if (next != null && nextReady && linked) {
                // המעבר הרציף כבר קרה במערכת: השחקן הבא הפך לנוכחי
                MediaPlayer old = cur;
                cur = next;
                curReady = true;
                index = nextIndex;
                next = null;
                nextReady = false;
                linked = false;
                nextIndex = -1;
                releaseQuiet(old);
                try {
                    if (!cur.isPlaying()) cur.start();
                } catch (IllegalStateException e) {
                    releaseCur();
                    onBadSong();
                    return;
                }
                gain = 1f;
                applyVolume();
                failStreak = 0;
                fireSong();
                persistCurrent();
                prepareNext();
                return;
            }
            int ni = autoNextIndex();
            if (ni < 0) {
                endOfQueue();
                return;
            }
            index = ni;
            pendingSeekMs = 0;
            gain = 1f;
            fireSong();
            persistCurrent();
            startCurrent(false);
        }
    };

    private final MediaPlayer.OnErrorListener errorL = new MediaPlayer.OnErrorListener() {
        @Override public boolean onError(MediaPlayer mp, int what, int extra) {
            if (mp == next) {
                releaseNext();
            } else if (mp == cur) {
                releaseCur();
                onBadSong();
            } else {
                releaseQuiet(mp);
            }
            return true;
        }
    };

    /** השיר הנוכחי לא ניתן לנגן: הודעה (פעם אחת ברצף) ודילוג, בלי רקורסיה. */
    private void onBadSong() {
        Song s = current();
        failStreak++;
        if (failStreak == 1 && s != null) fireError("לא ניתן לנגן: " + s.displayTitle());
        final int failedIndex = index;
        if (!userPlaying || failStreak >= active.size()) {
            if (failStreak >= active.size() && active.size() > 1) fireError("אף שיר בתור לא ניתן להשמעה");
            userPlaying = false;
            releaseAll();
            abandonFocus();
            unregisterNoisy();
            stopSaver();
            fireState();
            return;
        }
        main.post(new Runnable() {
            @Override public void run() {
                if (!userPlaying || index != failedIndex) return;
                if (failedIndex + 1 >= active.size() && repeat != REPEAT_ALL) {
                    endOfQueue();
                    return;
                }
                switchTo(failedIndex + 1 < active.size() ? failedIndex + 1 : 0);
            }
        });
    }

    /** סוף התור בלי חזרה: חוזרים לשיר הראשון, מושהים, ומשחררים את השירות. */
    private void endOfQueue() {
        userPlaying = false;
        focusPaused = false;
        releaseAll();
        abandonFocus();
        unregisterNoisy();
        stopSaver();
        gain = 1f;
        index = active.isEmpty() ? -1 : 0;
        pendingSeekMs = 0;
        persistCurrent();
        fireSong();
        fireState();
    }

    // ================================================================ פייד ועוצמה

    private final Runnable fadeStep = new Runnable() {
        @Override public void run() {
            long el = SystemClock.uptimeMillis() - fadeStart;
            float t = fadeDur <= 0 ? 1f : Math.min(1f, el / (float) fadeDur);
            gain = fadeFrom + (fadeTarget - fadeFrom) * t;
            applyVolume();
            if (t >= 1f) {
                Runnable d = fadeDone;
                fadeDone = null;
                if (d != null) d.run();
            } else {
                main.postDelayed(this, 25);
            }
        }
    };

    private void fadeTo(float target, int ms, Runnable done) {
        main.removeCallbacks(fadeStep);
        fadeDone = done;
        fadeFrom = gain;
        fadeTarget = target;
        fadeStart = SystemClock.uptimeMillis();
        fadeDur = ms;
        if (ms <= 0 || fadeFrom == target) {
            gain = target;
            applyVolume();
            Runnable d = fadeDone;
            fadeDone = null;
            if (d != null) d.run();
            return;
        }
        main.post(fadeStep);
    }

    private void applyVolume() {
        float v = gain * (ducked ? DUCK_VOLUME : 1f);
        if (cur != null) {
            try {
                cur.setVolume(v, v);
            } catch (RuntimeException ignored) {
            }
        }
        if (next != null) {
            try {
                next.setVolume(v, v);
            } catch (RuntimeException ignored) {
            }
        }
    }

    // ================================================================ מיקוד שמע, ניתוק אוזניות

    private final AudioManager.OnAudioFocusChangeListener focusL = new AudioManager.OnAudioFocusChangeListener() {
        @Override public void onAudioFocusChange(int change) {
            switch (change) {
                case AudioManager.AUDIOFOCUS_LOSS:
                    hasFocus = false;
                    focusPaused = false;
                    if (userPlaying) {
                        userPlaying = false;
                        doPause(false);
                        fireState();
                    }
                    break;
                case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT:
                    if (userPlaying) {
                        focusPaused = true;
                        userPlaying = false;
                        doPause(false);
                        fireState();
                    }
                    break;
                case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK:
                    ducked = true;
                    applyVolume();
                    break;
                case AudioManager.AUDIOFOCUS_GAIN:
                    hasFocus = true;
                    ducked = false;
                    applyVolume();
                    if (focusPaused) {
                        focusPaused = false;
                        userPlaying = true;
                        if (cur != null && curReady) startPlayback(true);
                        else if (cur == null) startCurrent(true);
                        fireState();
                    }
                    break;
                default:
                    break;
            }
        }
    };

    private boolean requestFocus() {
        if (hasFocus) return true;
        int r = am.requestAudioFocus(focusL, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
        hasFocus = r == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        return hasFocus;
    }

    private void abandonFocus() {
        if (!hasFocus) return;
        hasFocus = false;
        ducked = false;
        am.abandonAudioFocus(focusL);
    }

    private final BroadcastReceiver noisyReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (AudioManager.ACTION_AUDIO_BECOMING_NOISY.equals(intent.getAction())
                    && userPlaying && Prefs.pauseOnNoisy(app)) {
                pause();
            }
        }
    };

    private void registerNoisy() {
        if (noisyRegistered) return;
        try {
            app.registerReceiver(noisyReceiver, new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY));
            noisyRegistered = true;
        } catch (RuntimeException ignored) {
        }
    }

    private void unregisterNoisy() {
        if (!noisyRegistered) return;
        noisyRegistered = false;
        try {
            app.unregisterReceiver(noisyReceiver);
        } catch (RuntimeException ignored) {
        }
    }

    // ================================================================ שמירה

    private final Runnable saver = new Runnable() {
        @Override public void run() {
            if (userPlaying && cur != null && curReady) Prefs.savePosition(app, position());
            main.postDelayed(this, SAVE_EVERY_MS);
        }
    };

    private void startSaver() {
        main.removeCallbacks(saver);
        main.postDelayed(saver, SAVE_EVERY_MS);
    }

    private void stopSaver() {
        main.removeCallbacks(saver);
    }

    private void persistQueue() {
        StringBuilder a = new StringBuilder();
        for (Song s : original) {
            if (a.length() > 0) a.append(',');
            a.append(s.id);
        }
        StringBuilder b = new StringBuilder();
        for (Song s : active) {
            if (b.length() > 0) b.append(',');
            b.append(s.id);
        }
        Song c = current();
        Prefs.saveQueue(app, a.toString(), b.toString(), index, c == null ? -1L : c.id, position());
    }

    private void persistCurrent() {
        Song c = current();
        Prefs.saveCurrent(app, index, c == null ? -1L : c.id, position());
    }

    private final Runnable persistSoon = new Runnable() {
        @Override public void run() { persistCurrent(); }
    };

    /** דחוי: אחרי חיפוש הנגן צריך רגע כדי שהמיקום החדש ייקרא נכון. */
    private void persistCurrentSoon() {
        main.removeCallbacks(persistSoon);
        main.postDelayed(persistSoon, 400);
    }

    // ================================================================ הודעות

    private void fireSong() {
        Song s = current();
        for (Listener l : listeners) l.onSongChanged(s);
    }

    private void fireState() {
        for (Listener l : listeners) l.onStateChanged(userPlaying);
    }

    private void fireQueue() {
        for (Listener l : listeners) l.onQueueChanged();
    }

    private void fireMode() {
        for (Listener l : listeners) l.onModeChanged();
    }

    private void fireError(String m) {
        for (Listener l : listeners) l.onError(m);
    }
}
