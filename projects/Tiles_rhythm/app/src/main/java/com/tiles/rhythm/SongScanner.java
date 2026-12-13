package com.tiles.rhythm;

import android.os.Environment;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;

/** Finds MIDI files on internal storage and the SD card. */
public class SongScanner {
    private static final int MAX_DEPTH = 7;
    private static final int MAX_FILES = 500;

    public static ArrayList<File> scan() {
        ArrayList<File> roots = new ArrayList<File>();
        try {
            roots.add(Environment.getExternalStorageDirectory());
        } catch (Exception ignored) {
        }
        File[] st = new File("/storage").listFiles();
        if (st != null) {
            for (File f : st) {
                if (f.isDirectory() && !f.getName().equals("self")) roots.add(f);
            }
        }
        roots.add(new File("/mnt/sdcard2"));
        roots.add(new File("/mnt/extSdCard"));
        roots.add(new File("/mnt/external_sd"));

        HashSet<String> seen = new HashSet<String>();
        ArrayList<File> out = new ArrayList<File>();
        for (File r : roots) {
            if (r != null && r.isDirectory()) walk(r, 0, out, seen);
        }
        Collections.sort(out, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                return a.getName().toLowerCase().compareTo(b.getName().toLowerCase());
            }
        });
        return out;
    }

    private static void walk(File dir, int depth, ArrayList<File> out, HashSet<String> seen) {
        if (depth > MAX_DEPTH || out.size() >= MAX_FILES) return;
        File[] list = dir.listFiles();
        if (list == null) return;
        for (File f : list) {
            if (out.size() >= MAX_FILES) return;
            String name = f.getName();
            if (f.isDirectory()) {
                if (name.startsWith(".") || name.equals("Android")) continue;
                walk(f, depth + 1, out, seen);
            } else {
                String low = name.toLowerCase();
                if ((low.endsWith(".mid") || low.endsWith(".midi") || low.endsWith(".kar"))
                        && f.length() >= 100 && f.length() <= 5L * 1024 * 1024) {
                    String key;
                    try {
                        key = f.getCanonicalPath();
                    } catch (Exception e) {
                        key = f.getAbsolutePath();
                    }
                    if (seen.add(key)) out.add(f);
                }
            }
        }
    }
}