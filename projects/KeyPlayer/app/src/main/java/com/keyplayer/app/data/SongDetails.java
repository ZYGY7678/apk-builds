package com.keyplayer.app.data;

/** שלב 11: כל הפרטים על שיר אחד למסך "פרטי שיר" (השיר + שדות שאינם ב-Song + סטטיסטיקה). */
public final class SongDetails {
    public final Song song;
    public String composer = "";
    public long sizeBytes;
    public long addedSec;        // כפי ש-MediaStore נותן: שניות
    public long modifiedSec;
    public int playCount;
    public long lastPlayedMs;    // 0 = מעולם
    public boolean favorite;

    public SongDetails(Song song) {
        this.song = song;
    }
}