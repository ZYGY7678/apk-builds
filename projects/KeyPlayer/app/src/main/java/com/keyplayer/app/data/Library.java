package com.keyplayer.app.data;

import android.content.Context;
import android.database.ContentObserver;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.provider.MediaStore;

import java.util.HashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * נקודת הכניסה לספרייה: מפעילה סריקות ברקע (תהליכון אחד, סריקה אחת בכל רגע),
 * עוקבת אחרי שינויים ב-MediaStore, ונותנת קריאות סיכום למסד בלי לחסום את ה-UI.
 * כל ה-Listener-ים נקראים בתהליכון הראשי.
 *
 * שלבים הבאים: לקרוא מ-LibraryDb.get(ctx) (בתהליכון רקע) ולהוסיף כאן שאילתות לפי הצורך.
 */
public final class Library {

    public interface Listener {
        void onScanProgress(String phase, int done, int total);

        void onScanFinished(ScanResult result);
    }

    public interface Callback<T> {
        void done(T value);
    }

    public static final class Stats {
        public int songs, artists, albumArtists, composers, albums, genres, folders;
        public long durationMs, sizeBytes;
    }

    private static Library instance;

    public static synchronized Library get(Context c) {
        if (instance == null) instance = new Library(c.getApplicationContext());
        return instance;
    }

    private final Context app;
    private final LibraryDb dbh;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService scanExec = Executors.newSingleThreadExecutor();
    private final ExecutorService readExec = Executors.newSingleThreadExecutor();
    private final CopyOnWriteArrayList<Listener> listeners = new CopyOnWriteArrayList<Listener>();

    // מוגנים ב-synchronized(this)
    private boolean running, pending, pendingForce, pendingDeep;

    private volatile String phase = "";
    private volatile int doneCount, totalCount;
    private volatile ScanResult last;

    // תהליכון ראשי בלבד
    private boolean delayedForce;
    private ContentObserver observer;
    private final Runnable delayedRun = new Runnable() {
        @Override public void run() {
            boolean f = delayedForce;
            delayedForce = false;
            submit(false, f);
        }
    };

    private Library(Context app) {
        this.app = app;
        this.dbh = LibraryDb.get(app);
    }

    public void addListener(Listener l) {
        if (!listeners.contains(l)) listeners.add(l);
    }

    public void removeListener(Listener l) {
        listeners.remove(l);
    }

    public synchronized boolean isScanning() {
        return running;
    }

    public String phase() { return phase; }

    public int progressDone() { return doneCount; }

    public int progressTotal() { return totalCount; }

    /** תוצאת הסריקה האחרונה בהפעלה הנוכחית (null אם עוד לא הייתה). */
    public ScanResult lastResult() { return last; }

    // ---------------------------------------------------------------- הפעלת סריקות

    /** סריקה מיידית. force = לעדכן את כל השורות גם אם לא השתנו. אם כבר רצה סריקה, תתחיל אחריה. */
    public void scan(boolean force) {
        submit(false, force);
    }

    /** סריקה עמוקה: מחפשת קבצים שחסרים ב-MediaStore, מבקשת מהמערכת לסרוק, ואז סריקה רגילה. */
    public void deepScan() {
        submit(true, false);
    }

    /** סריקה בעוד delayMs (מאחדת בקשות רצופות). תהליכון ראשי בלבד. */
    public void requestScan(long delayMs, boolean force) {
        delayedForce |= force;
        main.removeCallbacks(delayedRun);
        main.postDelayed(delayedRun, delayMs);
    }

    /** מאזין לשינויים ב-MediaStore וסורק אוטומטית (אם ההגדרה פעילה). תהליכון ראשי בלבד. */
    public void startWatching() {
        if (observer != null) return;
        observer = new ContentObserver(main) {
            @Override public void onChange(boolean selfChange) {
                if (Prefs.autoScan(app)) requestScan(4000, false);
            }
        };
        try {
            app.getContentResolver().registerContentObserver(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true, observer);
        } catch (RuntimeException e) {
            observer = null;
        }
    }

    public void stopWatching() {
        if (observer == null) return;
        try {
            app.getContentResolver().unregisterContentObserver(observer);
        } catch (RuntimeException ignored) {
        }
        observer = null;
    }

