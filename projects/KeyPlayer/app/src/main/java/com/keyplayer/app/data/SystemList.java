package com.keyplayer.app.data;

/** שלב 8: רשימות המערכת. usesTime = יש להן מסנן זמן בצ'יפים. */
public enum SystemList {
    FAVORITES("מועדפים", false),
    ADDED("נוספו לאחרונה", true),
    RECENT("התנגנו לאחרונה", true),
    MOST("הכי מושמעים", true),
    UNPLAYED("לא הושמעו", true);

    public final String title;
    public final boolean usesTime;

    SystemList(String title, boolean usesTime) {
        this.title = title;
        this.usesTime = usesTime;
    }

    /** מפתח לשמירת מיון ומסנן זמן. */
    public String key() { return "sys_" + name().toLowerCase(); }
}