package com.keyplayer.app.data;

/** שלב 9: רשימת השמעה של המשתמש (שורה מטבלת playlists + ספירה ומשך של השירים שעדיין בספרייה). */
public final class PlaylistInfo {
    public final long id;
    public final String name;
    public final int songCount;
    public final long duration;

    public PlaylistInfo(long id, String name, int songCount, long duration) {
        this.id = id;
        this.name = name;
        this.songCount = songCount;
        this.duration = duration;
    }
}