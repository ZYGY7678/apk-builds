package com.keyplayer.app.service;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.RemoteViews;

import com.keyplayer.app.R;
import com.keyplayer.app.data.Prefs;
import com.keyplayer.app.data.Song;
import com.keyplayer.app.ui.MainActivity;
import com.keyplayer.app.ui.widget.KeyIcons;
import com.keyplayer.app.util.AlbumArt;
import com.keyplayer.app.util.Fmt;
import com.keyplayer.app.util.IconBitmaps;

import java.util.List;

/**
 * שלב 16: ווידג'טים למסך הבית: פשוט (WidgetSimple), מתקדם (WidgetAdvanced), תור נוכחי (WidgetQueue).
 * מאזין למנוע ול-FavState ובונה מחדש את ה-RemoteViews (בדיבאונס של 120ms) רק אם יש ווידג'ט מוצב.
 * כפתורים: משדרים ל-WidgetActionReceiver (נגן/הבא/קודם/מועדף/נגן מיקום בתור). "הוסף לרשימה" ופתיחה: MainActivity.
 * ערכת נושא: Prefs.widgetTheme (מערכת/כהה/בהירה), שקיפות הרקע: Prefs.widgetTransparency, תמונה/מועדף/הוספה: מתגים.
 * רשימת התור נבנית מצילום (Snap) שנשמר כאן בתהליכון הראשי ונקרא ע"י WidgetQueueService.
 */
public final class WidgetUpdater {
    public static final String ACT_PLAY = "com.keyplayer.app.W_PLAY";
    public static final String ACT_NEXT = "com.keyplayer.app.W_NEXT";
    public static final String ACT_PREV = "com.keyplayer.app.W_PREV";
    public static final String ACT_FAV = "com.keyplayer.app.W_FAV";
    public static final String ACT_INDEX = "com.keyplayer.app.W_INDEX";
    /** נשלח ל-MainActivity: פותח את בורר הרשימות לשיר המתנגן. */
    public static final String ACT_ADD_LIST = "com.keyplayer.app.ADD_TO_LIST";

    private static final int MAX_QUEUE_ROWS = 300;
    private static final int ART_PX = 160;

    private static WidgetUpdater instance;

    /** צילום התור לרשימת הווידג'ט. מוחלף שלם (לא משתנה אחרי פרסום), נקרא גם מתהליכון הקשר של ה-Factory. */
    static final class Snap {
        int start, cur, total;
        String[] text = new String[0];
        int textColor = 0xFFFFFFFF, dimColor = 0xFFB0B0B0, accent = 0xFF3DDC97, hi = 0x553DDC97;
    }

    static volatile Snap snap = new Snap();

    static synchronized void attach(PlaybackEngine engine, Context app) {
        if (instance == null) instance = new WidgetUpdater(engine, app);
    }

    /** מוודא שהמנוע קיים והתור נטען (קריאה מ-onUpdate של הווידג'ט, גם כשהאפליקציה לא רצה). */
    public static void ensure(Context c) {
        Context app = c.getApplicationContext();
        PlaybackEngine e = PlaybackEngine.get(app);
        e.restore();
        WidgetUpdater w = instance;
        if (w != null) w.schedule();
    }

    /** אחרי שינוי הגדרה. */
    public static void refresh(Context c) {
        WidgetUpdater w = instance;
        if (w != null) w.schedule();
    }

    private final PlaybackEngine engine;
    private final Context app;
    private final Handler main = new Handler(Looper.getMainLooper());
    private long artSongId = -1L;
    private Bitmap art;
    private long scrolledSongId = -2L;

    private final Runnable doUpdate = new Runnable() {
        @Override public void run() {
            try {
                updateNow();
            } catch (RuntimeException ignored) {
                // ווידג'ט שנכשל לא מפיל את ההשמעה
            }
        }
    };

    private WidgetUpdater(PlaybackEngine engine, Context app) {
        this.engine = engine;
        this.app = app;
        engine.addListener(new PlaybackEngine.Listener() {
            @Override public void onSongChanged(Song s) { schedule(); }

            @Override public void onStateChanged(boolean playing) { schedule(); }

            @Override public void onQueueChanged() { schedule(); }

            @Override public void onModeChanged() { schedule(); }
        });
        FavState.addListener(new Runnable() {
            @Override public void run() { schedule(); }
        });
        schedule();
    }

    private void schedule() {
        main.removeCallbacks(doUpdate);
        main.postDelayed(doUpdate, 120L);
    }

    // ---------------------------------------------------------------- מראה

    private static final class Look {
        boolean dark;
        int text, dim, accent, icon, hi, alpha;
    }

