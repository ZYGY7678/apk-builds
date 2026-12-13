package com.xiaomikeys.controller;

import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.IBinder;
import android.view.KeyEvent;

/**
 * Background service that forwards the * key toggle to MainActivity.
 * On Android 4.4 a regular Activity already handles onKeyDown while
 * it is in the foreground, so this service is a stub that can be
 * extended for accessibility / foreground-service use in the future.
 */
public class KeyInterceptService extends Service {

    public static final String ACTION_STAR_KEY = "com.xiaomikeys.controller.ACTION_STAR";

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STAR_KEY.equals(intent.getAction())) {
            SharedPreferences prefs =
                    getSharedPreferences(MainActivity.PREFS_NAME, MODE_PRIVATE);
            String current = prefs.getString(MainActivity.KEY_MODE, "mouse");
            String next    = current.equals("mouse") ? "keys" : "mouse";
            prefs.edit().putString(MainActivity.KEY_MODE, next).apply();

            // Broadcast so MainActivity can refresh its UI if running
            Intent broadcast = new Intent("com.xiaomikeys.controller.MODE_CHANGED");
            broadcast.putExtra("mode", next);
            sendBroadcast(broadcast);
        }
        return START_NOT_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
