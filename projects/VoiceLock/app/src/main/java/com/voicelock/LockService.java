package com.voicelock;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.telephony.PhoneStateListener;
import android.telephony.TelephonyManager;
import android.view.WindowManager;

public class LockService extends Service {
    static final String ACTION_LOCK_NOW = "com.voicelock.LOCK_NOW";
    private static final String HINT = "אמור \"פתח\" או הקלד קוד";

    private WindowManager wm;
    private TelephonyManager tm;
    private LockView view;
    private boolean locked = false, screenOn = true;
    private int callState = TelephonyManager.CALL_STATE_IDLE;
    private Runner runner;
    private final Handler main = new Handler(Looper.getMainLooper());

    private final BroadcastReceiver rx = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            String a = i.getAction();
            if (Intent.ACTION_SCREEN_OFF.equals(a)) {
                screenOn = false;
                locked = true;
                stopListening();
                showIfNeeded();
            } else if (Intent.ACTION_SCREEN_ON.equals(a)) {
                screenOn = true;
                showIfNeeded();
                startListening();
            }
        }
    };

    private final PhoneStateListener psl = new PhoneStateListener() {
        @Override public void onCallStateChanged(int state, String number) {
            callState = state;
            if (state != TelephonyManager.CALL_STATE_IDLE) {
                hideOverlay();                 // let the call UI through; stays locked afterwards
            } else {
                showIfNeeded();
                startListening();
            }
        }
    };

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        tm = (TelephonyManager) getSystemService(TELEPHONY_SERVICE);
        screenOn = ((PowerManager) getSystemService(POWER_SERVICE)).isScreenOn();

        PendingIntent pi = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), 0);
        Notification n = new Notification.Builder(this)
                .setContentTitle("נעילה בקול פעילה")
                .setContentText("המסך ינעל בכיבוי הבא")
                .setSmallIcon(android.R.drawable.ic_lock_lock)
                .setContentIntent(pi)
                .setOngoing(true)
                .build();
        startForeground(1, n);

        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_SCREEN_ON);
        registerReceiver(rx, f);
        try { tm.listen(psl, PhoneStateListener.LISTEN_CALL_STATE); } catch (Throwable t) { }
    }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        if (i != null && ACTION_LOCK_NOW.equals(i.getAction())) {
            locked = true;
            showIfNeeded();
            startListening();
        }
        return START_STICKY;
    }

    @Override public void onDestroy() {
        try { unregisterReceiver(rx); } catch (Throwable t) { }
        try { tm.listen(psl, PhoneStateListener.LISTEN_NONE); } catch (Throwable t) { }
        hideOverlay();
        super.onDestroy();
    }

    private void showIfNeeded() {
        if (!locked || view != null || callState != TelephonyManager.CALL_STATE_IDLE) return;
        if (!Store.hasPin(this)) { locked = false; return; }      // never lock without a fallback PIN
        try {
            LockView v = new LockView(this, Store.pinLen(this), new LockView.Callback() {
                @Override public boolean onPin(String pin) {
                    if (Store.checkPin(LockService.this, pin)) { unlock(); return true; }
                    return false;
                }
            });
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.TYPE_SYSTEM_ERROR,
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                            | WindowManager.LayoutParams.FLAG_FULLSCREEN
                            | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED,
                    PixelFormat.OPAQUE);
            wm.addView(v, lp);
            v.requestFocus();
            view = v;
        } catch (Throwable t) {
            view = null;
            locked = false;
        }
    }

    private void hideOverlay() {
        stopListening();
        if (view != null) {
            try { wm.removeView(view); } catch (Throwable t) { }
            view = null;
        }
    }

    private void unlock() {
        locked = false;
        hideOverlay();
    }

    private void startListening() {
        if (runner != null || view == null || !screenOn || callState != TelephonyManager.CALL_STATE_IDLE) return;
        Model m = Store.loadModel(this);
        if (m == null) { view.setStatus("אין קול מוקלט, הקלד קוד"); return; }
        runner = new Runner(m, Store.factor(this));
        runner.start();
    }

    private void stopListening() {
        if (runner != null) {
            runner.cancel();
            runner = null;
        }
    }

    private void say(final String s) {
        main.post(new Runnable() {
            @Override public void run() { if (view != null) view.setStatus(s); }
        });
    }

    private class Runner extends Thread {
        final Model m;
        final double factor;
        final Mic mic = new Mic();
        volatile boolean stop;

        Runner(Model m, double factor) { this.m = m; this.factor = factor; }

        void cancel() { stop = true; mic.cancel(); }

        @Override public void run() {
            if (!mic.open(m.rate)) {
                say("המיקרופון לא זמין, הקלד קוד");
                main.post(new Runnable() {
                    @Override public void run() { if (runner == Runner.this) runner = null; }
                });
                return;
            }
            Mic.Level lv = new Mic.Level() {
                @Override public void onLevel(final int p) {
                    main.post(new Runnable() {
                        @Override public void run() { if (view != null) view.setLevel(p); }
                    });
                }
            };
            int fails = 0;
            while (!stop) {
                short[] pcm = mic.capture(0, lv);
                if (pcm == null) break;
                float[][] f = Features.extract(pcm, m.rate);
                if (f == null) continue;
                double r = m.ratio(f);
                if (stop) break;
                if (r <= factor) {
                    main.post(new Runnable() {
                        @Override public void run() { if (runner == Runner.this) unlock(); }
                    });
                    break;
                }
                fails++;
                say("הקול לא זוהה");
                if (fails >= 5) {
                    fails = 0;
                    say("יותר מדי ניסיונות, המתן 15 שניות");
                    for (int i = 0; i < 150 && !stop; i++) {
                        try { Thread.sleep(100); } catch (InterruptedException e) { break; }
                    }
                    say(HINT);
                }
            }
            mic.close();
        }
    }
}