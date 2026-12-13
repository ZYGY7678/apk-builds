package com.keyplayer.app.data;

import java.util.Calendar;

/**
 * שלב 8: מסנני זמן לרשימות מערכת (צ'יפים). הסדר קבוע ונשמר ב-Prefs לפי אינדקס.
 * "חודש" = מתחילת החודש הקלנדרי הנוכחי. "שבוע" = 7 הימים האחרונים. השאר = N ימים אחורה מעכשיו.
 */
public final class TimeFilter {
    private TimeFilter() {}

    public static final String[] LABELS = {"כל הזמן", "365 ימים", "60 ימים", "30 ימים", "15 ימים", "חודש", "שבוע"};
    private static final int[] DAYS = {0, 365, 60, 30, 15, -1, 7};
    private static final long DAY_MS = 24L * 60 * 60 * 1000;

    public static int count() { return LABELS.length; }

    /** תחילת התקופה במילישניות. 0 = בלי הגבלה. */
    public static long cutoffMs(int index) {
        if (index <= 0 || index >= DAYS.length) return 0;
        int d = DAYS[index];
        if (d > 0) return System.currentTimeMillis() - d * DAY_MS;
        Calendar c = Calendar.getInstance();
        c.set(Calendar.DAY_OF_MONTH, 1);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }
}