package com.tzintuk.auto;

import android.content.Context;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class LogFile {
    static synchronized void w(Context c, String m) {
        try {
            File f = new File(Recorder.dir(c), "log.txt");
            if (f.length() > 20000) f.delete();
            FileWriter fw = new FileWriter(f, true);
            fw.write(new SimpleDateFormat("dd/MM HH:mm:ss.SSS", Locale.US).format(new Date()) + " " + m + "\n");
            fw.close();
        } catch (Exception ignored) {}
    }

    static synchronized String tail(Context c) {
        try {
            File f = new File(Recorder.dir(c), "log.txt");
            if (!f.exists()) return "(אין רשומות)";
            char[] buf = new char[(int) f.length()];
            FileReader r = new FileReader(f);
            int n = r.read(buf);
            r.close();
            String s = new String(buf, 0, Math.max(n, 0));
            return s.length() > 3500 ? s.substring(s.length() - 3500) : s;
        } catch (Exception e) {
            return "(שגיאה בקריאת היומן)";
        }
    }
}