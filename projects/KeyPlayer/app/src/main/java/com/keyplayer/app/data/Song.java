package com.keyplayer.app.data;

import android.database.Cursor;

/**
 * שיר אחד, כפי שהוא נשמר ב-songs. אובייקט קל לקריאה בלבד שעובר בין הספרייה, התור והמנוע.
 * id = songs._id (יציב בין סריקות). מחרוזת ריקה בשדה = לא ידוע; displayTitle/displayArtist מחליטים על הטקסט.
 */
public final class Song {
    public static final String COLUMNS =
            "_id, path, folder, file_name, title, artist, album, album_id, album_artist, genre, duration, track, year";

    public final long id;
    public final String path, folder, fileName, title, artist, album, albumArtist, genre;
    public final long albumId;
    public final int durationMs, track, year;

    public Song(long id, String path, String folder, String fileName, String title, String artist,
                String album, long albumId, String albumArtist, String genre,
                int durationMs, int track, int year) {
        this.id = id;
        this.path = path;
        this.folder = folder;
        this.fileName = fileName;
        this.title = title;
        this.artist = artist;
        this.album = album;
        this.albumId = albumId;
        this.albumArtist = albumArtist;
        this.genre = genre;
        this.durationMs = durationMs;
        this.track = track;
        this.year = year;
    }

    /** קורא שורה לפי סדר Song.COLUMNS. */
    public static Song fromCursor(Cursor c) {
        return new Song(c.getLong(0), s(c, 1), s(c, 2), s(c, 3), s(c, 4), s(c, 5), s(c, 6),
                c.getLong(7), s(c, 8), s(c, 9), c.getInt(10), c.getInt(11), c.getInt(12));
    }

    private static String s(Cursor c, int i) {
        String v = c.getString(i);
        return v == null ? "" : v;
    }

    /** שם השיר: התג, ואם אין, שם הקובץ בלי סיומת. */
    public String displayTitle() {
        if (title.length() > 0) return title;
        String n = fileName.length() > 0 ? fileName : path.substring(path.lastIndexOf('/') + 1);
        int dot = n.lastIndexOf('.');
        return dot > 0 ? n.substring(0, dot) : n;
    }

    public String displayArtist() {
        return artist.length() > 0 ? artist : "אמן לא ידוע";
    }

    public String displayAlbum() {
        return album.length() > 0 ? album : "אלבום לא ידוע";
    }
}