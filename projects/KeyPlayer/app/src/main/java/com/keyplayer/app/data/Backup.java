package com.keyplayer.app.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * שלב 15: גיבוי ושחזור. קובץ JSON אחד (UTF-8, בלי קבצי שמע) עם:
 *  - ההגדרות (כל ה-SharedPreferences חוץ מהתור השמור, סיכום הסריקה האחרונה וזמן הגיבוי האחרון),
 *  - מועדפים, רשימות השמעה (סדר השירים), ספירות השמעה והיסטוריית השמעה. שירים מזוהים לפי נתיב הקובץ.
 * מיקום: <אחסון ראשי>/KeyPlayer/Backup/KeyPlayer_backup_yyyyMMdd_HHmmss.json. אם הכתיבה שם נכשלת (אין הרשאה):
 * תיקיית הקבצים של האפליקציה (Android/data/.../files/Backup). הרשימה לשחזור מחפשת בשתיהן.
 * שחזור ממזג: לא מוחק מועדפים/רשימות קיימים, ספירות לוקחות את הגבוה, הגדרות נדרסות מהגיבוי.
 */
public final class Backup {
    private Backup() {}

    private static final String PREFIX = "KeyPlayer_backup_";
    private static final ExecutorService io = Executors.newSingleThreadExecutor();
    private static final Handler main = new Handler(Looper.getMainLooper());

    public static final class Result {
        public File file;
        public String error;
    }

    public static final class RestoreResult {
        public String error;
        public int favorites, playlists, playlistSongs, plays, missing, prefs;
    }

    // ---------------------------------------------------------------- מיקומים

    public static File dir() {
        return new File(Environment.getExternalStorageDirectory(), "KeyPlayer/Backup");
    }

    private static File fallbackDir(Context c) {
        File d = c.getApplicationContext().getExternalFilesDir(null);
        return d == null ? null : new File(d, "Backup");
    }

    /** קבצי הגיבוי משני המקומות, החדש קודם. */
    public static List<File> list(Context c) {
        ArrayList<File> out = new ArrayList<File>();
        collect(dir(), out);
        collect(fallbackDir(c), out);
        Collections.sort(out, new Comparator<File>() {
            @Override public int compare(File a, File b) {
                long x = a.lastModified();
                long y = b.lastModified();
                return x == y ? 0 : (x > y ? -1 : 1);
            }
        });
        return out;
    }

    private static void collect(File d, List<File> out) {
        if (d == null) return;
        File[] fs = d.listFiles();
        if (fs == null) return;
        for (File f : fs) {
            String n = f.getName();
            if (f.isFile() && n.startsWith(PREFIX) && n.endsWith(".json")) out.add(f);
        }
    }

    // ---------------------------------------------------------------- הגדרות

    private static boolean skipKey(String k) {
        return k.startsWith("pq_") || k.startsWith("pqs_") || k.startsWith("scan_last_") || k.equals("backup_last");
    }

    private static JSONObject prefsToJson(Context c) throws Exception {
        JSONObject out = new JSONObject();
        Map<String, ?> all = Prefs.raw(c).getAll();
        for (Map.Entry<String, ?> e : all.entrySet()) {
            String k = e.getKey();
            Object v = e.getValue();
            if (skipKey(k) || v == null) continue;
            JSONObject j = new JSONObject();
            if (v instanceof Boolean) j.put("t", "b");
            else if (v instanceof Integer) j.put("t", "i");
            else if (v instanceof Long) j.put("t", "l");
            else if (v instanceof Float) j.put("t", "f");
            else if (v instanceof String) j.put("t", "s");
            else continue;
            j.put("v", v);
            out.put(k, j);
        }
        return out;
    }

    private static int applyPrefs(Context c, JSONObject o) {
        if (o == null) return 0;
        SharedPreferences.Editor ed = Prefs.raw(c).edit();
        int n = 0;
        Iterator<String> it = o.keys();
        while (it.hasNext()) {
            String k = it.next();
            if (skipKey(k)) continue;
            try {
                JSONObject j = o.getJSONObject(k);
                String t = j.getString("t");
                if ("b".equals(t)) ed.putBoolean(k, j.getBoolean("v"));
                else if ("i".equals(t)) ed.putInt(k, j.getInt("v"));
                else if ("l".equals(t)) ed.putLong(k, j.getLong("v"));
                else if ("f".equals(t)) ed.putFloat(k, (float) j.getDouble("v"));
                else if ("s".equals(t)) ed.putString(k, j.getString("v"));
                else continue;
                n++;
            } catch (Exception ignored) {
            }
        }
        ed.commit();
        return n;
    }

    // ---------------------------------------------------------------- גיבוי

