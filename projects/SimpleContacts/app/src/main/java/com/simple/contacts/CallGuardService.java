package com.simple.contacts;

import android.app.ActivityManager;
import android.app.Service;
import android.content.Intent;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import java.util.List;

public class CallGuardService extends Service {
    private String number;
    private boolean ringing;
    private int fails;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            long d = 600L;
            try {
                if (!CallGuard.suspended) {
                    if (!ourScreenOnTop()) {
                        launch();
                        fails++;
                    } else {
                        fails = 0;
                    }
                } else {
                    fails = 0;
                }
                d = Math.min(3000L, 600L + fails * 150L);
            } catch (Throwable t) {
                ErrLog.log(t);
            }
            handler.postDelayed(this, d);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        try {
            CallGuard.suspended = false;
        } catch (Throwable t) {
            ErrLog.log(t);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        try {
            if (intent != null) {
                number = intent.getStringExtra("number");
                ringing = intent.getBooleanExtra("ringing", false);
            }
            fails = 0;
            launch();
            handler.removeCallbacks(tick);
            handler.postDelayed(tick, 600L);
        } catch (Throwable t) {
            ErrLog.log(t);
        }
        return START_NOT_STICKY;
    }

    private void launch() {
        try {
            startActivity(CallGuard.inCallIntent(this, number, ringing));
        } catch (Throwable t) {
            ErrLog.log(t);
        }
    }

    private boolean ourScreenOnTop() {
        try {
            ActivityManager am = (ActivityManager) getSystemService("activity");
            List<ActivityManager.RunningTaskInfo> tasks = am.getRunningTasks(1);
            if (tasks != null && !tasks.isEmpty() && tasks.get(0).topActivity != null) {
                String mine = getPackageName();
                String top = tasks.get(0).topActivity.getPackageName();
                return mine.equals(top) || DialerOpener.isAllowed(top);
            }
            return false;
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    public void onDestroy() {
        try {
            handler.removeCallbacks(tick);
        } catch (Throwable t) {
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}