package com.keyplayer.app.data;

import com.keyplayer.app.util.SearchText;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * שלב 12: אינדקס חיפוש בזיכרון (שירים, תיקיות, אמנים, אלבומים). נבנה פעם אחת ברקע אחרי טעינת הספרייה
 * (הנרמול כבד יחסית), ואז כל הקלדה היא רק בדיקת contains על מחרוזות מוכנות.
 *
 * התאמה: כל המילים של השאילתה חייבות להופיע (בכל מקום בטקסט, בלי תלות בסדר). דירוג: שם שמתחיל במילה הראשונה,
 * אחר כך שם שאחת מילותיו מתחילה בה, ואז כל השאר; בתוך אותה דרגה לפי שם. בהגדרת התעלמות מ-An/A/The
 * המילה הזאת נשמטת מתחילת השאילתה (כשיש אחריה עוד מילים) והמיון מתעלם ממנה בתחילת השם.
 */
public final class SearchIndex {
    private static final class Entry<T> {
        final T item;
        final String hay;    // כל השדות המחפשים, מנורמלים
        final String name;   // השם הראשי, מנורם
        final String bare;   // אותו שם בלי An/A/The בהתחלה

        Entry(T item, String hay, String name) {
            this.item = item;
            this.hay = hay;
            this.name = name;
            this.bare = SearchText.stripArticle(name);
        }
    }

    private static final class Hit<T> {
        final T item;
        final int tier;
        final String key;

        Hit(T item, int tier, String key) {
            this.item = item;
            this.tier = tier;
            this.key = key;
        }
    }

    /** תוצאות שאילתה. כל רשימה כבר מדורגת. */
    public static final class Result {
        public final ArrayList<Song> songs = new ArrayList<Song>();
        public final ArrayList<FolderInfo> folders = new ArrayList<FolderInfo>();
        public final ArrayList<PersonInfo> artists = new ArrayList<PersonInfo>();
        public final ArrayList<AlbumInfo> albums = new ArrayList<AlbumInfo>();

        public int total() { return songs.size() + folders.size() + artists.size() + albums.size(); }
    }

    private final ArrayList<Entry<Song>> songs = new ArrayList<Entry<Song>>();
    private final ArrayList<Entry<FolderInfo>> folders = new ArrayList<Entry<FolderInfo>>();
    private final ArrayList<Entry<PersonInfo>> artists = new ArrayList<Entry<PersonInfo>>();
    private final ArrayList<Entry<AlbumInfo>> albums = new ArrayList<Entry<AlbumInfo>>();

    private SearchIndex() {}

    /** בונה אינדקס. כבד: לקרוא מתהליכון רקע. */
    public static SearchIndex build(List<Song> s, List<FolderInfo> f, List<PersonInfo> p, List<AlbumInfo> a) {
        SearchIndex ix = new SearchIndex();
        for (Song x : s) {
            String name = SearchText.norm(x.displayTitle());
            String hay = SearchText.norm(x.displayTitle() + " " + x.artist + " " + x.album + " "
                    + x.albumArtist + " " + x.fileName);
            ix.songs.add(new Entry<Song>(x, hay, name));
        }
        for (FolderInfo x : f) {
            String name = SearchText.norm(x.displayName());
            ix.folders.add(new Entry<FolderInfo>(x, name, name));
        }
        for (PersonInfo x : p) {
            if (x.name.length() == 0) continue;   // "אמן לא ידוע" לא ניתן לחיפוש
            String name = SearchText.norm(x.name);
            ix.artists.add(new Entry<PersonInfo>(x, name, name));
        }
        for (AlbumInfo x : a) {
            String name = SearchText.norm(x.name);
            String hay = SearchText.norm(x.name + " " + (x.various ? "" : x.artist));
            ix.albums.add(new Entry<AlbumInfo>(x, hay, name));
        }
        return ix;
    }

    public int songCount() { return songs.size(); }

    /**
     * מריץ שאילתה. שאילתה ריקה (או בלי אותיות/ספרות) מחזירה תוצאה ריקה.
     * ignoreArticles: משמיט An/A/The מתחילת השאילתה, וממיין בלי המילה בתחילת השם.
     */
    public Result query(String raw, boolean ignoreArticles) {
        Result r = new Result();
        String[] tokens = SearchText.tokens(SearchText.norm(raw));
        if (tokens.length == 0) return r;
        if (ignoreArticles && tokens.length > 1 && SearchText.isArticle(tokens[0])) {
            String[] rest = new String[tokens.length - 1];
            System.arraycopy(tokens, 1, rest, 0, rest.length);
            tokens = rest;
        }
        r.songs.addAll(match(songs, tokens, ignoreArticles));
        r.folders.addAll(match(folders, tokens, ignoreArticles));
        r.artists.addAll(match(artists, tokens, ignoreArticles));
        r.albums.addAll(match(albums, tokens, ignoreArticles));
        return r;
    }

    private static <T> ArrayList<T> match(List<Entry<T>> src, String[] tokens, boolean noArticle) {
        ArrayList<Hit<T>> hits = new ArrayList<Hit<T>>();
        String first = tokens[0];
        String wordFirst = " " + first;
        for (int i = 0; i < src.size(); i++) {
            Entry<T> e = src.get(i);
            boolean ok = true;
            for (int k = 0; k < tokens.length; k++) {
                if (!e.hay.contains(tokens[k])) {
                    ok = false;
                    break;
                }
            }
            if (!ok) continue;
            String n = noArticle ? e.bare : e.name;
            int tier = n.startsWith(first) ? 0 : (n.contains(wordFirst) ? 1 : 2);
            hits.add(new Hit<T>(e.item, tier, n));
        }
        Collections.sort(hits, new Comparator<Hit<T>>() {
            @Override public int compare(Hit<T> a, Hit<T> b) {
                if (a.tier != b.tier) return a.tier - b.tier;
                return a.key.compareTo(b.key);
            }
        });
        ArrayList<T> out = new ArrayList<T>(hits.size());
        for (int i = 0; i < hits.size(); i++) out.add(hits.get(i).item);
        return out;
    }
}