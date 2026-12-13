package com.keyplayer.app.ui;

import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.keyplayer.app.data.AlbumInfo;
import com.keyplayer.app.data.Library;
import com.keyplayer.app.data.PersonInfo;
import com.keyplayer.app.data.Prefs;
import com.keyplayer.app.data.ScanResult;
import com.keyplayer.app.data.Song;
import com.keyplayer.app.util.Dp;
import com.keyplayer.app.util.KeyAction;

import java.util.Collections;
import java.util.List;

/**
 * שלב 7: כרטיסיית אמנים. צ'יפים בראש: אמנים / אמני אלבום / מלחינים (הבחירה נשמרת). שלוש רמות:
 *  1. PEOPLE: רשימת האנשים (PeopleListView, מיון וחיפוש).
 *  2. ALBUMS: האלבומים של האיש שנבחר (AlbumBrowser, עם צ'יפ "כל השירים").
 *  3. SONGS: שירי אלבום, או כל שירי האיש (SongListView, מפתח מיון artist_songs).
 * Back יורד רמה אחת, והפוקוס חוזר לפריט שיצאנו ממנו.
 */
public class ArtistsScreen extends BaseScreen {
    private static final int PEOPLE = 0, ALBUMS = 1, SONGS = 2;
    private static final String[] KIND_NAMES = {"אמנים", "אמני אלבום", "מלחינים"};

    private final MainActivity host;
    private LinearLayout kindBar;
    private TextView[] kindChips;
    private PeopleListView people;
    private AlbumBrowser albums;
    private SongListView songs;

    private int level = PEOPLE;
    private int kind;
    private PersonInfo person;
    private AlbumInfo album;      // באלבום פתוח; null = כל השירים של האיש
    private boolean loaded;
    private int token;

    private final Library.Listener libListener = new Library.Listener() {
        @Override public void onScanProgress(String phase, int done, int total) {}

        @Override public void onScanFinished(ScanResult r) {
            if (!loaded || r.error != null || !r.changed()) return;
            loadPeople(false);
            if (level >= ALBUMS) loadAlbums(false);
            if (level == SONGS) loadSongs(false);
        }
    };

