package com.keyplayer.app.service;

import android.content.Context;

import com.keyplayer.app.data.Library;
import com.keyplayer.app.data.Song;

import java.util.concurrent.CopyOnWriteArrayList;

/**
 * שלב 16: האם השיר הנוכחי מועדף. משותף להתראה, לווידג'טים ולמסך הנעילה.
 * הערך נקרא מהמסד ברקע ומתעדכן בכל החלפת שיר ובכל שינוי מועדפים (Library.StatsListener).
 * כל הקריאות והמאזינים בתהליכון הראשי.
 */
public final class FavState {
    private static long songId = -1L;
    private static boolean fav;
    private static final CopyOnWriteArrayList<Runnable> LISTENERS = new CopyOnWriteArrayList<Runnable>();

    private FavState() {}

    public static boolean isFav(Song s) {
        return s != null && s.id == songId && fav;
    }

    public static void addListener(Runnable r) {
        if (!LISTENERS.contains(r)) LISTENERS.add(r);
    }

    static void attach(final PlaybackEngine engine, final Context app) {
        engine.addListener(new PlaybackEngine.Listener() {
            @Override public void onSongChanged(Song s) { sync(app, s); }

            @Override public void onQueueChanged() {
                Song s = engine.current();
                if (s == null && songId != -1L) sync(app, null);
            }
        });
        Library.get(app).addStatsListener(new Library.StatsListener() {
            @Override public void onStatsChanged() { sync(app, engine.current()); }
        });
        sync(app, engine.current());
    }

    static void sync(Context app, Song s) {
        if (s == null) {
            boolean changed = songId != -1L || fav;
            songId = -1L;
            fav = false;
            if (changed) fire();
            return;
        }
        final long id = s.id;
        Library.get(app).isFavorite(id, new Library.Callback<Boolean>() {
            @Override public void done(Boolean v) {
                if (v == null) return;
                boolean nv = v.booleanValue();
                boolean changed = songId != id || fav != nv;
                songId = id;
                fav = nv;
                if (changed) fire();
            }
        });
    }

    private static void fire() {
        for (Runnable r : LISTENERS) {
            try {
                r.run();
            } catch (RuntimeException ignored) {
            }
        }
    }
}