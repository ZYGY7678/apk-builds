package com.tab4u.pdf;

import android.content.Context;

import com.yausername.youtubedl_android.YoutubeDL;
import com.yausername.youtubedl_android.YoutubeDLRequest;
import com.yausername.youtubedl_android.YoutubeDLResponse;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;

/**
 * כלי ההורדה: yt-dlp האמיתי (מוטמע באפליקציה). מקבל קישור מדויק לסרטון ומוריד אליו את השמע.
 * זוכר איזו הגדרה הצליחה ומשתמש רק בה. אם נכשל — מעדכן את yt-dlp פעם אחת ומנסה שוב.
 */
final class YtDlp {

    private static final String[] VARIANTS = {
            "youtube:player_client=default,android_vr",
            "youtube:player_client=android_vr",
            "youtube:player_client=ios,tv"
    };

    private static boolean inited = false;
    private static boolean updated = false;

    private YtDlp() { }

    static final class Result {
        File file;
        String mime, ext;
    }

    static synchronized void init(Context ctx) throws Exception {
        if (inited) return;
        YoutubeDL.getInstance().init(ctx);
        inited = true;
    }

    /** מעדכן את yt-dlp (פעם אחת בכל הרצה). */
    static synchronized void update(Context ctx) {
        if (updated) return;
        updated = true;
        try {
            YoutubeDL y = YoutubeDL.getInstance();
            for (Method m : y.getClass().getMethods()) {
                if (!m.getName().equals("updateYoutubeDL")) continue;
                Class<?>[] pt = m.getParameterTypes();
                if (pt.length == 1) {
                    m.invoke(y, ctx);
                    return;
                }
                if (pt.length == 2) {
                    Object ch = null;
                    for (String fn : new String[]{"_STABLE", "STABLE"}) {
                        try { ch = pt[1].getField(fn).get(null); break; } catch (Exception ignored) { }
                    }
                    if (ch == null) continue;
                    m.invoke(y, ctx, ch);
                    return;
                }
            }
        } catch (Exception ignored) { }
    }

    /** הורדת שמע מקישור מדויק של סרטון. */
    static Result download(Context ctx, String videoId, YouTube.Cancel cancel) throws Exception {
        init(ctx);
        int pref = Memo.get(ctx, "ytvar", -1);
        try {
            return tryVariants(ctx, videoId, cancel, pref);
        } catch (Exception first) {
            if (cancel.isCancelled() || updated) throw first;
            update(ctx);
            return tryVariants(ctx, videoId, cancel, pref);
        }
    }

    private static Result tryVariants(Context ctx, String id, YouTube.Cancel cancel, int pref) throws Exception {
        boolean proven = pref >= 0 && pref < VARIANTS.length;
        int[] order = proven ? new int[]{pref} : new int[]{0, 1, 2};
        Exception last = null;
        for (int v : order) {
            try {
                Result r = run(ctx, id, VARIANTS[v], cancel);
                Memo.put(ctx, "ytvar", v);
                return r;
            } catch (Exception e) {
                if (cancel.isCancelled()) throw e;
                last = e;
                if (proven) Memo.fail(ctx, "ytvar", -1);
            }
        }
        throw last;
    }

    private static Result run(Context ctx, String videoId, String clientArg, YouTube.Cancel cancel) throws Exception {
        File dir = new File(ctx.getCacheDir(), "ytdl");
        dir.mkdirs();
        File[] old = dir.listFiles();
        if (old != null) for (File f : old) if (f.getName().startsWith(videoId)) f.delete();

        String url = "https://www.youtube.com/watch?v=" + videoId; // הקישור המדויק לשיר
        YoutubeDLRequest req = new YoutubeDLRequest(url);
        req.addOption("-f", "bestaudio[ext=m4a]/bestaudio");
        req.addOption("--no-playlist");
        req.addOption("--no-part");
        req.addOption("--no-mtime");
        req.addOption("--no-warnings");
        req.addOption("--extractor-args", clientArg);
        req.addOption("-o", dir.getAbsolutePath() + "/" + videoId + ".%(ext)s");
        YoutubeDLResponse resp = YoutubeDL.getInstance().execute(req);
        if (cancel.isCancelled()) throw new Exception("בוטל");

        File[] fs = dir.listFiles();
        File found = null;
        if (fs != null) for (File f : fs) {
            if (f.getName().startsWith(videoId + ".") && !f.getName().endsWith(".part")) { found = f; break; }
        }
        if (found == null) {
            String o = resp == null ? "" : String.valueOf(resp.getErr());
            throw new Exception("yt-dlp לא יצר קובץ " + o);
        }
        Result r = new Result();
        r.file = found;
        String n = found.getName().toLowerCase();
        if (n.endsWith(".m4a") || n.endsWith(".mp4")) { r.mime = "audio/mp4"; r.ext = "m4a"; }
        else if (n.endsWith(".webm")) { r.mime = "audio/webm"; r.ext = "webm"; }
        else if (n.endsWith(".mp3")) { r.mime = "audio/mpeg"; r.ext = "mp3"; }
        else if (n.endsWith(".opus") || n.endsWith(".ogg")) { r.mime = "audio/ogg"; r.ext = "ogg"; }
        else { r.mime = "audio/mp4"; r.ext = "m4a"; }
        return r;
    }

    /** חיפוש דרך yt-dlp. מחזיר videoId, null אם לא נמצא, וזורק שגיאה אם החיפוש עצמו נכשל. */
    static String search(Context ctx, String query) throws Exception {
        init(ctx);
        YoutubeDLRequest req = new YoutubeDLRequest("ytsearch5:" + query);
        req.addOption("--flat-playlist");
        req.addOption("--no-warnings");
        req.addOption("--print", "%(id)s|%(duration)s");
        YoutubeDLResponse resp = YoutubeDL.getInstance().execute(req);
        String out = resp == null ? "" : resp.getOut();
        if (out == null || out.trim().isEmpty()) throw new IOException("yt-dlp: אין תוצאות חיפוש");
        String first = null;
        for (String line : out.split("\n")) {
            String[] p = line.trim().split("\\|");
            if (p.length == 0 || p[0].length() != 11) continue;
            if (first == null) first = p[0];
            try {
                double d = Double.parseDouble(p[1]);
                if (d >= 60 && d <= 15 * 60) return p[0];
            } catch (Exception ignored) { }
        }
        return first;
    }
}