    public ArtistsScreen(MainActivity host) {
        super(host, Tab.ARTISTS);
        this.host = host;
        kind = Prefs.peopleKind(host);
        if (kind < 0 || kind > 2) kind = 0;

        kindBar = new LinearLayout(host);
        kindBar.setOrientation(LinearLayout.HORIZONTAL);
        kindBar.setPadding(Dp.px(6), Dp.px(4), Dp.px(6), 0);
        kindChips = new TextView[3];
        for (int i = 0; i < 3; i++) {
            final int k = i;
            TextView t = new TextView(host);
            t.setText(KIND_NAMES[i]);
            t.setFocusable(true);
            t.setClickable(true);
            t.setTextSize(12);
            t.setGravity(Gravity.CENTER);
            t.setSingleLine(true);
            t.setPadding(Dp.px(4), 0, Dp.px(4), 0);
            t.setBackground(Theme.focusBackground());
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { selectKind(k); }
            });
            kindChips[i] = t;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Dp.px(32), 1f);
            lp.setMargins(Dp.px(2), Dp.px(2), Dp.px(2), Dp.px(2));
            kindBar.addView(t, lp);
        }
        updateKindChips();
        addView(kindBar, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        people = new PeopleListView(host, "people", new PeopleListView.Opener() {
            @Override public void onOpen(PersonInfo p) { openPerson(p); }
        });
        people.setKind(kind);
        albums = new AlbumBrowser(host, "person_albums", new AlbumBrowser.Opener() {
            @Override public void onOpen(AlbumInfo a) { openAlbum(a); }
        });
        albums.setAllSongsAction("כל השירים", new Runnable() {
            @Override public void run() { openAllSongs(); }
        });
        albums.setEmptyText("אין אלבומים");
        songs = new SongListView(host, "artist_songs");
        songs.setEmptyText("אין שירים");
        albums.setVisibility(GONE);
        songs.setVisibility(GONE);
        addView(people, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        addView(albums, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        addView(songs, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private void updateKindChips() {
        for (int i = 0; i < 3; i++) {
            boolean on = i == kind;
            kindChips[i].setTextColor(on ? Theme.accent : Theme.text);
            kindChips[i].setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
    }

    private void selectKind(int k) {
        if (k == kind) return;
        kind = k;
        Prefs.setPeopleKind(host, k);
        updateKindChips();
        people.setKind(k);
        people.setPeople(Collections.<PersonInfo>emptyList());
        loadPeople(false);
        host.refreshTitle(this);
    }

    // ---------------------------------------------------------------- טעינה

    private void loadPeople(final boolean focus) {
        final int t = ++token;
        final int k = kind;
        Library.get(host).loadPeople(k, new Library.Callback<List<PersonInfo>>() {
            @Override public void done(List<PersonInfo> list) {
                if (t != token || k != kind) return;
                people.setPeople(list);
                if (focus && level == PEOPLE) people.focusDefault();
            }
        });
    }

    private void loadAlbums(final boolean focus) {
        final PersonInfo p = person;
        if (p == null) return;
        Library.get(host).loadAlbumsOfPerson(kind, p.name, new Library.Callback<List<AlbumInfo>>() {
            @Override public void done(List<AlbumInfo> list) {
                if (person != p) return;
                albums.setAlbums(list);
                if (focus && level == ALBUMS) albums.focusDefault();
            }
        });
    }

    private void loadSongs(final boolean focus) {
        final PersonInfo p = person;
        if (p == null) return;
        final AlbumInfo a = album;
        Library.Callback<List<Song>> cb = new Library.Callback<List<Song>>() {
            @Override public void done(List<Song> list) {
                if (person != p || album != a || level != SONGS) return;
                songs.setSongs(list);
                if (focus) songs.focusDefault();
            }
        };
        if (a != null) Library.get(host).loadSongsOfAlbum(a.name, a.albumId, cb);
        else Library.get(host).loadSongsOfPerson(kind, p.name, cb);
    }

    // ---------------------------------------------------------------- ניווט בין רמות

    private void openPerson(PersonInfo p) {
        person = p;
        album = null;
        albums.setAlbums(Collections.<AlbumInfo>emptyList());
        setLevel(ALBUMS);
        loadAlbums(true);
    }

    private void openAlbum(AlbumInfo a) {
        album = a;
        songs.setSongs(Collections.<Song>emptyList());
        setLevel(SONGS);
        loadSongs(true);
    }

    private void openAllSongs() {
        album = null;
        songs.setSongs(Collections.<Song>emptyList());
        setLevel(SONGS);
        loadSongs(true);
    }

    private void setLevel(int l) {
        level = l;
        kindBar.setVisibility(l == PEOPLE ? VISIBLE : GONE);
        people.setVisibility(l == PEOPLE ? VISIBLE : GONE);
        albums.setVisibility(l == ALBUMS ? VISIBLE : GONE);
        songs.setVisibility(l == SONGS ? VISIBLE : GONE);
        host.refreshTitle(this);
        host.refreshSoftKeys();
    }

    // ---------------------------------------------------------------- חוזה BaseScreen

    @Override
    public String title() {
        if (level == PEOPLE || person == null) return KIND_NAMES[kind];
        if (level == ALBUMS) return person.displayName();
        return album != null ? album.displayName() : "כל השירים";
    }

    @Override
    public String softCenter() { return level == SONGS ? "נגן" : "פתח"; }

    @Override
    public boolean capturesTyping() {
        if (level == PEOPLE) return people.capturesTyping();
        return level == ALBUMS ? albums.capturesTyping() : songs.capturesTyping();
    }

    @Override
    public String[] extraOptions() { return level == SONGS ? new String[]{songs.artLabel()} : null; }

    @Override
    public void onExtraOption(int index) {
        if (level == SONGS) songs.toggleArt();
    }

    @Override
    public boolean onAction(KeyAction a) {
        if (level == SONGS) return songs.handleAction(a);
        if (level == ALBUMS) return albums.handleAction(a);
        View f = findFocus();
        if (f != null && isKindChip(f)) {
            switch (a) {
                case LEFT:
                case RIGHT:
                    return ChipNav.move(kindChips, f, a == KeyAction.LEFT);
                case OK:
                    f.performClick();
                    return true;
                case OK_LONG:
                    return true;
                default:
                    return false;
            }
        }
        return people.handleAction(a);
    }

    private boolean isKindChip(View v) {
        for (TextView t : kindChips) if (t == v) return true;
        return false;
    }

    @Override
    public boolean onBack() {
        if (level == SONGS) {
            if (songs.onBack()) return true;
            AlbumInfo was = album;
            album = null;
            setLevel(ALBUMS);
            albums.selectAlbum(was);
            return true;
        }
        if (level == ALBUMS) {
            if (albums.onBack()) return true;
            PersonInfo was = person;
            person = null;
            setLevel(PEOPLE);
            people.selectPerson(was == null ? null : was.name);
            return true;
        }
        return people.onBack();
    }

    @Override
    public void onShow() {
        if (!loaded) {
            loaded = true;
            loadPeople(true);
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