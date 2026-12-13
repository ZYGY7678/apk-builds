package com.keyplayer.app.service;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.keyplayer.app.data.Library;
import com.keyplayer.app.data.Song;

/**
 * שלב 16: פעולות שמגיעות מבחוץ (כפתורי התראה, ווידג'ט). אם התהליך נולד עכשיו והתור עוד לא נטען,
 * טוענים אותו (restore) וממתינים עד 3 שניות לפני הביצוע. הכול בתהליכון הראשי.
 */
public final class RemoteControl {
    public static final int PREV = 1, PLAY = 2, NEXT = 3, FAV = 4, CLOSE = 5, PLAY_INDEX = 6;

    private RemoteControl() {}

    public static void run(final Context ctx, final int what, final int arg, final Runnable done) {
        final Context app = ctx.getApplicationContext();
        final PlaybackEngine e = PlaybackEngine.get(app);
        if (what == CLOSE || e.queueSize() > 0) {
            exec(app, e, what, arg);
            if (done != null) done.run();
            return;
        }
        e.restore();
        if (e.queueSize() > 0) {
            exec(app, e, what, arg);
            if (done != null) done.run();
            return;
        }
        // התור נטען ברקע: ממתינים לאירוע תור (או 3 שניות)
        final Handler h = new Handler(Looper.getMainLooper());
        final boolean[] finished = {false};
        final PlaybackEngine.Listener[] self = new PlaybackEngine.Listener[1];
        final Runnable timeout = new Runnable() {
            @Override public void run() {
                if (finished[0]) return;
                finished[0] = true;
                e.removeListener(self[0]);
                if (done != null) done.run();
            }
        };
        self[0] = new PlaybackEngine.Listener() {
            @Override public void onQueueChanged() {
                if (finished[0] || e.queueSize() == 0) return;
                finished[0] = true;
                e.removeListener(self[0]);
                h.removeCallbacks(timeout);
                exec(app, e, what, arg);
                if (done != null) done.run();
            }
        };
        e.addListener(self[0]);
        h.postDelayed(timeout, 3000L);
    }

    private static void exec(Context app, PlaybackEngine e, int what, int arg) {
        switch (what) {
            case PREV:
                e.previous();
                break;
            case NEXT:
                e.next();
                break;
            case PLAY:
                e.togglePlayPause();
                break;
            case PLAY_INDEX:
                if (arg >= 0 && arg < e.queueSize()) e.playIndex(arg);
                break;
            case FAV: {
                Song s = e.current();
                if (s != null) Library.get(app).toggleFavorite(s.id, null);
                break;
            }
            case CLOSE:
                e.shutdown();
                break;
            default:
                break;
        }
    }
}