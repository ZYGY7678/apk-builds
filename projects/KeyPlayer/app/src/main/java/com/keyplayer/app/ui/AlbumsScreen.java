package com.keyplayer.app.ui;

import com.keyplayer.app.data.AlbumInfo;
import com.keyplayer.app.data.Library;
import com.keyplayer.app.data.ScanResult;
import com.keyplayer.app.data.Song;
import com.keyplayer.app.util.KeyAction;

import java.util.List;

/**
 * שלב 7: כרטיסיית אלבומים. רמה 1: AlbumBrowser (גריד תמונות או רשימה). רמה 2: שירי האלבום ב-SongListView
 * (מפתח מיון album_songs). Back מהשירים חוזר לאלבומים והפוקוס על האלבום שיצאנו ממנו.
 * נטען בהצגה הראשונה, ונטען מחדש כשסריקה הסתיימה עם שינוי.
 */
public class AlbumsScreen extends BaseScreen {
    private final MainActivity host;
    private AlbumBrowser albums;
    private SongListView songs;
    private AlbumInfo open;      // האלבום הפתוח (null = רמת האלבומים)
    private boolean loaded;
    private int token;

    private final Library.Listener libListener = new Library.Listener() {
        @Override public void onScanProgress(String phase, int done, int total) {}

        @Override public void onScanFinished(ScanResult r) {
            if (loaded && r.error == null && r.changed()) {
                loadAlbums(false);
                if (open != null) loadSongs(false);
            }
        }
    };

    public AlbumsScreen(MainActivity host) {
        super(host, Tab.ALBUMS);
        this.host = host;
        albums = new AlbumBrowser(host, "albums", new AlbumBrowser.Opener() {
            @Override public void onOpen(AlbumInfo a) { openAlbum(a); }
        });
        albums.setEmptyText("הספרייה ריקה · סרוק דרך אפשרויות");
        songs = new SongListView(host, "album_songs");
        songs.setEmptyText("אין שירים באלבום");
        songs.setVisibility(GONE);
        addView(albums, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
        addView(songs, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private void loadAlbums(final boolean focus) {
        final int t = ++token;
        Library.get(host).loadAlbums(new Library.Callback<List<AlbumInfo>>() {
            @Override public void done(List<AlbumInfo> list) {
                if (t != token) return;
                albums.setAlbums(list);
                if (focus && open == null) albums.focusDefault();
            }
        });
    }

    private void loadSongs(final boolean focus) {
        final AlbumInfo a = open;
        if (a == null) return;
        Library.get(host).loadSongsOfAlbum(a.name, a.albumId, new Library.Callback<List<Song>>() {
            @Override public void done(List<Song> list) {
                if (open != a) return;
                songs.setSongs(list);
                if (focus) songs.focusDefault();
            }
        });
    }

    private void openAlbum(AlbumInfo a) {
        open = a;
        albums.setVisibility(GONE);
        songs.setVisibility(VISIBLE);
        songs.setSongs(java.util.Collections.<Song>emptyList());
        loadSongs(true);
        host.refreshTitle(this);
        host.refreshSoftKeys();
    }

    private void closeAlbum() {
        AlbumInfo was = open;
        open = null;
        songs.setVisibility(GONE);
        albums.setVisibility(VISIBLE);
        albums.selectAlbum(was);
        host.refreshTitle(this);
        host.refreshSoftKeys();
    }

    @Override
    public String title() { return open != null ? open.displayName() : tab.title; }

    @Override
    public String softCenter() { return open != null ? "נגן" : "פתח"; }

    @Override
    public boolean capturesTyping() { return open != null ? songs.capturesTyping() : albums.capturesTyping(); }

    @Override
    public String[] extraOptions() { return open != null ? new String[]{songs.artLabel()} : null; }

    @Override
    public void onExtraOption(int index) {
        if (open != null) songs.toggleArt();
    }

    @Override
    public boolean onAction(KeyAction a) {
        return open != null ? songs.handleAction(a) : albums.handleAction(a);
    }

    @Override
    public boolean onBack() {
        if (open != null) {
            if (songs.onBack()) return true;
            closeAlbum();
            return true;
        }
        return albums.onBack();
    }

    @Override
    public void onShow() {
        if (!loaded) {
            loaded = true;
            loadAlbums(true);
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