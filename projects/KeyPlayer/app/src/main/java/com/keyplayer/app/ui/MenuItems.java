package com.keyplayer.app.ui;

import android.content.Context;

import com.keyplayer.app.data.Prefs;

/**
 * שלב 14: פריטי תפריט שאפשר להציג/להסתיר (הגדרות > ממשק > פריטים בתפריטים).
 * כל פריט = {מפתח, תווית}. "אודות KeyPlayer" בתפריט האפשרויות ו"פרטי שיר" בתפריט שיר אינם ברשימה בכוונה:
 * הם תמיד מוצגים, כך שתפריט אף פעם לא נשאר ריק.
 */
final class MenuItems {
    private MenuItems() {}

    /** תפריט אפשרויות (מקש רך שמאלי). */
    static final String[][] OPTIONS = {
            {"opt_scan", "סרוק ספרייה"},
            {"opt_settings", "הגדרות"},
            {"opt_eq", "אקולייזר"},
            {"opt_sleep", "טיימר שינה"},
            {"opt_theme", "מעבר מצב יום / לילה"}
    };

    /** תפריט שיר (OK ארוך על שורה), הפריטים הכלליים. */
    static final String[][] SONG = {
            {"song_next", "נגן אחרי הנוכחי"},
            {"song_curq", "הוסף לתור הנוכחי"},
            {"song_q", "הוסף לתור…"},
            {"song_pl", "הוסף לרשימת השמעה"},
            {"song_fav", "מועדף: הוסף / הסר"},
            {"song_move", "העבר לתיקייה"},
            {"song_share", "שתף"},
            {"song_del", "מחק לצמיתות"},
            {"song_preview", "תצוגה מקדימה (שלב 17)"},
            {"song_tags", "ערוך תגיות (שלב 17)"},
            {"song_cut", "חותך אודיו (שלב 17)"},
            {"song_ring", "הגדר כרינגטון (שלב 17)"},
            {"song_speed", "מהירות וגובה צליל (שלב 17)"}
    };

    static boolean hidden(Context c, String key) {
        return Prefs.hiddenItems(c).contains(key);
    }
}