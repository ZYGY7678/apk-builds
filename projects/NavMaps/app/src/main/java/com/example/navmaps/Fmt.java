package com.example.navmaps;

import android.content.Context;

import java.util.Locale;

/** עיצוב מרחקים, מהירויות וזמנים לפי יחידות המדידה שנבחרו. */
public final class Fmt {
    private Fmt() {}

    /** מרחק לתצוגה, למשל "250 מ׳" או "3.4 ק״מ". */
    public static String dist(Context c, double m) {
        if (Prefs.imperial(c)) {
            double ft = m * 3.28084, mi = m / 1609.344;
            if (mi < 0.1) return Math.max(50, Math.round(ft / 50.0) * 50) + " רגל";
            return (mi >= 10 ? String.valueOf(Math.round(mi)) : String.format(Locale.US, "%.1f", mi)) + " מייל";
        }
        if (m < 1000) return Math.max(10, Math.round(m / 10.0) * 10) + " מ׳";
        double km = m / 1000.0;
        return (km >= 10 ? String.valueOf(Math.round(km)) : String.format(Locale.US, "%.1f", km)) + " ק״מ";
    }

    /** מרחק להקראה בקול. */
    public static String distSpeech(Context c, double m) {
        if (Prefs.imperial(c)) {
            double ft = m * 3.28084, mi = m / 1609.344;
            if (mi < 0.1) return Math.max(50, Math.round(ft / 50.0) * 50) + " רגל";
            return (mi >= 10 ? String.valueOf(Math.round(mi)) : String.format(Locale.US, "%.1f", mi)) + " מייל";
        }
        if (m < 1000) return Math.max(10, Math.round(m / 10.0) * 10) + " מטר";
        double km = m / 1000.0;
        return (km >= 10 ? String.valueOf(Math.round(km)) : String.format(Locale.US, "%.1f", km)) + " קילומטר";
    }

    public static String speedUnit(Context c) { return Prefs.imperial(c) ? "mph" : "קמ״ש"; }

    public static int speedValue(Context c, double kmh) {
        return (int) Math.round(Prefs.imperial(c) ? kmh / 1.609344 : kmh);
    }

    public static String duration(double sec) {
        long min = Math.max(1, Math.round(sec / 60.0));
        if (min < 60) return min + " דק׳";
        long h = min / 60, m = min % 60;
        return m == 0 ? h + " שע׳" : h + " שע׳ " + m + " דק׳";
    }
}