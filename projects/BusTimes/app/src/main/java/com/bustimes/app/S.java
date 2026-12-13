package com.bustimes.app;

import java.util.Calendar;

/** Language switch and small formatting helpers (times, dates, distances). */
public final class S {
    private S() {}

    /** true = English UI, false = Hebrew UI (default). */
    public static boolean EN = false;

    static final String[] WD_HE = {"ראשון", "שני", "שלישי", "רביעי", "חמישי", "שישי", "שבת"};
    static final String[] WD_EN = {"Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"};

    public static String L(String he, String en) {
        return EN ? en : he;
    }

    /** Days since 1970-01-01 for a civil date. */
    public static int civil(int y, int m, int d) {
        if (m <= 2) y--;
        int era = (y >= 0 ? y : y - 399) / 400;
        int yoe = y - era * 400;
        int doy = (153 * (m + (m > 2 ? -3 : 9)) + 2) / 5 + d - 1;
        int doe = yoe * 365 + yoe / 4 - yoe / 100 + doy;
        return era * 146097 + doe - 719468;
    }

    /** {year, month, day} for days since 1970-01-01. */
    public static int[] date(int z) {
        z += 719468;
        int era = (z >= 0 ? z : z - 146096) / 146097;
        int doe = z - era * 146097;
        int yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365;
        int y = yoe + era * 400;
        int doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
        int mp = (5 * doy + 2) / 153;
        int d = doy - (153 * mp + 2) / 5 + 1;
        int m = mp < 10 ? mp + 3 : mp - 9;
        return new int[]{m > 2 ? y : y + 1, m, d};
    }

    /** Day of week for days-since-epoch, 0 = Sunday. */
    public static int weekday(int days) {
        return (((days % 7) + 7) + 4) % 7;
    }

    public static int todayCivil() {
        Calendar c = Calendar.getInstance();
        return civil(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
    }

    public static String hm(int t) {
        t = ((t % 1440) + 1440) % 1440;
        StringBuilder b = new StringBuilder();
        if (t / 60 < 10) b.append('0');
        b.append(t / 60).append(':');
        if (t % 60 < 10) b.append('0');
        b.append(t % 60);
        return b.toString();
    }

    /** "5 min" while soon, otherwise the clock time. */
    public static String inMin(int t, int now) {
        int d = t - now;
        if (d <= 0) return L("עכשיו", "Now");
        if (d < 60) return d + L(" דק'", " min");
        return hm(t);
    }

    public static String meters(int m) {
        StringBuilder b = new StringBuilder();
        if (m < 1000) {
            b.append((m / 10) * 10).append(L(" מ'", " m"));
        } else {
            b.append(m / 1000).append('.').append((m / 100) % 10).append(L(" ק\"מ", " km"));
        }
        return b.toString();
    }

    public static String duration(int min) {
        if (min < 60) return min + L(" דק'", " min");
        return (min / 60) + L(" שע' ", " h ") + (min % 60) + L(" דק'", " min");
    }

    /** Hebrew text ends with a left-to-right mark so trailing digits / Latin text stay in place. */
    public static String cat(String a, String b) {
        return a + b;
    }
}