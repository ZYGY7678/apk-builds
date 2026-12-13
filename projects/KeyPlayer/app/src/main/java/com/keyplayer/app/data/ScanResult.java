package com.keyplayer.app.data;

/** תוצאת סריקה אחת. נבנה בתהליכון הסריקה ונקרא ב-UI אחרי שהסריקה הסתיימה. */
public final class ScanResult {
    public static final String ERR_NO_PERMISSION = "NO_PERMISSION";

    public String error;          // null = הצליח
    public int mediaRows;         // שורות שחזרו מ-MediaStore
    public int excluded;          // סוננו: תיקייה מוחרגת / לא ברשימת תיקיות הסריקה
    public int small;             // סוננו: קובץ קטן
    public int missing;           // סוננו: הקובץ לא קיים בפועל
    public int added, updated, removed;
    public int offline;           // שירים מאחסון שלא מחובר: נשמרו במסד ולא נמחקו
    public int total;             // שירים בספרייה אחרי הסריקה
    public int deepFound = -1;    // סריקה עמוקה: קבצים שלא היו ב-MediaStore (-1 = לא בוצעה)
    public long ms;
    public long time = System.currentTimeMillis();

    public boolean changed() {
        return added + updated + removed > 0;
    }

    public int filtered() {
        return excluded + small + missing;
    }

    public String errorText() {
        if (error == null) return "";
        if (ERR_NO_PERMISSION.equals(error)) return "אין הרשאת גישה לאחסון";
        return error;
    }

    /** סיכום קריא (גם נשמר ב-Prefs להצגה אחרי הפעלה מחדש). */
    public String summary() {
        if (error != null) return errorText();
        StringBuilder sb = new StringBuilder();
        sb.append("ב-MediaStore: ").append(mediaRows);
        sb.append("\nסוננו: ").append(filtered());
        sb.append(" (מוחרגים ").append(excluded);
        sb.append(", קטנים ").append(small);
        sb.append(", קבצים חסרים ").append(missing).append(")");
        sb.append("\nנוספו ").append(added);
        sb.append(" · עודכנו ").append(updated);
        sb.append(" · הוסרו ").append(removed);
        if (offline > 0) sb.append("\nמאחסון לא מחובר נשמרו: ").append(offline);
        if (deepFound >= 0) sb.append("\nחיפוש עמוק: נשלחו לסריקה ").append(deepFound).append(" קבצים");
        sb.append("\nנמשך ").append(ms / 1000).append(".").append((ms % 1000) / 100).append(" שנ'");
        return sb.toString();
    }
}