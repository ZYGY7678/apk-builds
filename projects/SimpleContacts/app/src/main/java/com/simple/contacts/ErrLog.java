package com.simple.contacts;

import android.os.Environment;
import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.io.RandomAccessFile;
import java.util.Date;

final class ErrLog {
    private static String lastKey;
    private static long lastTime;

    private ErrLog() {
    }

    static File file() {
        return new File(Environment.getExternalStorageDirectory(), "SimpleContacts-errors.txt");
    }

    static void log(Throwable t) {
        try {
            if (t == null) {
                return;
            }
            StackTraceElement[] st = t.getStackTrace();
            String key = t.toString() + (st != null && st.length > 0 ? st[0].toString() : "");
            long now = System.currentTimeMillis();
            synchronized (ErrLog.class) {
                if (key.equals(lastKey) && now - lastTime < 10000) {
                    return;
                }
                lastKey = key;
                lastTime = now;
            }
            File f = file();
            if (f.exists() && f.length() > 150000) {
                f.delete();
            }
            FileWriter w = new FileWriter(f, true);
            PrintWriter pw = new PrintWriter(w);
            pw.println("=== " + new Date() + " thread=" + Thread.currentThread().getName());
            t.printStackTrace(pw);
            pw.println();
            pw.flush();
            pw.close();
        } catch (Throwable x) {
        }
    }

    static String tail(int max) {
        try {
            File f = file();
            if (!f.exists()) {
                return "";
            }
            RandomAccessFile r = new RandomAccessFile(f, "r");
            long len = r.length();
            long start = Math.max(0L, len - max);
            r.seek(start);
            byte[] b = new byte[(int) (len - start)];
            r.readFully(b);
            r.close();
            return new String(b, "UTF-8");
        } catch (Throwable t) {
            return "";
        }
    }
}