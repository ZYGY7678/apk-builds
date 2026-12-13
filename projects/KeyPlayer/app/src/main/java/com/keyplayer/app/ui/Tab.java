package com.keyplayer.app.ui;

import com.keyplayer.app.ui.widget.IconView;

/** 9 פריטי הפס התחתון, לפי הסדר (מימין לשמאל במסך). stage = השלב שבו המסך נבנה באמת. */
public enum Tab {
    QUEUE("תורים", IconView.QUEUE, "10"),
    NOW_PLAYING("מנגן עכשיו", IconView.NOW, "4"),
    FOLDERS("תיקיות", IconView.FOLDER, "6"),
    ALBUMS("אלבומים", IconView.ALBUM, "7"),
    ARTISTS("אמנים", IconView.ARTIST, "7"),
    GENRES("סגנונות", IconView.GENRE, "8"),
    PLAYLISTS("רשימות השמעה", IconView.PLAYLIST, "8-9"),
    SEARCH("חיפוש", IconView.SEARCH, "12"),
    MORE("עוד", IconView.MORE, "13");

    public final String title;
    public final int icon;
    public final String stage;

    Tab(String title, int icon, String stage) {
        this.title = title;
        this.icon = icon;
        this.stage = stage;
    }
}