package com.keyplayer.app.util;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** עיצוב מספרים, משכים, גדלים ותאריכים לתצוגה. */
public final class Fmt {
    private Fmt() {}

    public static String count(long n) {
        return String.format(Locale.US, "%,d", n);
    }

    /** m:ss או h:mm:ss. */
    public static String duration(long ms) {
        long total = Math.max(0, ms) / 1000;
        long h = total / 3600;
        long m = (total % 3600) / 60;
        long s = total % 60;
        if (h > 0) return String.format(Locale.US, "%d:%02d:%02d", h, m, s);
        return String.format(Locale.US, "%d:%02d", m, s);
    }

    public static String size(long bytes) {
        if (bytes < 1024) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024) return String.format(Locale.US, "%.0f KB", kb);
        double mb = kb / 1024.0;
        if (mb < 1024) return String.format(Locale.US, "%.1f MB", mb);
        return String.format(Locale.US, "%.2f GB", mb / 1024.0);
    }

    public static String dateTime(long ms) {
        return new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(new Date(ms));
    }

    /** עוטף נתיב/טקסט לועזי כך שיוצג משמאל לימין בתוך טקסט RTL. */
    public static String ltr(String s) {
        return "\u202A" + s + "\u202C";
    }
}