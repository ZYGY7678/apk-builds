package com.bustimes.app;

import android.content.Context;
import android.os.Environment;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;

/** Finds bus.dat / israel.map on the phone (memory card first), falling back to the copy bundled in the app. */
public final class DataFiles {
    private DataFiles() {}

    static final String[] SUBDIRS = {"", "Bus", "bus", "BusTimes", "Maps", "maps", "Download", "Downloads",
            "download", "Documents", "Others", "Other", "data"};

    /** Root folders worth looking into. */
    public static ArrayList<File> roots(Context c) {
        ArrayList<File> r = new ArrayList<File>();
        File ext = c.getExternalFilesDir(null);
        if (ext != null) r.add(ext);
        try {
            File sd = Environment.getExternalStorageDirectory();
            if (sd != null) r.add(sd);
        } catch (Throwable t) {
            // ignore
        }
        String[] fixed = {"/sdcard", "/mnt/sdcard", "/mnt/extSdCard", "/mnt/sdcard2", "/mnt/external_sd",
                "/storage/sdcard1", "/storage/extSdCard", "/storage/external_SD", "/mnt/m_external_sd"};
        for (int i = 0; i < fixed.length; i++) r.add(new File(fixed[i]));
        File st = new File("/storage");
        File[] kids = st.listFiles();
        if (kids != null) {
            for (int i = 0; i < kids.length; i++) {
                if (kids[i].isDirectory()) r.add(kids[i]);
            }
        }
        return r;
    }

    /**
     * @param saved  the path remembered from the last run (may be empty)
     * @param asset  name of a bundled asset to copy as a last resort (null = none)
     */
    public static String find(Context c, String name, String saved, String asset) {
        if (saved != null && saved.length() > 0 && new File(saved).isFile()) return saved;
        ArrayList<File> roots = roots(c);
        for (int i = 0; i < roots.size(); i++) {
            for (int k = 0; k < SUBDIRS.length; k++) {
                File f = SUBDIRS[k].length() == 0 ? new File(roots.get(i), name) : new File(new File(roots.get(i), SUBDIRS[k]), name);
                if (f.isFile() && f.length() > 0) return f.getPath();
            }
        }
        if (asset != null) {
            String p = copyAsset(c, asset);
            if (p != null) return p;
        }
        File inner = new File(c.getFilesDir(), name);
        if (inner.isFile()) return inner.getPath();
        return null;
    }

    /** Copies assets/name into the private files folder (once, or again if the bundled file changed). */
    public static String copyAsset(Context c, String name) {
        File out = new File(c.getFilesDir(), name);
        long want = -1;
        try {
            want = c.getAssets().openFd(name).getLength();
        } catch (IOException e) {
            // compressed or missing: handled below
        }
        if (out.isFile() && want > 0 && out.length() == want) return out.getPath();
        InputStream in = null;
        OutputStream os = null;
        try {
            in = c.getAssets().open(name);
            File tmp = new File(c.getFilesDir(), name + ".tmp");
            os = new FileOutputStream(tmp);
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
            os.close();
            os = null;
            in.close();
            in = null;
            if (out.exists()) out.delete();
            if (!tmp.renameTo(out)) return null;
            return out.getPath();
        } catch (IOException e) {
            return out.isFile() ? out.getPath() : null;
        } finally {
            if (in != null) try { in.close(); } catch (IOException e) { /* ignore */ }
            if (os != null) try { os.close(); } catch (IOException e) { /* ignore */ }
        }
    }
}