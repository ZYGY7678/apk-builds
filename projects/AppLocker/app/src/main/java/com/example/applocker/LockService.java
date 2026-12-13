package com.example.applocker;

import android.app.ActivityManager;
import android.app.Service;
import android.content.Intent;
import android.os.Handler;
import android.os.IBinder;

import java.util.List;
import java.util.Set;

public class LockService extends Service {

    private Handler handler;
    private String lastBlockedShown = "";

    private Runnable checker = new Runnable() {
        @Override
        public void run() {
            checkForegroundApp();
            handler.postDelayed(this, 500); // בדיקה כל חצי שנייה
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        handler = new Handler();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        handler.removeCallbacks(checker);
        handler.post(checker);
        return START_STICKY; // אם המערכת הורגת את השירות, היא תפעיל אותו מחדש
    }

    private void checkForegroundApp() {
        try {
            ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
            List<ActivityManager.RunningTaskInfo> tasks = am.getRunningTasks(1);

            if (tasks == null || tasks.isEmpty()) return;

            String topPackage = tasks.get(0).topActivity.getPackageName();

            Set<String> blocked = AppPrefs.getBlockedApps(this);

            if (blocked.contains(topPackage)) {
                if (!topPackage.equals(lastBlockedShown)) {
                    lastBlockedShown = topPackage;
                }
                Intent lockIntent = new Intent(LockService.this, LockScreenActivity.class);
                lockIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                lockIntent.putExtra("blocked_package", topPackage);
                startActivity(lockIntent);
            } else {
                lastBlockedShown = "";
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(checker);
    }
}
