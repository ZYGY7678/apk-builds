package com.keyplayer.app.service;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.IBinder;

import com.keyplayer.app.data.Prefs;
import com.keyplayer.app.data.Song;
import com.keyplayer.app.util.AlbumArt;
import com.keyplayer.app.util.IconBitmaps;

/**
 * שירות קדמי שמחזיק את התהליך בחיים בזמן שמנגנים (גם כשהמסך כבוי והאפליקציה ברקע).
 * ההשמעה עצמה יושבת ב-PlaybackEngine; השירות רק מאזין למצב שלו:
 *  - מנגן: שירות קדמי עם התראה.
 *  - מושהה: יוצא ממצב קדמי אבל משאיר התראה (המערכת רשאית לסגור את התהליך).
 *  - המנוע ריק (סוף תור / עצירה): מסיר את ההתראה ונסגר.
 * שלב 16: ההתראה נבנית ב-NotificationFactory (כפתורים, צבע, תמונת אלבום). לחיצה על כפתור שולחת
 * Intent לשירות עם אחת הפעולות ACT_*, ומבוצעת דרך RemoteControl.
 */
public class PlaybackService extends Service {
    private static final int NOTIF_ID = 3301;
    private static final String CHANNEL = "keyplayer_playback";

    static final String ACT_PREV = "com.keyplayer.app.NOTIF_PREV";
    static final String ACT_PLAY = "com.keyplayer.app.NOTIF_PLAY";
    static final String ACT_NEXT = "com.keyplayer.app.NOTIF_NEXT";
    static final String ACT_FAV = "com.keyplayer.app.NOTIF_FAV";
    static final String ACT_CLOSE = "com.keyplayer.app.NOTIF_CLOSE";

    private static volatile boolean running;
    private static PlaybackService live;

    private PlaybackEngine engine;
    private boolean foreground;

    // תמונת האלבום של השיר הנוכחי (נטענת ברקע, מטמון ב-AlbumArt)
    private long artSongId = -1L;
    private Bitmap art;

    private final PlaybackEngine.Listener engineListener = new PlaybackEngine.Listener() {
        @Override public void onSongChanged(Song s) { refresh(); }

        @Override public void onStateChanged(boolean playing) { refresh(); }
    };

    private final Runnable favListener = new Runnable() {
        @Override public void run() {
            if (!engine.isIdle() || engine.isPlaying()) notifyUpdate();
        }
    };

    /** מפעיל את השירות (נקרא מהמנוע כשמתחילים לנגן). */
    static void start(Context c) {
        Context app = c.getApplicationContext();
        Intent i = new Intent(app, PlaybackService.class);
        try {
            if (Build.VERSION.SDK_INT >= 26) app.startForegroundService(i);
            else app.startService(i);
        } catch (RuntimeException ignored) {
            // מערכת שמסרבת להפעיל שירות מהרקע: ההשמעה ממשיכה כל עוד התהליך חי
        }
    }

    static void stopIfRunning(Context c) {
        Context app = c.getApplicationContext();
        if (running) app.stopService(new Intent(app, PlaybackService.class));
    }

    /** שלב 16: אחרי שינוי הגדרת התראה. בתהליכון הראשי. */
    static void refreshIfRunning() {
        PlaybackService s = live;
        if (s != null) s.refresh();
    }

    @Override
    public void onCreate() {
        super.onCreate();
        running = true;
        live = this;
        engine = PlaybackEngine.get(this);
        engine.addListener(engineListener);
        FavState.addListener(favListener);
        createChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String a = intent == null ? null : intent.getAction();
        if (a != null && a.startsWith("com.keyplayer.app.NOTIF_")) {
            handleAction(a);
            return START_NOT_STICKY;
        }
        // ב-API 26+ חייבים startForeground תוך כמה שניות מ-startForegroundService, גם אם בינתיים הושהינו
        enterForeground();
        refresh();
        return START_NOT_STICKY;
    }

    private void handleAction(String a) {
        int what;
        if (ACT_PREV.equals(a)) what = RemoteControl.PREV;
        else if (ACT_PLAY.equals(a)) what = RemoteControl.PLAY;
        else if (ACT_NEXT.equals(a)) what = RemoteControl.NEXT;
        else if (ACT_FAV.equals(a)) what = RemoteControl.FAV;
        else if (ACT_CLOSE.equals(a)) what = RemoteControl.CLOSE;
        else return;
        RemoteControl.run(this, what, -1, null);
        // התראה שנשארה אחרי שהתהליך נהרג (השהיה) והמנוע ריק: אם אין מה לנגן אין סיבה להחזיק שירות
        if (what != RemoteControl.CLOSE) refresh();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onDestroy() {
        engine.removeListener(engineListener);
        FavState.removeListener(favListener);
        running = false;
        if (live == this) live = null;
        super.onDestroy();
    }

    private void enterForeground() {
        startForeground(NOTIF_ID, buildNotification());
        foreground = true;
    }

    private void refresh() {
        if (engine.isIdle() && !engine.isPlaying()) {
            // המנוע ריק. אם הוא עדיין טוען תור שנשמר (התראה אחרי הרג תהליך) לא סוגרים בכוח: ממילא אין נגן
            stopForeground(true);
            foreground = false;
            stopSelf();
            return;
        }
        if (engine.isPlaying()) {
            if (!foreground) enterForeground();
            else notifyUpdate();
        } else {
            if (foreground) {
                stopForeground(false);
                foreground = false;
            }
            notifyUpdate();
        }
    }

    private void notifyUpdate() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.notify(NOTIF_ID, buildNotification());
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL, "השמעה", NotificationManager.IMPORTANCE_LOW);
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);
    }

    /** תמונת האלבום של השיר: מטמון מיידי, או טעינה ברקע ועדכון ההתראה כשמוכנה. */
    private Bitmap artFor(Song s) {
        if (s == null || !Prefs.notifArt(this)) return null;
        if (s.id == artSongId) return art;
        final long id = s.id;
        final boolean[] sync = {true};
        AlbumArt.load(this, s, IconBitmaps.px(this, 96), new AlbumArt.Callback() {
            @Override public void done(long songId, Bitmap b) {
                if (!running) return;
                Song cur = engine.current();
                if (cur == null || cur.id != id) return;
                artSongId = id;
                art = b;
                if (!sync[0]) notifyUpdate();
            }
        });
        sync[0] = false;
        return s.id == artSongId ? art : null;
    }

    private Notification buildNotification() {
        Song s = engine.current();
        boolean playing = engine.isPlaying();
        return NotificationFactory.build(this, CHANNEL, engine, s, playing, FavState.isFav(s), artFor(s));
    }
}