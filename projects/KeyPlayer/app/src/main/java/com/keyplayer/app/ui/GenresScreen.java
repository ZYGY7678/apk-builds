package com.keyplayer.app.ui;

import android.view.ViewGroup;

import com.keyplayer.app.data.GenreInfo;
import com.keyplayer.app.data.Library;
import com.keyplayer.app.data.ScanResult;
import com.keyplayer.app.data.Song;
import com.keyplayer.app.util.KeyAction;

import java.util.Collections;
import java.util.List;

/**
 * שלב 8: כרטיסיית סגנונות. שתי רמות:
 *  1. GENRES: רשימת הסגנונות (GenreListView, מיון וחיפוש).
 *  2. SONGS: שירי הסגנון (SongListView, מפתח מיון genre_songs).
 * Back יורד רמה והפוקוס חוזר לסגנון שיצאנו ממנו. סריקה שהסתיימה עם שינוי טוענת מחדש את הרמות הפתוחות.
 */
public class GenresScreen extends BaseScreen {
    private static final int GENRES = 0, SONGS = 1;

    private final MainActivity host;
    private final GenreListView genres;
    private final SongListView songs;

    private int level = GENRES;
    private GenreInfo genre;
    private boolean loaded;
    private int token;

    private final Library.Listener libListener = new Library.Listener() {
        @Override public void onScanProgress(String phase, int done, int total) {}

        @Override public void onScanFinished(ScanResult r) {
            if (!loaded || r.error != null || !r.changed()) return;
            loadGenres(false);
            if (level == SONGS) loadSongs(false);
        }
    };

    public GenresScreen(MainActivity host) {
        super(host, Tab.GENRES);
        this.host = host;
        genres = new GenreListView(host, "genres", new GenreListView.Opener() {
            @Override public void onOpen(GenreInfo g) { openGenre(g); }
        });
        songs = new SongListView(host, "genre_songs");
        songs.setEmptyText("אין שירים");
        songs.setVisibility(GONE);
        addView(genres, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        addView(songs, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    // ---------------------------------------------------------------- טעינה

    private void loadGenres(final boolean focus) {
        final int t = ++token;
        Library.get(host).loadGenres(new Library.Callback<List<GenreInfo>>() {
            @Override public void done(List<GenreInfo> list) {
                if (t != token) return;
                genres.setGenres(list);
                if (focus && level == GENRES) genres.focusDefault();
            }
        });
    }

    private void loadSongs(final boolean focus) {
        final GenreInfo g = genre;
        if (g == null) return;
        Library.get(host).loadSongsOfGenre(g.name, new Library.Callback<List<Song>>() {
            @Override public void done(List<Song> list) {
                if (genre != g || level != SONGS) return;
                songs.setSongs(list);
                if (focus) songs.focusDefault();
            }
        });
    }

    // ---------------------------------------------------------------- ניווט בין רמות

    private void openGenre(GenreInfo g) {
        genre = g;
        songs.setSongs(Collections.<Song>emptyList());
        setLevel(SONGS);
        loadSongs(true);
    }

    private void setLevel(int l) {
        level = l;
        genres.setVisibility(l == GENRES ? VISIBLE : GONE);
        songs.setVisibility(l == SONGS ? VISIBLE : GONE);
        host.refreshTitle(this);
        host.refreshSoftKeys();
    }

    // ---------------------------------------------------------------- חוזה BaseScreen

    @Override
    public String title() {
        return level == SONGS && genre != null ? genre.displayName() : "סגנונות";
    }

    @Override
    public String softCenter() { return level == SONGS ? "נגן" : "פתח"; }

    @Override
    public boolean capturesTyping() {
        return level == SONGS ? songs.capturesTyping() : genres.capturesTyping();
    }

    @Override
    public String[] extraOptions() { return level == SONGS ? new String[]{songs.artLabel()} : null; }

    @Override
    public void onExtraOption(int index) {
        if (level == SONGS) songs.toggleArt();
    }

    @Override
    public boolean onAction(KeyAction a) {
        return level == SONGS ? songs.handleAction(a) : genres.handleAction(a);
    }

    @Override
    public boolean onBack() {
        if (level == SONGS) {
            if (songs.onBack()) return true;
            GenreInfo was = genre;
            genre = null;
            setLevel(GENRES);
            genres.selectGenre(was == null ? null : was.name);
            return true;
        }
        return genres.onBack();
    }

    @Override
    public void onShow() {
        if (!loaded) {
            loaded = true;
            loadGenres(true);
        } else {
            super.onShow();
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Library.get(host).addListener(libListener);
    }

    @Override
    protected void onDetachedFromWindow() {
        Library.get(host).removeListener(libListener);
        super.onDetachedFromWindow();
    }
}