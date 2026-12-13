package com.musicapp.app.models;

/**
 * שורה אחת בעץ התיקיות השטוח (Flat list) המוצג ב-ListView יחיד,
 * בדיוק כמו עץ תיקיות בסייר קבצים - עם רמת הזחה (level) לכל שורה.
 * שורה יכולה להיות תיקייה (עם חץ פתח/סגור) או שיר.
 */
public class TreeRow {
    public static final int TYPE_FOLDER = 0;
    public static final int TYPE_SONG = 1;

    public int type;
    public int level;

    // עבור TYPE_FOLDER
    public String folderPath;
    public boolean expanded;
    public int songCountDeep;

    // עבור TYPE_SONG
    public Song song;
    /** אינדקס של השיר הזה ברשימת "כל השירים הגלויים בעץ כרגע", לפי סדר התצוגה - לצורך המשך נגינה רציף */
    public int visibleSongIndex;

    public static TreeRow folder(String path, int level, boolean expanded, int songCountDeep) {
        TreeRow r = new TreeRow();
        r.type = TYPE_FOLDER;
        r.level = level;
        r.folderPath = path;
        r.expanded = expanded;
        r.songCountDeep = songCountDeep;
        return r;
    }

    public static TreeRow song(Song song, int level, int visibleSongIndex) {
        TreeRow r = new TreeRow();
        r.type = TYPE_SONG;
        r.level = level;
        r.song = song;
        r.visibleSongIndex = visibleSongIndex;
        return r;
    }
}
