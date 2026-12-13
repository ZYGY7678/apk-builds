package com.keyplayer.app.data;

/** שלב 7: אמן / אמן אלבום / מלחין. kind לפי הקבועים. name ריק = לא ידוע (רק באמנים). */
public final class PersonInfo {
    public static final int ARTISTS = 0, ALBUM_ARTISTS = 1, COMPOSERS = 2;

    public String name = "";
    public int songCount, albumCount;
    public long duration;

    public String displayName() { return name.length() > 0 ? name : "אמן לא ידוע"; }

    /** שם העמודה ב-songs לפי סוג. */
    public static String column(int kind) {
        return kind == ALBUM_ARTISTS ? "album_artist" : (kind == COMPOSERS ? "composer" : "artist");
    }

    /** שם הטבלה המסכמת לפי סוג. */
    public static String table(int kind) {
        return kind == ALBUM_ARTISTS ? "album_artists" : (kind == COMPOSERS ? "composers" : "artists");
    }
}