package com.keyplayer.app.data;

/** שלב 8: סגנון אחד מטבלת genres. name ריק = לא ידוע. */
public final class GenreInfo {
    public String name = "";
    public int songCount;
    public long duration;

    public String displayName() { return name.length() > 0 ? name : "סגנון לא ידוע"; }
}