    private Look look() {
        Look l = new Look();
        int theme = Prefs.widgetTheme(app);
        boolean dark;
        if (theme == 1) dark = true;
        else if (theme == 2) dark = false;
        else if (Build.VERSION.SDK_INT >= 29) {
            dark = (app.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                    == Configuration.UI_MODE_NIGHT_YES;
        } else dark = Prefs.isNight(app);
        l.dark = dark;
        l.text = dark ? 0xFFFFFFFF : 0xFF111111;
        l.dim = dark ? 0xFFB0B0B0 : 0xFF555555;
        l.accent = dark ? 0xFF3DDC97 : 0xFF00935C;
        l.icon = l.text;
        l.hi = dark ? 0x553DDC97 : 0x4400935C;
        int t = Math.max(0, Math.min(100, Prefs.widgetTransparency(app)));
        l.alpha = Math.round(255f * (100 - t) / 100f);
        return l;
    }

    // ---------------------------------------------------------------- עדכון

    private static int[] ids(AppWidgetManager am, Context c, Class<?> cls) {
        try {
            int[] r = am.getAppWidgetIds(new ComponentName(c, cls));
            return r == null ? new int[0] : r;
        } catch (RuntimeException e) {
            return new int[0];
        }
    }

    private void updateNow() {
        AppWidgetManager am = AppWidgetManager.getInstance(app);
        int[] simple = ids(am, app, WidgetSimple.class);
        int[] adv = ids(am, app, WidgetAdvanced.class);
        int[] q = ids(am, app, WidgetQueue.class);
        if (simple.length + adv.length + q.length == 0) return;

        Song s = engine.current();
        boolean playing = engine.isPlaying();
        boolean fav = FavState.isFav(s);
        Look look = look();
        Bitmap cover = Prefs.widgetArt(app) ? artFor(s) : null;

        if (simple.length > 0) am.updateAppWidget(simple, buildSimple(s, playing, look, cover));
        if (adv.length > 0) am.updateAppWidget(adv, buildAdvanced(s, playing, fav, look, cover));
        if (q.length > 0) {
            buildSnap(look);
            boolean scroll = (s == null ? -1L : s.id) != scrolledSongId;
            scrolledSongId = s == null ? -1L : s.id;
            for (int id : q) am.updateAppWidget(id, buildQueue(id, s, playing, look, cover, scroll));
            am.notifyAppWidgetViewDataChanged(q, R.id.queue_list);
        }
    }

    private Bitmap artFor(Song s) {
        if (s == null) return null;
        if (s.id == artSongId) return art;
        final long id = s.id;
        final boolean[] sync = {true};
        AlbumArt.load(app, s, ART_PX, new AlbumArt.Callback() {
            @Override public void done(long songId, Bitmap b) {
                Song cur = engine.current();
                if (cur == null || cur.id != id) return;
                artSongId = id;
                art = b;
                if (!sync[0]) schedule();
            }
        });
        sync[0] = false;
        return s.id == artSongId ? art : null;
    }

    private void buildSnap(Look look) {
        Snap n = new Snap();
        List<Song> q = engine.queueSnapshot();
        int idx = engine.queueIndex();
        n.total = q.size();
        n.cur = idx;
        n.start = Math.max(0, idx - 3);
        int end = Math.min(q.size(), n.start + MAX_QUEUE_ROWS);
        n.text = new String[Math.max(0, end - n.start)];
        for (int i = n.start; i < end; i++) {
            Song x = q.get(i);
            n.text[i - n.start] = x.displayTitle() + " \u00B7 " + x.displayArtist();
        }
        n.textColor = look.text;
        n.dimColor = look.dim;
        n.accent = look.accent;
        n.hi = look.hi;
        snap = n;
    }

    // ---------------------------------------------------------------- RemoteViews

    private static int flags() {
        int pf = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) pf |= PendingIntent.FLAG_IMMUTABLE;
        return pf;
    }

    private PendingIntent broadcast(String act, int code) {
        Intent i = new Intent(app, WidgetActionReceiver.class);
        i.setAction(act);
        return PendingIntent.getBroadcast(app, code, i, flags());
    }

    private PendingIntent openApp() {
        Intent i = new Intent(app, MainActivity.class);
        i.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(app, 20, i, flags());
    }

    private PendingIntent addToList() {
        Intent i = new Intent(app, MainActivity.class);
        i.setAction(ACT_ADD_LIST);
        i.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(app, 21, i, flags());
    }

