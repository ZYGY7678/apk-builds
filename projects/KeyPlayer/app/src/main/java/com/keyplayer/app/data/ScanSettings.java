package com.keyplayer.app.data;

import android.content.Context;

import java.io.File;
import java.util.HashMap;
import java.util.List;

/**
 * צילום של הגדרות הסריקה לתחילת סריקה אחת. לא בטוח לשימוש בין תהליכונים (נוצר ונצרך בתהליכון הסריקה).
 * ההתאמה של תיקיות נעשית גם לפי הנתיב הגולמי וגם לפי הנתיב הקנוני, כי ב-MediaStore לפעמים
 * מופיע כינוי אחר לאותו אחסון (/sdcard מול /storage/emulated/0).
 */
public final class ScanSettings {
    public final List<String> includes;
    public final List<String> excludes;
    public final boolean skipSmall;
    public final int minSizeKb;
    public final int minDurSec;
    public final boolean allAudio;

    private final HashMap<String, String> canonCache = new HashMap<String, String>();
    private final HashMap<String, Boolean> allowCache = new HashMap<String, Boolean>();

    private ScanSettings(Context c) {
        includes = Prefs.scanIncludes(c);
        excludes = Prefs.scanExcludes(c);
        skipSmall = Prefs.skipSmall(c);
        minSizeKb = Prefs.minSizeKb(c);
        minDurSec = Prefs.minDurationSec(c);
        allAudio = Prefs.allAudio(c);
    }

    public static ScanSettings load(Context c) {
        return new ScanSettings(c);
    }

    /** האם הנתיב (תיקייה) נמצא בתוך התיקייה dir או שווה לה. */
    public static boolean under(String path, String dir) {
        if (path == null || dir == null || dir.length() == 0) return false;
        if (path.equals(dir)) return true;
        return path.startsWith(dir.endsWith("/") ? dir : dir + "/");
    }

    public String canon(String path) {
        String c = canonCache.get(path);
        if (c == null) {
            try {
                c = new File(path).getCanonicalPath();
            } catch (Exception e) {
                c = path;
            }
            canonCache.put(path, c);
        }
        return c;
    }

    private boolean matches(String folder, String dir) {
        if (under(folder, dir)) return true;
        return under(canon(folder), canon(dir));
    }

    /** האם שירים שנמצאים בתיקייה הזאת (או מתחתיה) צריכים להיכנס לספרייה לפי תיקיות לסריקה / מוחרגות. */
    public boolean folderAllowed(String folder) {
        Boolean cached = allowCache.get(folder);
        if (cached != null) return cached.booleanValue();
        boolean ok = true;
        if (!includes.isEmpty()) {
            ok = false;
            for (String d : includes) {
                if (matches(folder, d)) {
                    ok = true;
                    break;
                }
            }
        }
        if (ok) {
            for (String d : excludes) {
                if (matches(folder, d)) {
                    ok = false;
                    break;
                }
            }
        }
        allowCache.put(folder, Boolean.valueOf(ok));
        return ok;
    }

    /** "אל תכלול קבצים קטנים". */
    public boolean tooSmall(long sizeBytes, long durationMs) {
        if (!skipSmall) return false;
        if (minSizeKb > 0 && sizeBytes < minSizeKb * 1024L) return true;
        if (minDurSec > 0 && durationMs < minDurSec * 1000L) return true;
        return false;
    }
}