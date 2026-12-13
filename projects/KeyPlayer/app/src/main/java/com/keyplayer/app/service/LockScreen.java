package com.keyplayer.app.service;

import android.annotation.TargetApi;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.MediaMetadataRetriever;
import android.media.RemoteControlClient;
import android.media.session.MediaSession;
import android.os.Build;

import com.keyplayer.app.data.Prefs;
import com.keyplayer.app.data.Song;
import com.keyplayer.app.util.AlbumArt;

/**
 * שלב 16: בקרת מסך נעילה.
 *  - API 19-20: RemoteControlClient (כפתורי קודם/נגן/הבא, שם שיר, אמן, אלבום, תמונה, וסרגל התקדמות עם דילוג
 *    אם Prefs.lockSeek פעיל). נרשם רק כשיש תור ו-Prefs.lockControls פעיל. הכפתורים מגיעים ל-MediaButtonReceiver
 *    הקיים (שלב 15) ומשם ל-MediaButtons.
 *  - API 21+: מסך הנעילה הוא ההתראה (NotificationFactory), וכאן רק מעדכנים את המטא-דאטה של ה-MediaSession
 *    (שם, אמן, תמונה; מוצג גם בבלוטוס ובמסך הנעילה של גרסאות חדשות).
 * הכול בתהליכון הראשי.
 */
public final class LockScreen {
    private static LockScreen instance;

    static synchronized void attach(PlaybackEngine engine, Context app) {
        if (instance == null) instance = new LockScreen(engine, app);
    }

    /** אחרי שינוי הגדרה. */
    public static void refresh() {
        LockScreen i = instance;
        if (i != null) {
            i.metaKey = "";
            i.update();
        }
    }

    private static final int ART_PX = 360;

    private final PlaybackEngine engine;
    private final Context app;
    private Rcc rcc;
    private long artSongId = -1L;
    private Bitmap art;
    private String metaKey = "";

    private LockScreen(PlaybackEngine engine, Context app) {
        this.engine = engine;
        this.app = app;
        engine.addListener(new PlaybackEngine.Listener() {
            @Override public void onSongChanged(Song s) { update(); }

            @Override public void onStateChanged(boolean playing) { update(); }

            @Override public void onQueueChanged() { update(); }
        });
    }

    private Bitmap artFor(Song s) {
        if (s == null || !Prefs.lockArt(app)) return null;
        if (s.id == artSongId) return art;
        final long id = s.id;
        final boolean[] sync = {true};
        AlbumArt.load(app, s, ART_PX, new AlbumArt.Callback() {
            @Override public void done(long songId, Bitmap b) {
                Song cur = engine.current();
                if (cur == null || cur.id != id) return;
                artSongId = id;
                art = b;
                if (!sync[0]) {
                    metaKey = "";
                    update();
                }
            }
        });
        sync[0] = false;
        return s.id == artSongId ? art : null;
    }

    private void update() {
        Song s = engine.current();
        Bitmap a = artFor(s);
        String key = s == null ? "-" : s.id + ":" + (a != null);
        boolean metaChanged = !key.equals(metaKey);
        metaKey = key;
        if (Build.VERSION.SDK_INT >= 21) {
            if (metaChanged) Modern.meta(MediaButtons.sessionObject(), s, a);
            return;
        }
        try {
            boolean enabled = Prefs.lockControls(app) && engine.queueSize() > 0;
            if (!enabled) {
                if (rcc != null) {
                    rcc.release();
                    rcc = null;
                }
                return;
            }
            if (rcc == null) {
                rcc = new Rcc(app, engine);
                metaChanged = true;
            }
            rcc.sync(s, a, metaChanged, Prefs.lockSeek(app));
        } catch (RuntimeException ignored) {
            // מכשיר עם מימוש חריג של RemoteControlClient: לא מפילים את ההשמעה
        }
    }

    // ---------------------------------------------------------------- API 21+