    private void bindBase(RemoteViews rv, Look look, Song s, boolean playing, Bitmap cover, int artDp) {
        rv.setImageViewResource(R.id.w_bg, look.dark ? R.drawable.widget_bg_dark : R.drawable.widget_bg_light);
        rv.setInt(R.id.w_bg, "setImageAlpha", look.alpha);
        rv.setTextViewText(R.id.w_title, s == null ? "KeyPlayer" : s.displayTitle());
        rv.setTextColor(R.id.w_title, look.text);
        if (rv != null) {
            rv.setTextViewText(R.id.w_artist, s == null ? "אין שיר בתור" : s.displayArtist());
            rv.setTextColor(R.id.w_artist, look.dim);
        }
        if (Prefs.widgetArt(app)) {
            rv.setViewVisibility(R.id.w_art, View.VISIBLE);
            Bitmap shown = cover != null ? cover
                    : IconBitmaps.get(KeyIcons.PLAYER, IconBitmaps.px(app, artDp), look.dim, false);
            rv.setImageViewBitmap(R.id.w_art, shown);
        } else {
            rv.setViewVisibility(R.id.w_art, View.GONE);
        }
        int sz = IconBitmaps.px(app, 32);
        rv.setImageViewBitmap(R.id.w_prev, IconBitmaps.get(KeyIcons.PREV, sz, look.icon, true));
        rv.setImageViewBitmap(R.id.w_play,
                IconBitmaps.get(playing ? KeyIcons.PAUSE : KeyIcons.PLAY, sz, look.icon, true));
        rv.setImageViewBitmap(R.id.w_next, IconBitmaps.get(KeyIcons.NEXT, sz, look.icon, true));
        rv.setOnClickPendingIntent(R.id.w_prev, broadcast(ACT_PREV, 1));
        rv.setOnClickPendingIntent(R.id.w_play, broadcast(ACT_PLAY, 2));
        rv.setOnClickPendingIntent(R.id.w_next, broadcast(ACT_NEXT, 3));
        rv.setOnClickPendingIntent(R.id.w_open, openApp());
        rv.setOnClickPendingIntent(R.id.w_art, openApp());
    }

    private RemoteViews buildSimple(Song s, boolean playing, Look look, Bitmap cover) {
        RemoteViews rv = new RemoteViews(app.getPackageName(), R.layout.widget_simple);
        bindBase(rv, look, s, playing, cover, 44);
        return rv;
    }

    private RemoteViews buildAdvanced(Song s, boolean playing, boolean fav, Look look, Bitmap cover) {
        RemoteViews rv = new RemoteViews(app.getPackageName(), R.layout.widget_advanced);
        bindBase(rv, look, s, playing, cover, 72);
        rv.setTextViewText(R.id.w_album, s == null ? "" : s.displayAlbum());
        rv.setTextColor(R.id.w_album, look.dim);
        int sz = IconBitmaps.px(app, 32);
        if (Prefs.widgetFav(app)) {
            rv.setViewVisibility(R.id.w_fav, View.VISIBLE);
            rv.setImageViewBitmap(R.id.w_fav,
                    IconBitmaps.get(KeyIcons.STAR, sz, fav ? look.accent : look.icon, fav));
            rv.setOnClickPendingIntent(R.id.w_fav, broadcast(ACT_FAV, 4));
        } else {
            rv.setViewVisibility(R.id.w_fav, View.GONE);
        }
        if (Prefs.widgetAddList(app)) {
            rv.setViewVisibility(R.id.w_addlist, View.VISIBLE);
            rv.setImageViewBitmap(R.id.w_addlist, IconBitmaps.get(KeyIcons.ADD_LIST, sz, look.icon, false));
            rv.setOnClickPendingIntent(R.id.w_addlist, addToList());
        } else {
            rv.setViewVisibility(R.id.w_addlist, View.GONE);
        }
        return rv;
    }

    private RemoteViews buildQueue(int widgetId, Song s, boolean playing, Look look, Bitmap cover, boolean scroll) {
        RemoteViews rv = new RemoteViews(app.getPackageName(), R.layout.widget_queue);
        bindBase(rv, look, s, playing, cover, 40);
        Snap sn = snap;
        String info;
        if (sn.total == 0) info = "";
        else info = PlaybackEngine.queueName(engine.queueCount() > 1 ? liveSlotName() : 0) + " \u00B7 "
                + Fmt.count(Math.max(0, sn.cur) + 1) + "/" + Fmt.count(sn.total);
        rv.setTextViewText(R.id.w_queue_info, info);
        rv.setTextColor(R.id.w_queue_info, look.dim);
        rv.setTextColor(R.id.w_empty, look.dim);

        Intent svc = new Intent(app, WidgetQueueService.class);
        svc.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
        svc.setData(Uri.parse(svc.toUri(Intent.URI_INTENT_SCHEME)));
        rv.setRemoteAdapter(R.id.queue_list, svc);
        rv.setEmptyView(R.id.queue_list, R.id.w_empty);

        Intent tpl = new Intent(app, WidgetQueueActionHolder.class);
        tpl.setAction(ACT_INDEX);
        int pf = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 31) pf |= PendingIntent.FLAG_MUTABLE;
        rv.setPendingIntentTemplate(R.id.queue_list, PendingIntent.getBroadcast(app, 8, tpl, pf));
        if (scroll && sn.total > 0) rv.setScrollPosition(R.id.queue_list, Math.max(0, sn.cur - sn.start));
        return rv;
    }

    private int liveSlotName() { return engine.liveQueue(); }
}