    private void submit(final boolean deep, final boolean force) {
        synchronized (this) {
            if (running) {
                pending = true;
                pendingForce |= force;
                pendingDeep |= deep;
                return;
            }
            running = true;
        }
        phase = "מתחיל";
        doneCount = 0;
        totalCount = 0;
        scanExec.execute(new Runnable() {
            @Override public void run() {
                Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
                LibraryScanner.Sink sink = new LibraryScanner.Sink() {
                    @Override public void progress(final String p, final int d, final int t) {
                        phase = p;
                        doneCount = d;
                        totalCount = t;
                        main.post(new Runnable() {
                            @Override public void run() {
                                for (Listener l : listeners) l.onScanProgress(p, d, t);
                            }
                        });
                    }
                };
                ScanResult r;
                try {
                    ScanSettings st = ScanSettings.load(app);
                    int found = -1;
                    if (deep) found = LibraryScanner.deepScan(app, st, sink);
                    r = LibraryScanner.run(app, dbh, st, force, sink);
                    r.deepFound = found;
                } catch (Throwable t) {
                    r = new ScanResult();
                    r.error = "שגיאה: " + t;
                }
                finish(r);
            }
        });
    }

    private void finish(final ScanResult r) {
        boolean again, f, d;
        synchronized (this) {
            running = false;
            again = pending;
            f = pendingForce;
            d = pendingDeep;
            pending = false;
            pendingForce = false;
            pendingDeep = false;
        }
        last = r;
        if (r.error == null) Prefs.setLastScan(app, r.time, r.summary());
        main.post(new Runnable() {
            @Override public void run() {
                for (Listener l : listeners) l.onScanFinished(r);
            }
        });
        if (again) submit(d, f);
    }

    // ---------------------------------------------------------------- קריאות סיכום (תהליכון רקע, תוצאה בראשי)

    public void loadStats(final Callback<Stats> cb) {
        readExec.execute(new Runnable() {
            @Override public void run() {
                Stats s = new Stats();
                try {
                    SQLiteDatabase d = dbh.getReadableDatabase();
                    Cursor c = d.rawQuery("SELECT COUNT(*), COALESCE(SUM(duration),0), COALESCE(SUM(size),0) FROM songs", null);
                    try {
                        if (c.moveToFirst()) {
                            s.songs = c.getInt(0);
                            s.durationMs = c.getLong(1);
                            s.sizeBytes = c.getLong(2);
                        }
                    } finally {
                        c.close();
                    }
                    s.artists = count(d, "SELECT COUNT(*) FROM artists WHERE name <> ''");
                    s.albumArtists = count(d, "SELECT COUNT(*) FROM album_artists WHERE name <> ''");
                    s.composers = count(d, "SELECT COUNT(*) FROM composers WHERE name <> ''");
                    s.genres = count(d, "SELECT COUNT(*) FROM genres WHERE name <> ''");
                    s.albums = count(d, "SELECT COUNT(*) FROM albums");
                    s.folders = count(d, "SELECT COUNT(*) FROM folders WHERE song_count > 0");
                } catch (RuntimeException ignored) {
                }
                final Stats out = s;
                main.post(new Runnable() {
                    @Override public void run() { cb.done(out); }
                });
            }
        });
    }

    /** נתיב תיקייה -> מספר שירים כולל תתי תיקיות. */
    public void loadFolderTotals(final Callback<HashMap<String, Integer>> cb) {
        readExec.execute(new Runnable() {
            @Override public void run() {
                final HashMap<String, Integer> m = new HashMap<String, Integer>();
                try {
                    Cursor c = dbh.getReadableDatabase().rawQuery("SELECT path, total_songs FROM folders", null);
                    try {
                        while (c.moveToNext()) m.put(c.getString(0), Integer.valueOf(c.getInt(1)));
                    } finally {
                        c.close();
                    }
                } catch (RuntimeException ignored) {
                }
                main.post(new Runnable() {
                    @Override public void run() { cb.done(m); }
                });
            }
        });
    }

    private static int count(SQLiteDatabase d, String sql) {
        Cursor c = d.rawQuery(sql, null);
        try {
            return c.moveToFirst() ? c.getInt(0) : 0;
        } finally {
            c.close();
        }
    }
}