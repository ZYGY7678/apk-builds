package com.keyplayer.app.data;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

/**
 * מסד הספרייה. songs הוא המקור, שאר הטבלאות (אמנים, אלבומים, תיקיות, סגנונות, מלחינים)
 * נבנות מחדש מ-songs בסוף כל סריקה שהשתנה בה משהו.
 *
 * songs._id יציב בין סריקות (מזהה לפי path ולא נעשה בו שימוש חוזר, AUTOINCREMENT),
 * ולכן שלבים 8-9 (מועדפים, רשימות, ספירת השמעות) יכולים להפנות אליו.
 * מחרוזת ריקה בשדות אמן/אלבום/מלחין/סגנון = לא ידוע (התצוגה מחליטה על הטקסט).
 */
public final class LibraryDb extends SQLiteOpenHelper {
    private static final String NAME = "keyplayer.db";
    private static final int VERSION = 2;

    private static LibraryDb instance;

    public static synchronized LibraryDb get(Context c) {
        if (instance == null) instance = new LibraryDb(c.getApplicationContext());
        return instance;
    }

    private LibraryDb(Context c) {
        super(c, NAME, null, VERSION);
    }

    @Override
    public void onOpen(SQLiteDatabase db) {
        super.onOpen(db);
        // WAL: קריאות מה-UI לא נחסמות בזמן שסריקה כותבת. אם המכשיר לא תומך, ממשיכים בלעדיו.
        try {
            db.enableWriteAheadLogging();
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE songs ("
                + "_id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "media_id INTEGER NOT NULL DEFAULT 0,"
                + "path TEXT NOT NULL UNIQUE,"
                + "folder TEXT NOT NULL DEFAULT '',"
                + "file_name TEXT NOT NULL DEFAULT '',"
                + "title TEXT NOT NULL DEFAULT '',"
                + "artist TEXT NOT NULL DEFAULT '',"
                + "album TEXT NOT NULL DEFAULT '',"
                + "album_id INTEGER NOT NULL DEFAULT 0,"
                + "album_artist TEXT NOT NULL DEFAULT '',"
                + "composer TEXT NOT NULL DEFAULT '',"
                + "genre TEXT NOT NULL DEFAULT '',"
                + "duration INTEGER NOT NULL DEFAULT 0,"
                + "size INTEGER NOT NULL DEFAULT 0,"
                + "track INTEGER NOT NULL DEFAULT 0,"
                + "year INTEGER NOT NULL DEFAULT 0,"
                + "date_added INTEGER NOT NULL DEFAULT 0,"
                + "date_modified INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE INDEX songs_folder ON songs(folder)");
        db.execSQL("CREATE INDEX songs_artist ON songs(artist)");
        db.execSQL("CREATE INDEX songs_album ON songs(album, album_id)");
        db.execSQL("CREATE INDEX songs_genre ON songs(genre)");
        db.execSQL("CREATE INDEX songs_composer ON songs(composer)");
        db.execSQL("CREATE INDEX songs_added ON songs(date_added)");

        String people = "(name TEXT PRIMARY KEY, song_count INTEGER NOT NULL DEFAULT 0,"
                + " album_count INTEGER NOT NULL DEFAULT 0, duration INTEGER NOT NULL DEFAULT 0)";
        db.execSQL("CREATE TABLE artists " + people);
        db.execSQL("CREATE TABLE album_artists " + people);
        db.execSQL("CREATE TABLE composers " + people);

        db.execSQL("CREATE TABLE genres (name TEXT PRIMARY KEY, song_count INTEGER NOT NULL DEFAULT 0,"
                + " duration INTEGER NOT NULL DEFAULT 0)");

        db.execSQL("CREATE TABLE albums ("
                + "_id INTEGER PRIMARY KEY,"
                + "name TEXT NOT NULL,"
                + "artist TEXT NOT NULL DEFAULT '',"
                + "various INTEGER NOT NULL DEFAULT 0,"
                + "album_id INTEGER NOT NULL DEFAULT 0,"
                + "song_count INTEGER NOT NULL DEFAULT 0,"
                + "duration INTEGER NOT NULL DEFAULT 0,"
                + "year INTEGER NOT NULL DEFAULT 0,"
                + "UNIQUE(name, album_id))");

        // song_count/duration = ישירות בתיקייה; total_* = כולל כל תתי התיקיות; subfolder_count = תתי תיקיות ישירות
        db.execSQL("CREATE TABLE folders ("
                + "path TEXT PRIMARY KEY,"
                + "parent TEXT NOT NULL DEFAULT '',"
                + "name TEXT NOT NULL DEFAULT '',"
                + "song_count INTEGER NOT NULL DEFAULT 0,"
                + "duration INTEGER NOT NULL DEFAULT 0,"
                + "subfolder_count INTEGER NOT NULL DEFAULT 0,"
                + "total_songs INTEGER NOT NULL DEFAULT 0,"
                + "total_duration INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE INDEX folders_parent ON folders(parent)");

        // כוכב תיקייה מועדפת (שלב 6). בטבלה נפרדת כדי שבנייה מחדש של folders לא תמחק אותו.
        db.execSQL("CREATE TABLE folder_stars (path TEXT PRIMARY KEY)");

        createStatsTables(db);
    }

    /**
     * שלב 8: היסטוריית השמעה, ספירות ומועדפים. הטבלאות מפנות ל-songs._id ולכן שורדות סריקות מחדש.
     *  - play_log: שורה לכל השמעה שנספרה (חלונות זמן: 15/30/60/365 ימים...). נגזמת אחרי 400 יום.
     *  - song_stats: ספירה וזמן אחרון מצטברים לכל הזמן (לא נגזמת).
     *  - favorites: מועדפים (מקש 1 מחובר בשלב 9).
     */
    private static void createStatsTables(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS play_log ("
                + "_id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "song_id INTEGER NOT NULL,"
                + "played_at INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS play_log_time ON play_log(played_at)");
        db.execSQL("CREATE INDEX IF NOT EXISTS play_log_song ON play_log(song_id, played_at)");
        db.execSQL("CREATE TABLE IF NOT EXISTS song_stats ("
                + "song_id INTEGER PRIMARY KEY,"
                + "play_count INTEGER NOT NULL DEFAULT 0,"
                + "last_played INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE TABLE IF NOT EXISTS favorites ("
                + "song_id INTEGER PRIMARY KEY,"
                + "added_at INTEGER NOT NULL)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // שלבים מוסיפים טבלאות כאן עם CREATE TABLE IF NOT EXISTS, בלי למחוק את songs.
        if (oldVersion < 2) createStatsTables(db);   // שלב 8
    }
}
