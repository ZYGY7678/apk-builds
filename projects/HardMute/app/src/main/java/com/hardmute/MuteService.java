package com.hardmute;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.ContentObserver;
import android.media.AudioManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;

import java.util.concurrent.atomic.AtomicBoolean;

/** שירות קדמי ששומר על ההשתקה: מגיב לכל שינוי עוצמה ומוודא כל שנייה. */
public class MuteService extends Service {

    static final String ACTION_ON = "com.hardmute.ON";
    static final String ACTION_OFF = "com.hardmute.OFF";
    static final String ACTION_STATUS = "com.hardmute.STATUS";

    private static final long ROOT_RECHECK_MS = 5 * 60 * 1000L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final AtomicBoolean rootBusy = new AtomicBoolean(false);
    private boolean active = false;
    private boolean streamsMuted = false;
    private long lastRootCheck = 0;
    private ContentObserver observer;
    private BroadcastReceiver receiver;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!active) return;
            MuteEngine.enforceVolumes(MuteService.this);
            if (System.currentTimeMillis() - lastRootCheck > ROOT_RECHECK_MS) {
                reapplyRoot();
            }
            handler.postDelayed(this, 1000);
        }
    };

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();

        if (MuteService.ACTION_OFF.equals(action)) {
            turnOff();
            return START_NOT_STICKY;
        }
        boolean wantOn = MuteService.ACTION_ON.equals(action)
                || (action == null && MuteEngine.prefs(this).getBoolean(MuteEngine.K_ENABLED, false));
        if (wantOn) {
            turnOn();
            return START_STICKY;
        }
        stopSelf();
        return START_NOT_STICKY;
    }

    @Override public void onDestroy() {
        handler.removeCallbacks(tick);
        unregisterWatchers();
        super.onDestroy();
    }

    // ------------------------------------------------------------------

    private void turnOn() {
        if (active) return;
        active = true;
        MuteEngine.prefs(this).edit().putBoolean(MuteEngine.K_ENABLED, true).commit();

        startForeground(1, buildNotification());
        MuteEngine.setStatus(this, "מפעיל השתקה...");

        MuteEngine.saveOriginalState(this);
        MuteEngine.enforceVolumes(this);
        setStreamsMuted(true);
        registerWatchers();

        lastRootCheck = System.currentTimeMillis();
        rootBusy.set(true);
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    String st = MuteEngine.engageRoot(MuteService.this);
                    if (active) MuteEngine.setStatus(MuteService.this, st);
                } finally {
                    rootBusy.set(false);
                }
            }
        }).start();

        handler.postDelayed(tick, 1000);
    }

    private void turnOff() {
        active = false;
        handler.removeCallbacks(tick);
        unregisterWatchers();
        setStreamsMuted(false);
        MuteEngine.prefs(this).edit().putBoolean(MuteEngine.K_ENABLED, false).commit();
        MuteEngine.setStatus(this, "מחזיר את הקול...");

        new Thread(new Runnable() {
            @Override public void run() {
                MuteEngine.disengageRoot(MuteService.this);
                MuteEngine.restoreVolumes(MuteService.this);
                MuteEngine.setStatus(MuteService.this, "הקול פועל כרגיל.");
                stopForeground(true);
                stopSelf();
            }
        }).start();
    }

    private void reapplyRoot() {
        lastRootCheck = System.currentTimeMillis();
        if (!rootBusy.compareAndSet(false, true)) return;
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    if (active) MuteEngine.applyBlock(MuteService.this);
                } finally {
                    rootBusy.set(false);
                }
            }
        }).start();
    }

    /** השתקה ברמת AudioService, שנשארת בתוקף כל עוד השירות חי. */
    @SuppressWarnings("deprecation")
    private void setStreamsMuted(boolean mute) {
        if (streamsMuted == mute) return;
        AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        for (int s : MuteEngine.STREAMS) {
            try { am.setStreamMute(s, mute); } catch (Exception ignored) {}
        }
        streamsMuted = mute;
    }

    private void registerWatchers() {
        observer = new ContentObserver(handler) {
            @Override public void onChange(boolean selfChange) {
                if (active) MuteEngine.enforceVolumes(MuteService.this);
            }
        };
        getContentResolver().registerContentObserver(Settings.System.CONTENT_URI, true, observer);

        IntentFilter f = new IntentFilter();
        f.addAction("android.media.VOLUME_CHANGED_ACTION");
        f.addAction(AudioManager.RINGER_MODE_CHANGED_ACTION);
        f.addAction(Intent.ACTION_HEADSET_PLUG);
        receiver = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                if (!active) return;
                MuteEngine.enforceVolumes(c);
                if (Intent.ACTION_HEADSET_PLUG.equals(i.getAction())) reapplyRoot();
            }
        };
        registerReceiver(receiver, f);
    }

    private void unregisterWatchers() {
        try {
            if (observer != null) getContentResolver().unregisterContentObserver(observer);
        } catch (Exception ignored) {}
        try {
            if (receiver != null) unregisterReceiver(receiver);
        } catch (Exception ignored) {}
        observer = null;
        receiver = null;
    }

    private Notification buildNotification() {
        PendingIntent pi = PendingIntent.getActivity(
                this, 0, new Intent(this, MainActivity.class), 0);
        return new Notification.Builder(this)
                .setSmallIcon(android.R.drawable.ic_lock_silent_mode)
                .setContentTitle("השתקה מוחלטת פעילה")
                .setContentText("כל הצלילים חסומים. לחץ כדי לפתוח.")
                .setContentIntent(pi)
                .setOngoing(true)
                .build();
    }
}