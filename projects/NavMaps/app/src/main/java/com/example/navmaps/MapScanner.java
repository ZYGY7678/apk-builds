package com.example.navmaps;

import android.content.Context;
import android.os.Environment;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** סורק את כל המכשיר (כולל כרטיס חיצוני) אחר קבצי .map. */
public final class MapScanner {
    private MapScanner() {}

    public interface Cancel { boolean cancelled(); }

    public static List<File> scan(Context c, Cancel cancel) {
        List<File> roots = new ArrayList<File>();
        roots.add(Environment.getExternalStorageDirectory());
        for (String p : new String[]{"/storage", "/sdcard", "/mnt", "/removable", "/ext_card"}) roots.add(new File(p));
        try {
            File[] ext = c.getExternalFilesDirs(null);
            if (ext != null) for (File f : ext) {
                if (f == null) continue;
                String s = f.getAbsolutePath();
                int i = s.indexOf("/Android/data");
                roots.add(i > 0 ? new File(s.substring(0, i)) : f);
            }
        } catch (Throwable ignored) {}
        List<File> out = new ArrayList<File>();
        Set<String> seen = new HashSet<String>();
        for (File r : roots) walk(r, 0, out, seen, cancel);
        return out;
    }

    private static void walk(File d, int depth, List<File> out, Set<String> seen, Cancel cancel) {
        if (d == null || depth > 8 || cancel.cancelled()) return;
        String key;
        try { key = d.getCanonicalPath(); } catch (Throwable t) { return; }
        if (!seen.add(key)) return;
        File[] l = d.listFiles();
        if (l == null) return;
        for (File f : l) {
            if (cancel.cancelled()) return;
            if (f.isDirectory()) {
                String n = f.getName();
                if (n.startsWith(".") && !n.equals(".")) continue;
                walk(f, depth + 1, out, seen, cancel);
            } else if (f.getName().toLowerCase().endsWith(".map") && f.length() > 1024) {
                out.add(f);
            }
        }
    }
}