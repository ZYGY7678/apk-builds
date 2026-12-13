package com.keyplayer.app.data;

/**
 * שלב 6: תיקייה אחת מטבלת folders. songCount/duration = שירים ישירים בתיקייה,
 * totalSongs/totalDuration = כולל כל תתי התיקיות. label = שם אחסון בשורש (אחסון פנימי / כרטיס SD), אחרת null.
 */
public final class FolderInfo {
    public String path = "";
    public String parent = "";
    public String name = "";
    public String label;
    public int songCount, subfolderCount, totalSongs;
    public long duration, totalDuration;
    public boolean starred;

    public String displayName() {
        if (label != null && label.length() > 0) return label;
        if (name.length() > 0) return name;
        return path;
    }
}