package com.keyplayer.app.service;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import com.keyplayer.app.data.Prefs;

/**
 * שלב 15: חיבור וניתוק של אוזניות בחוט ובלוטוס (בזמן שהתהליך חי).
 *  - חיבור אוזניות בחוט: ACTION_HEADSET_PLUG (state=1).
 *  - בלוטוס: שינוי מצב חיבור של פרופיל A2DP / HEADSET (EXTRA_STATE: 2 מחובר, 0 מנותק). מחרוזות ישירות,
 *    בלי תלות במחלקות בלוטוס. דורש הרשאת BLUETOOTH (רגילה) כדי לקבל את השידור.
 * ניתוק אוזניות בחוט משהה דרך BECOMING_NOISY במנוע; ניתוק בלוטוס משהה מכאן (לפי Prefs.pauseOnBt).
 * המשך בחיבור: רק אם ההשהיה הייתה בגלל ניתוק (המנוע מחליט, עד שעה אחורה).
 * connectedAt() = מתי חובר מכשיר לאחרונה (למניעת הפעלה אוטומטית ב-MediaButtons).
 */
final class ConnectionWatcher {
    private static volatile long connectedAtRt = -100000L;

    static long sinceConnectMs() {
        return SystemClock.elapsedRealtime() - connectedAtRt;
    }

    static void attach(PlaybackEngine engine, Context app) {
        new ConnectionWatcher(engine, app);
    }

    private static final String A2DP = "android.bluetooth.a2dp.profile.action.CONNECTION_STATE_CHANGED";
    private static final String HFP = "android.bluetooth.headset.profile.action.CONNECTION_STATE_CHANGED";
    private static final String BT_STATE = "android.bluetooth.profile.extra.STATE";

    private final PlaybackEngine engine;
    private final Context app;
    private final Handler main = new Handler(Looper.getMainLooper());

    private final BroadcastReceiver rx = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            String a = intent == null ? null : intent.getAction();
            if (a == null) return;
            if (Intent.ACTION_HEADSET_PLUG.equals(a)) {
                if (isInitialStickyBroadcast()) return;
                if (intent.getIntExtra("state", -1) == 1) connected(false);
                return;
            }
            if (A2DP.equals(a) || HFP.equals(a)) {
                int st = intent.getIntExtra(BT_STATE, -1);
                if (st == 2) connected(true);
                else if (st == 0) disconnected();
            }
        }
    };

    private ConnectionWatcher(PlaybackEngine engine, Context app) {
        this.engine = engine;
        this.app = app;
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_HEADSET_PLUG);
        f.addAction(A2DP);
        f.addAction(HFP);
        try {
            app.registerReceiver(rx, f);
        } catch (RuntimeException ignored) {
        }
    }

    private void connected(boolean bt) {
        connectedAtRt = SystemClock.elapsedRealtime();
        boolean want = bt ? Prefs.resumeOnBt(app) : Prefs.resumeOnHeadset(app);
        if (!want) return;
        // בלוטוס צריך רגע עד שהניתוב לרמקול החדש מוכן, אחרת הצליל ייפתח ברמקול המכשיר
        main.postDelayed(new Runnable() {
            @Override public void run() { engine.resumeAfterConnect(); }
        }, bt ? 1800 : 400);
    }

    private void disconnected() {
        if (Prefs.pauseOnBt(app)) engine.pauseForDisconnect();
    }
}