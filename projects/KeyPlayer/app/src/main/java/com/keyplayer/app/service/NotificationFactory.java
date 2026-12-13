package com.keyplayer.app.service;

import android.annotation.TargetApi;
import android.app.Notification;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.media.session.MediaSession;
import android.os.Build;
import android.widget.RemoteViews;

import com.keyplayer.app.R;
import com.keyplayer.app.data.Prefs;
import com.keyplayer.app.data.Song;
import com.keyplayer.app.ui.MainActivity;
import com.keyplayer.app.ui.Theme;
import com.keyplayer.app.ui.widget.KeyIcons;
import com.keyplayer.app.util.IconBitmaps;

import java.util.ArrayList;

/**
 * שלב 16: ההתראה המלאה.
 *  - API 21+: Notification.MediaStyle עם כפתורים (מועדף, קודם, נגן/עצור, הבא, סגור), צבע, תמונת אלבום.
 *    הכפתורים הקבועים בתצוגה הקטנה: קודם, נגן, הבא.
 *  - API 19-20: אין MediaStyle, לכן תצוגה מותאמת (RemoteViews) עם אותם כפתורים, כך שהם גלויים תמיד.
 * הצבע לפי Prefs.notifColor: 0 מערכת, 1 הדגשה, 2 לפי תמונת האלבום.
 */
final class NotificationFactory {
    private static final int ACCENT_NOTIF = 0xFF14805A;   // ירוק מנטה כהה (קריא עם אייקונים לבנים)

    private NotificationFactory() {}

