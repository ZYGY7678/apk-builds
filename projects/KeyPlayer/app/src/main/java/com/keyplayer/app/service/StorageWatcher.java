package com.keyplayer.app.service;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.os.Environment;
import android.os.SystemClock;

import com.keyplayer.app.data.Library;

import java.io.File;
import java.util.HashMap;
import java.util.HashSet;

/**
 * שלב 18: כרטיס SD שנשלף/חובר.
 *  - מאזין לשידורי MEDIA_EJECT / UNMOUNTED / BAD_REMOVAL / REMOVED / MOUNTED (בזמן שהתהליך חי).
 *  - isOffline(path): האם הנתיב על אחסון חיצוני שלא מחובר כרגע. הספרייה מסתירה מהרשימות שירים ותיקיות כאלה
 *    (הם נשארים במסד, ולכן מועדפים/רשימות/ספירות לא נמחקים) והמנוע מדלג עליהם עם הודעה ברורה.
 *  - הוצאה בזמן ניגון משירים שעל הכרטיס: עצירה, שמירת מיקום ושחרור (בלי שרשרת שגיאות). חיבור מחדש: סריקה ורענון.
 * אחסון פנימי לא מושפע לעולם.
 */
public final class StorageWatcher {
    private static final long TTL_MS = 4000L;
    private static final HashMap<String, Boolean> cache = new HashMap<String, Boolean>();
    private static final HashSet<String> ejected = new HashSet<String>();
    private static long cacheAt;
    private static String primary = "";
    private static boolean attached;

    private StorageWatcher() {}

    static synchronized void attach(final PlaybackEngine engine, final Context app) {
        if (attached) return;
        attached = true;
        File p = Environment.getExternalStorageDirectory();
        if (p != null) primary = p.getAbsolutePath();
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_MEDIA_EJECT);
        f.addAction(Intent.ACTION_MEDIA_UNMOUNTED);
        f.addAction(Intent.ACTION_MEDIA_BAD_REMOVAL);
        f.addAction(Intent.ACTION_MEDIA_REMOVED);
        f.addAction(Intent.ACTION_MEDIA_MOUNTED);
        f.addDataScheme("file");
        try {
            app.registerReceiver(new BroadcastReceiver() {
                @Override public void onReceive(Context c, Intent i) {
                    if (i == null || i.getAction() == null) return;
                    boolean gone = !Intent.ACTION_MEDIA_MOUNTED.equals(i.getAction());
                    Uri d = i.getData();
                    String path = d == null ? null : d.getPath();
                    if (path != null && volumeOf(path + "/x") == null) return;   // אחסון ראשי: לא נוגעים
                    synchronized (StorageWatcher.class) {
                        if (path != null) {
                            if (gone) ejected.add(path);
                            else ejected.remove(path);
                        } else if (!gone) {
                            ejected.clear();
                        }
                        cache.clear();
                    }
                    Library lib = Library.get(app);
                    if (gone) engine.onStorageRemoved();
                    lib.storageChanged();
                    if (!gone) lib.scan(false);
                }
            }, f);
        } catch (RuntimeException ignored) {
        }
    }

    /** האם הנתיב על אחסון חיצוני (כרטיס SD) שלא מחובר כרגע. אחסון פנימי: תמיד false. */
    public static boolean isOffline(String path) {
        if (path == null || path.length() == 0) return false;
        String vol = volumeOf(path);
        if (vol == null) return false;
        synchronized (StorageWatcher.class) {
            for (String e : ejected) {
                if (path.equals(e) || path.startsWith(e.endsWith("/") ? e : e + "/")) return true;
            }
            long now = SystemClock.elapsedRealtime();
            if (now - cacheAt > TTL_MS) {
                cache.clear();
                cacheAt = now;
            }
            Boolean b = cache.get(vol);
            if (b == null) {
                b = Boolean.valueOf(!volumeUp(vol));
                cache.put(vol, b);
            }
            return b.booleanValue();
        }
    }

    /** "/storage/XXXX-XXXX" של נתיב על אחסון חיצוני, null לאחסון ראשי/פנימי או נתיב לא מוכר. */
    private static String volumeOf(String path) {
        if (primary.length() > 0 && (path.equals(primary) || path.startsWith(primary + "/"))) return null;
        if (!path.startsWith("/storage/")) return null;
        int s = path.indexOf('/', 9);
        String seg = s < 0 ? path.substring(9) : path.substring(9, s);
        if (seg.length() == 0 || seg.equals("emulated") || seg.equals("self") || seg.equals("knox-emulated")) return null;
        return "/storage/" + seg;
    }

    private static boolean volumeUp(String vol) {
        File d = new File(vol);
        if (!d.exists() || !d.canRead()) return false;
        String[] kids = d.list();
        return kids != null && kids.length > 0;
    }
}