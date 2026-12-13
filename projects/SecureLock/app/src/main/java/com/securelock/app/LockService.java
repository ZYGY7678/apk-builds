package com.securelock.app;

import android.app.*;
import android.content.*;
import android.os.IBinder;
import android.os.SystemClock;

public class LockService extends Service {
    long offAt = 0;

    final BroadcastReceiver rcv = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            String a = i.getAction();
            int delay = Ui.prefs(c).getInt("delay", 0);
            if (Intent.ACTION_SCREEN_OFF.equals(a)) {
                offAt = System.currentTimeMillis();
                if (delay == 0) show(c);
            } else if (Intent.ACTION_SCREEN_ON.equals(a)) {
                long off = System.currentTimeMillis() - offAt;
                if (delay == 0 || off >= delay * 1000L) show(c);
            }
        }
    };

    public static void show(Context c) {
        if (!Ui.prefs(c).contains("pin")) return;
        Intent l = new Intent(c, LockActivity.class);
        l.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        c.startActivity(l);
    }

    @Override public void onCreate() {
        super.onCreate();
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_SCREEN_ON);
        registerReceiver(rcv, f);
        Notification n = new Notification.Builder(this)
            .setContentTitle("SecureLock פעיל")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setOngoing(true).getNotification();
        startForeground(1, n);
    }

    @Override public int onStartCommand(Intent i, int f, int id) { return START_STICKY; }

    @Override public void onTaskRemoved(Intent root) {
        PendingIntent pi = PendingIntent.getService(this, 1, new Intent(this, LockService.class), 0);
        ((AlarmManager) getSystemService(ALARM_SERVICE))
            .set(AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + 800, pi);
    }

    @Override public void onDestroy() {
        try { unregisterReceiver(rcv); } catch (Exception e) {}
        PendingIntent pi = PendingIntent.getService(this, 1, new Intent(this, LockService.class), 0);
        ((AlarmManager) getSystemService(ALARM_SERVICE))
            .set(AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + 800, pi);
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent i) { return null; }
}