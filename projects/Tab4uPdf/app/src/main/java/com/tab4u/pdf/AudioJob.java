package com.tab4u.pdf;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.MediaStore;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/** מוריד שיר אחד מיוטיוב ושומר ב-Download/Tab4U/<זמר>/<שיר>/ . רץ ברקע (לא על ה-UI thread). */
final class AudioJob {

    static final int OK = 0, SKIPPED = 1, NOT_FOUND = 2, FAILED = 3;

    static final class Result {
        int code;
        String msg = "";
    }

    private AudioJob() { }

    /** מוחק את "אקורדים לפסנתר" (ואת "לשיר" שבא אחריו) ומנקה מפרידים מהקצוות. */
    static String songName(String title) {
        String s = title == null ? "" : title;
        s = s.replaceAll("(אקורדים\\s+לפסנתר|אקורדים|לפסנתר)(\\s+לשיר)?", " ");
        s = s.replaceAll("[\\\\/:*?\"<>|\\r\\n\\t]+", " ");
        s = s.replaceAll("\\s+", " ");
        s = s.replaceAll("^[\\s\\-–—:|,.]+|[\\s\\-–—:|,.]+$", "");
        return s.trim();
    }

    static Result run(Context ctx, String title, String artist, String rel, YouTube.Cancel cancel) {
        Result r = new Result();
        ContentResolver cr = ctx.getContentResolver();
        Uri uri = null;
        File tmp = null;
        String name = songName(title);
        try {
            if (name.isEmpty()) {
                r.code = FAILED;
                r.msg = "שם ריק: " + title;
                return r;
            }
            if (!rel.endsWith("/")) rel = rel + "/";

            // כבר הורד? (בתיקיית השיר, או בתיקיית הזמר מהמבנה הישן — ואז מעביר לתיקיית השיר)
            if (findId(cr, rel, name + ".m4a", name + ".webm", name + ".mp3", name + ".ogg") >= 0
                    || adoptLegacy(cr, rel, name)) {
                r.code = SKIPPED;
                return r;
            }

            String query = name;
            if (artist != null && !artist.isEmpty() && !name.contains(artist)) query += " " + artist;

            String id = findVideo(ctx, query);
            if (id == null) {
                r.code = NOT_FOUND;
                r.msg = name;
                return r;
            }
            if (cancel.isCancelled()) throw new Exception("בוטל");

            YtDlp.Result got = fetch(ctx, id, cancel);
            tmp = got.file;

            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Downloads.DISPLAY_NAME, name + "." + got.ext);
            cv.put(MediaStore.Downloads.MIME_TYPE, got.mime);
            cv.put(MediaStore.Downloads.RELATIVE_PATH, rel);
            cv.put(MediaStore.Downloads.IS_PENDING, 1);
            uri = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
            if (uri == null) throw new Exception("לא ניתן ליצור קובץ");

            OutputStream out = cr.openOutputStream(uri);
            long n = 0;
            InputStream in = new FileInputStream(tmp);
            try {
                byte[] buf = new byte[64 * 1024];
                int rd;
                while ((rd = in.read(buf)) != -1) {
                    out.write(buf, 0, rd);
                    n += rd;
                }
            } finally {
                in.close();
                out.close();
            }
            if (n < 50 * 1024) throw new Exception("קובץ קטן מדי (" + n + " בתים)");

            ContentValues done = new ContentValues();
            done.put(MediaStore.Downloads.IS_PENDING, 0);
            cr.update(uri, done, null, null);
            r.code = OK;
            return r;
        } catch (Exception e) {
            if (uri != null) {
                try { cr.delete(uri, null, null); } catch (Exception ignored) { }
            }
            r.code = FAILED;
            r.msg = name + ": " + e.getMessage();
            return r;
        } finally {
            if (tmp != null) tmp.delete();
        }
    }

    // ---------- חיפוש: זוכר איזו שיטה עבדה ----------

    private static String findVideo(Context ctx, String query) throws Exception {
        int pref = Memo.get(ctx, "search", 0); // 0 לא ידוע, 1 דף תוצאות, 2 yt-dlp
        boolean proven = pref != 0;
        int[] order = proven ? new int[]{pref} : new int[]{1, 2};
        Exception last = null;
        for (int m : order) {
            try {
                String id = (m == 1) ? YouTube.search(query) : YtDlp.search(ctx, query);
                Memo.put(ctx, "search", m);
                return id; // null = לא נמצא (לא כשלון)
            } catch (Exception e) {
                last = e;
                if (proven) Memo.fail(ctx, "search", 0);
            }
        }
        throw last;
    }

    // ---------- הורדה: זוכר איזו שיטה עבדה ----------

    private static YtDlp.Result fetch(Context ctx, String id, YouTube.Cancel cancel) throws Exception {
        int pref = Memo.get(ctx, "dl", 0); // 0 לא ידוע, 1 yt-dlp, 2 יוטיוב ישיר
        boolean proven = pref != 0;
        int[] order = proven ? new int[]{pref} : new int[]{1, 2};
        StringBuilder errs = new StringBuilder();
        for (int m : order) {
            try {
                YtDlp.Result res = (m == 1) ? YtDlp.download(ctx, id, cancel) : viaInnerTube(ctx, id, cancel);
                Memo.put(ctx, "dl", m);
                return res;
            } catch (Exception e) {
                if (cancel.isCancelled()) throw e;
                if (errs.length() > 0) errs.append(" | ");
                errs.append(m == 1 ? "yt-dlp: " : "ישיר: ").append(e.getMessage());
                if (proven) Memo.fail(ctx, "dl", 0);
            }
        }
        throw new Exception(errs.toString());
    }

    /** הורדה ישירה דרך יוטיוב (גיבוי). זוכר איזה לקוח הצליח. */
    private static YtDlp.Result viaInnerTube(Context ctx, String id, YouTube.Cancel cancel) throws Exception {
        int pref = Memo.get(ctx, "client", -1);
        int cnt = YouTube.clientCount();
        boolean proven = pref >= 0 && pref < cnt;
        int[] order;
        if (proven) order = new int[]{pref};
        else {
            order = new int[cnt];
            for (int i = 0; i < cnt; i++) order[i] = i;
        }
        File dir = new File(ctx.getCacheDir(), "ytdl");
        dir.mkdirs();
        Exception last = null;
        for (int ci : order) {
            File f = null;
            try {
                YouTube.Stream s = YouTube.resolve(id, ci);
                f = new File(dir, id + "." + s.ext);
                FileOutputStream fo = new FileOutputStream(f);
                long n;
                try {
                    n = YouTube.download(s, fo, cancel);
                } finally {
                    fo.close();
                }
                if (n < 50 * 1024) throw new Exception("קובץ קטן מדי (" + n + " בתים)");
                Memo.put(ctx, "client", ci);
                YtDlp.Result r = new YtDlp.Result();
                r.file = f;
                r.mime = s.mime;
                r.ext = s.ext;
                return r;
            } catch (Exception e) {
                if (f != null) f.delete();
                if (cancel.isCancelled()) throw e;
                last = e;
                if (proven) Memo.fail(ctx, "client", -1);
            }
        }
        throw last;
    }

    // ---------- בדיקת קיום והעברה ----------

    /** מחזיר _ID של קובץ ב-Downloads לפי נתיב ואחד מהשמות, או -1. */
    static long findId(ContentResolver cr, String rel, String... names) {
        Cursor c = null;
        try {
            StringBuilder sel = new StringBuilder(MediaStore.Downloads.RELATIVE_PATH + "=? AND (");
            String[] args = new String[names.length + 1];
            args[0] = rel;
            for (int i = 0; i < names.length; i++) {
                if (i > 0) sel.append(" OR ");
                sel.append(MediaStore.Downloads.DISPLAY_NAME).append("=?");
                args[i + 1] = names[i];
            }
            sel.append(")");
            c = cr.query(MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    new String[]{MediaStore.Downloads._ID}, sel.toString(), args, null);
            return (c != null && c.moveToFirst()) ? c.getLong(0) : -1;
        } catch (Exception e) {
            return -1;
        } finally {
            if (c != null) c.close();
        }
    }

    /** האם כבר יש PDF של השיר בתיקיית השיר. */
    static boolean pdfExists(ContentResolver cr, String rel, String song) {
        return findId(cr, rel, song + ".pdf") >= 0;
    }

    private static String parentRel(String rel) {
        String r = rel.endsWith("/") ? rel.substring(0, rel.length() - 1) : rel;
        int i = r.lastIndexOf('/');
        return i < 0 ? "" : r.substring(0, i + 1);
    }

    /** קובץ שמע ממבנה ישן (ישירות בתיקיית הזמר) — מעביר לתיקיית השיר. true אם נמצא. */
    private static boolean adoptLegacy(ContentResolver cr, String rel, String name) {
        String parent = parentRel(rel);
        if (parent.isEmpty()) return false;
        long id = findId(cr, parent, name + ".m4a", name + ".webm", name + ".mp3", name + ".ogg");
        if (id < 0) return false;
        try {
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Downloads.RELATIVE_PATH, rel);
            cr.update(ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id), cv, null, null);
        } catch (Exception ignored) { }
        return true;
    }
}