    /** יוצר גיבוי. הקולבק (אם יש) מקבל תוצאה בתהליכון הראשי. */
    public static void create(final Context ctx, final Library.Callback<Result> cb) {
        final Context app = ctx.getApplicationContext();
        final JSONObject prefsJson;
        try {
            prefsJson = prefsToJson(app);
        } catch (Exception e) {
            finish(cb, null, "קריאת ההגדרות נכשלה");
            return;
        }
        Library.get(app).exportBackupData(new Library.Callback<JSONObject>() {
            @Override public void done(final JSONObject db) {
                if (db == null) {
                    finish(cb, null, "קריאת המסד נכשלה");
                    return;
                }
                io.execute(new Runnable() {
                    @Override public void run() {
                        File f = null;
                        String err = null;
                        try {
                            long now = System.currentTimeMillis();
                            db.put("app", "KeyPlayer");
                            db.put("format", 1);
                            db.put("created", now);
                            db.put("prefs", prefsJson);
                            f = write(app, db.toString(), now);
                            if (f == null) err = "לא ניתן לכתוב לאחסון";
                            else {
                                Prefs.setBackupLast(app, now);
                                rotate(app);
                            }
                        } catch (Exception e) {
                            err = "הגיבוי נכשל";
                        }
                        finish(cb, f, err);
                    }
                });
            }
        });
    }

    private static void finish(final Library.Callback<Result> cb, File f, String err) {
        if (cb == null) return;
        final Result r = new Result();
        r.file = f;
        r.error = err;
        main.post(new Runnable() {
            @Override public void run() { cb.done(r); }
        });
    }

    private static File write(Context app, String text, long now) {
        String name = PREFIX + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date(now)) + ".json";
        File[] dirs = new File[]{dir(), fallbackDir(app)};
        for (File d : dirs) {
            if (d == null) continue;
            try {
                if (!d.isDirectory() && !d.mkdirs()) continue;
                File f = new File(d, name);
                FileOutputStream out = new FileOutputStream(f);
                try {
                    out.write(text.getBytes("UTF-8"));
                } finally {
                    out.close();
                }
                return f;
            } catch (IOException ignored) {
            } catch (RuntimeException ignored) {
            }
        }
        return null;
    }

    /** משאיר את N הגיבויים החדשים (Prefs.backupKeep). */
    private static void rotate(Context app) {
        int keep = Math.max(1, Prefs.backupKeep(app));
        List<File> all = list(app);
        for (int i = keep; i < all.size(); i++) {
            try {
                all.get(i).delete();
            } catch (RuntimeException ignored) {
            }
        }
    }

    /** גיבוי אוטומטי: אם ההגדרה פעילה והגיבוי האחרון ישן מהמחזור (יום/שבוע). נקרא מהפתיחה. */
    public static void maybeAuto(Context ctx) {
        Context app = ctx.getApplicationContext();
        int mode = Prefs.backupAuto(app);
        if (mode <= 0) return;
        long interval = mode == 1 ? 24L * 3600000L : 7L * 24L * 3600000L;
        if (System.currentTimeMillis() - Prefs.backupLast(app) < interval) return;
        create(app, null);
    }

    // ---------------------------------------------------------------- שחזור

    public static void restore(final Context ctx, final File file, final Library.Callback<RestoreResult> cb) {
        final Context app = ctx.getApplicationContext();
        io.execute(new Runnable() {
            @Override public void run() {
                JSONObject o = null;
                String err = null;
                try {
                    o = new JSONObject(readText(file));
                    if (!"KeyPlayer".equals(o.optString("app"))) err = "זה לא קובץ גיבוי של KeyPlayer";
                } catch (Exception e) {
                    err = "לא ניתן לקרוא את קובץ הגיבוי";
                }
                if (err != null) {
                    postRestore(cb, err, null, 0);
                    return;
                }
                final JSONObject data = o;
                main.post(new Runnable() {
                    @Override public void run() {
                        Library.get(app).importBackupData(data, new Library.Callback<int[]>() {
                            @Override public void done(int[] r) {
                                if (r == null) {
                                    postRestore(cb, "השחזור למסד נכשל", null, 0);
                                    return;
                                }
                                int prefsN = applyPrefs(app, data.optJSONObject("prefs"));
                                postRestore(cb, null, r, prefsN);
                            }
                        });
                    }
                });
            }
        });
    }

    private static void postRestore(final Library.Callback<RestoreResult> cb, String err, int[] r, int prefsN) {
        final RestoreResult out = new RestoreResult();
        out.error = err;
        if (r != null) {
            out.favorites = r[0];
            out.playlists = r[1];
            out.playlistSongs = r[2];
            out.plays = r[3];
            out.missing = r[4];
            out.prefs = prefsN;
        }
        main.post(new Runnable() {
            @Override public void run() { cb.done(out); }
        });
    }

    private static String readText(File f) throws IOException {
        InputStream in = new FileInputStream(f);
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            return new String(bos.toByteArray(), "UTF-8");
        } finally {
            in.close();
        }
    }
}