    @TargetApi(21)
    private static final class Modern {
        static void meta(Object so, Song s, Bitmap art) {
            if (so == null) return;
            try {
                MediaSession ms = (MediaSession) so;
                if (s == null) {
                    ms.setMetadata(null);
                    return;
                }
                MediaMetadata.Builder b = new MediaMetadata.Builder();
                b.putString(MediaMetadata.METADATA_KEY_TITLE, s.displayTitle());
                b.putString(MediaMetadata.METADATA_KEY_ARTIST, s.displayArtist());
                b.putString(MediaMetadata.METADATA_KEY_ALBUM, s.displayAlbum());
                b.putLong(MediaMetadata.METADATA_KEY_DURATION, s.durationMs);
                if (art != null) {
                    b.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, art);
                    b.putBitmap(MediaMetadata.METADATA_KEY_ART, art);
                }
                ms.setMetadata(b.build());
            } catch (RuntimeException ignored) {
            }
        }
    }

    // ---------------------------------------------------------------- API 19-20

    @SuppressWarnings("deprecation")
    private static final class Rcc {
        private final Context app;
        private final PlaybackEngine engine;
        private final AudioManager am;
        private final RemoteControlClient client;
        private boolean seekOn;

        Rcc(Context app, PlaybackEngine engine) {
            this.app = app;
            this.engine = engine;
            am = (AudioManager) app.getSystemService(Context.AUDIO_SERVICE);
            ComponentName cn = new ComponentName(app, MediaButtonReceiver.class);
            am.registerMediaButtonEventReceiver(cn);
            Intent mbi = new Intent(Intent.ACTION_MEDIA_BUTTON);
            mbi.setComponent(cn);
            PendingIntent pi = PendingIntent.getBroadcast(app, 0, mbi, 0);
            client = new RemoteControlClient(pi);
            am.registerRemoteControlClient(client);
        }

        void release() {
            try {
                am.unregisterRemoteControlClient(client);
            } catch (RuntimeException ignored) {
            }
        }

        void sync(Song s, Bitmap art, boolean metaChanged, boolean seek) {
            int flags = RemoteControlClient.FLAG_KEY_MEDIA_PREVIOUS
                    | RemoteControlClient.FLAG_KEY_MEDIA_PLAY
                    | RemoteControlClient.FLAG_KEY_MEDIA_PAUSE
                    | RemoteControlClient.FLAG_KEY_MEDIA_PLAY_PAUSE
                    | RemoteControlClient.FLAG_KEY_MEDIA_NEXT
                    | RemoteControlClient.FLAG_KEY_MEDIA_STOP
                    | RemoteControlClient.FLAG_KEY_MEDIA_FAST_FORWARD
                    | RemoteControlClient.FLAG_KEY_MEDIA_REWIND;
            if (seek) flags |= RemoteControlClient.FLAG_KEY_MEDIA_POSITION_UPDATE;
            client.setTransportControlFlags(flags);
            if (seek != seekOn || metaChanged) {
                seekOn = seek;
                if (seek) {
                    client.setPlaybackPositionUpdateListener(new RemoteControlClient.OnPlaybackPositionUpdateListener() {
                        @Override public void onPlaybackPositionUpdate(long newPositionMs) {
                            engine.seekTo((int) newPositionMs);
                        }
                    });
                    client.setOnGetPlaybackPositionListener(new RemoteControlClient.OnGetPlaybackPositionListener() {
                        @Override public long onGetPlaybackPosition() { return engine.position(); }
                    });
                } else {
                    client.setPlaybackPositionUpdateListener(null);
                    client.setOnGetPlaybackPositionListener(null);
                }
            }
            if (metaChanged && s != null) {
                RemoteControlClient.MetadataEditor ed = client.editMetadata(true);
                ed.putString(MediaMetadataRetriever.METADATA_KEY_TITLE, s.displayTitle());
                ed.putString(MediaMetadataRetriever.METADATA_KEY_ARTIST, s.displayArtist());
                ed.putString(MediaMetadataRetriever.METADATA_KEY_ALBUM, s.displayAlbum());
                ed.putLong(MediaMetadataRetriever.METADATA_KEY_DURATION, s.durationMs);
                if (art != null) {
                    // המערכת רשאית למחזר את התמונה שנמסרה, לכן מעבירים עותק
                    Bitmap copy = art.copy(Bitmap.Config.ARGB_8888, false);
                    if (copy != null) ed.putBitmap(RemoteControlClient.MetadataEditor.BITMAP_KEY_ARTWORK, copy);
                }
                ed.apply();
            }
            int state = engine.isPlaying() ? RemoteControlClient.PLAYSTATE_PLAYING : RemoteControlClient.PLAYSTATE_PAUSED;
            client.setPlaybackState(state, engine.position(), engine.isPlaying() ? 1f : 0f);
        }
    }
}