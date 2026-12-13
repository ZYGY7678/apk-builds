package com.keyplayer.app.data;

/**
 * שלב 9: תוצאת פעולה על רשימה (יצירה, שינוי שם, הוספה, ייבוא, ייצוא).
 * status: OK / FAILED / EXISTS (שם תפוס) / BAD_NAME (שם ריק).
 * added = כמה שירים נוספו, skipped = כמה כבר היו ברשימה (בייבוא: כמה שורות בקובץ לא נמצאו בספרייה).
 * name = שם הרשימה (בייצוא: נתיב הקובץ שנכתב). message = הסבר קצר לכשל, אם יש.
 */
public final class PlaylistOp {
    public static final int OK = 1, FAILED = 0, EXISTS = -1, BAD_NAME = -2;

    public int status = FAILED;
    public long id = -1;
    public int added, skipped;
    public String name = "";
    public String message;
}