    static PendingIntent action(Context c, String act, int code) {
        Intent i = new Intent(c, PlaybackService.class);
        i.setAction(act);
        int pf = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) pf |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getService(c, code, i, pf);
    }

    private static PendingIntent open(Context c) {
        Intent open = new Intent(c, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int pf = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) pf |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getActivity(c, 0, open, pf);
    }

    /** הצבע שנבחר להתראה, או 0 = צבע ברירת מחדל של המערכת. */
    private static int pickColor(Context c, Bitmap art) {
        int mode = Prefs.notifColor(c);
        if (mode == 1) return ACCENT_NOTIF;
        if (mode == 2) return IconBitmaps.dominantDark(art, ACCENT_NOTIF);
        return 0;
    }

    static Notification build(Context c, String channel, PlaybackEngine engine, Song s, boolean playing,
                              boolean fav, Bitmap art) {
        if (Build.VERSION.SDK_INT >= 21) return buildModern(c, channel, s, playing, fav, art);
        return buildLegacy(c, s, playing, fav, art);
    }

    private static String title(Song s) { return s == null ? "KeyPlayer" : s.displayTitle(); }

    private static String artist(Song s) { return s == null ? "" : s.displayArtist(); }

    // ---------------------------------------------------------------- API 21+

    private static Notification buildModern(Context c, String channel, Song s, boolean playing,
                                            boolean fav, Bitmap art) {
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(c, channel)
                : new Notification.Builder(c);
        b.setSmallIcon(playing ? android.R.drawable.ic_media_play : android.R.drawable.ic_media_pause)
                .setContentTitle(title(s))
                .setContentText(artist(s))
                .setContentIntent(open(c))
                .setOngoing(playing)
                .setOnlyAlertOnce(true)
                .setShowWhen(false);
        if (s != null && s.displayAlbum().length() > 0) b.setSubText(s.displayAlbum());
        if (art != null && Prefs.notifArt(c)) b.setLargeIcon(art);

        // סדר הכפתורים וחישוב האינדקסים לתצוגה הקטנה
        ArrayList<Integer> compact = new ArrayList<Integer>();
        int n = 0;
        if (Prefs.notifFav(c)) {
            b.addAction(fav ? R.drawable.ic_n_fav_on : R.drawable.ic_n_fav,
                    fav ? "הסר ממועדפים" : "מועדף", action(c, PlaybackService.ACT_FAV, 11));
            n++;
        }
        b.addAction(R.drawable.ic_n_prev, "קודם", action(c, PlaybackService.ACT_PREV, 12));
        compact.add(n++);
        b.addAction(playing ? R.drawable.ic_n_pause : R.drawable.ic_n_play, playing ? "עצור" : "נגן",
                action(c, PlaybackService.ACT_PLAY, 13));
        compact.add(n++);
        b.addAction(R.drawable.ic_n_next, "הבא", action(c, PlaybackService.ACT_NEXT, 14));
        compact.add(n++);
        if (Prefs.notifClose(c)) {
            b.addAction(R.drawable.ic_n_close, "סגור", action(c, PlaybackService.ACT_CLOSE, 15));
        }
        int[] ci = new int[compact.size()];
        for (int i = 0; i < ci.length; i++) ci[i] = compact.get(i).intValue();
        Modern.apply(b, c, ci, pickColor(c, art), Prefs.lockControls(c));
        return b.build();
    }

    @TargetApi(21)
    private static final class Modern {
        static void apply(Notification.Builder b, Context c, int[] compact, int color, boolean lockVisible) {
            Notification.MediaStyle ms = new Notification.MediaStyle();
            ms.setShowActionsInCompactView(compact);
            Object so = MediaButtons.sessionObject();
            if (so != null) {
                try {
                    ms.setMediaSession(((MediaSession) so).getSessionToken());
                } catch (RuntimeException ignored) {
                }
            }
            b.setStyle(ms);
            b.setCategory(Notification.CATEGORY_TRANSPORT);
            b.setVisibility(lockVisible ? Notification.VISIBILITY_PUBLIC : Notification.VISIBILITY_SECRET);
            if (color != 0) {
                b.setColor(color);
                if (Build.VERSION.SDK_INT >= 26) b.setColorized(true);
            }
        }
    }

    // ---------------------------------------------------------------- API 19-20

    @SuppressWarnings("deprecation")
    private static Notification buildLegacy(Context c, Song s, boolean playing, boolean fav, Bitmap art) {
        Notification.Builder b = new Notification.Builder(c);
        b.setSmallIcon(playing ? android.R.drawable.ic_media_play : android.R.drawable.ic_media_pause)
                .setContentTitle(title(s))
                .setContentText(artist(s))
                .setContentIntent(open(c))
                .setOngoing(playing)
                .setOnlyAlertOnce(true)
                .setWhen(0)
                .setPriority(Notification.PRIORITY_LOW);
        Notification n = b.build();

        int color = pickColor(c, art);
        int bg = color != 0 ? color : 0xFF222222;
        boolean light = IconBitmaps.isLight(bg);
        int fg = light ? 0xFF111111 : 0xFFFFFFFF;
        int dim = light ? 0xFF444444 : 0xFFCCCCCC;

        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.notif_media);
        rv.setInt(R.id.n_root, "setBackgroundColor", bg);
        rv.setTextViewText(R.id.n_title, title(s));
        rv.setTextViewText(R.id.n_artist, artist(s));
        rv.setTextColor(R.id.n_title, fg);
        rv.setTextColor(R.id.n_artist, dim);
        if (art != null && Prefs.notifArt(c)) {
            rv.setImageViewBitmap(R.id.n_art, art);
            rv.setViewVisibility(R.id.n_art, android.view.View.VISIBLE);
        } else {
            rv.setViewVisibility(R.id.n_art, android.view.View.GONE);
        }
        int px = IconBitmaps.px(c, 24);
        rv.setImageViewBitmap(R.id.n_prev, IconBitmaps.get(KeyIcons.PREV, px, fg, true));
        rv.setImageViewBitmap(R.id.n_play, IconBitmaps.get(playing ? KeyIcons.PAUSE : KeyIcons.PLAY, px, fg, true));
        rv.setImageViewBitmap(R.id.n_next, IconBitmaps.get(KeyIcons.NEXT, px, fg, true));
        rv.setOnClickPendingIntent(R.id.n_prev, action(c, PlaybackService.ACT_PREV, 12));
        rv.setOnClickPendingIntent(R.id.n_play, action(c, PlaybackService.ACT_PLAY, 13));
        rv.setOnClickPendingIntent(R.id.n_next, action(c, PlaybackService.ACT_NEXT, 14));
        if (Prefs.notifFav(c)) {
            rv.setViewVisibility(R.id.n_fav, android.view.View.VISIBLE);
            rv.setImageViewBitmap(R.id.n_fav, IconBitmaps.get(KeyIcons.STAR, px, fav ? Theme.accentFor(bg) : fg, fav));
            rv.setOnClickPendingIntent(R.id.n_fav, action(c, PlaybackService.ACT_FAV, 11));
        } else {
            rv.setViewVisibility(R.id.n_fav, android.view.View.GONE);
        }
        if (Prefs.notifClose(c)) {
            rv.setViewVisibility(R.id.n_close, android.view.View.VISIBLE);
            rv.setImageViewBitmap(R.id.n_close, IconBitmaps.get(IconBitmaps.CLOSE, px, fg, false));
            rv.setOnClickPendingIntent(R.id.n_close, action(c, PlaybackService.ACT_CLOSE, 15));
        } else {
            rv.setViewVisibility(R.id.n_close, android.view.View.GONE);
        }
        n.contentView = rv;
        return n;
    }
}