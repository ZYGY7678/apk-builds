package com.keyplayer.app.util;

/**
 * כל הפעולות שמקשים יכולים להפעיל. הטבלה היא המפרט הקבוע של הפרויקט.
 * key = התווית שמוצגת למשתמש, stage = השלב שבו הפעולה מחוברת באמת.
 */
public enum KeyAction {
    // מקשי שליטה בשיר
    FAVORITE("1", "הוספה/הסרה ממועדפים", 9),
    VOLUME_UP("2", "הגברת עוצמה", 3),
    ADD_TO_PLAYLIST("3", "הוספה לרשימת השמעה", 9),
    PREVIOUS("4", "שיר קודם", 3),
    PLAY_PAUSE("5", "נגן / עצור", 3),
    NEXT("6", "שיר הבא", 3),
    SEEK_BACK("7", "אחורה כמה שניות", 3),
    VOLUME_DOWN("8", "הנמכת עוצמה", 3),
    SEEK_FORWARD("9", "קדימה כמה שניות", 3),
    SEARCH("0", "חיפוש", 12),
    SELECT_TOGGLE("*", "סימון פריט", 11),
    GO_NOW_PLAYING("#", "מסך הנגן", 1),

    // ניווט
    UP("", "למעלה", 1),
    DOWN("", "למטה", 1),
    LEFT("", "שמאלה", 1),
    RIGHT("", "ימינה", 1),
    OK("", "בחירה", 1),
    OK_LONG("", "לחיצה ארוכה", 1),
    OPTIONS("", "אפשרויות", 1),
    BACK("", "חזרה", 1);

    public final String key;
    public final String label;
    public final int stage;

    KeyAction(String key, String label, int stage) {
        this.key = key;
        this.label = label;
        this.stage = stage;
    }

    /** פעולת ניגון/ספרייה (מקשי 0-9, *, #) ולא ניווט. */
    public boolean isPlayerKey() {
        return key.length() > 0;
    }
}