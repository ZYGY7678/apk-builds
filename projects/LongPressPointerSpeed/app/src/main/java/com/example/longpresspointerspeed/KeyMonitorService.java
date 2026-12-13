package com.example.longpresspointerspeed;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Notification;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

/**
 * Foreground service that uses root (su) to read raw key events via
 * "getevent" and detect a long-press of the "0" key. On a long press
 * it cycles the system pointer (mouse) speed using
 * "settings put system pointer_speed <value>" run as root.
 *
 * This does NOT use the Accessibility API - everything is done via su.
 */
public class KeyMonitorService extends Service {

    private static final String CHANNEL_ID = "lpps_channel";
    private static final int NOTIF_ID = 1;

    private Thread monitorThread;
    private volatile boolean running = false;
    private Process suProcess;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Runnable longPressRunnable;
    private boolean keyDown = false;

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannelIfNeeded();
        startForeground(NOTIF_ID, buildNotification());
        startMonitoring();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        running = false;
        if (suProcess != null) {
            suProcess.destroy();
        }
        if (longPressRunnable != null) {
            mainHandler.removeCallbacks(longPressRunnable);
        }
        super.onDestroy();
    }

    private void createNotificationChannelIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm = getSystemService(NotificationManager.class);
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, getString(R.string.channel_name),
                    NotificationManager.IMPORTANCE_LOW);
            if (nm != null) {
                nm.createNotificationChannel(channel);
            }
        }
    }

    private Notification buildNotification() {
        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle(getString(R.string.app_name))
                .setContentText(getString(R.string.notif_text))
                .setSmallIcon(android.R.drawable.ic_menu_preferences)
                .setOngoing(true);
        return builder.build();
    }

    private long getHoldMs() {
        SharedPreferences prefs = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE);
        return prefs.getLong(MainActivity.KEY_HOLD_MS, 800);
    }

    private List<Integer> getSpeeds() {
        SharedPreferences prefs = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE);
        String raw = prefs.getString(MainActivity.KEY_SPEEDS, "-7,-4,-1,2,5,7");
        List<Integer> speeds = new ArrayList<>();
        for (String part : raw.split(",")) {
            part = part.trim();
            if (!part.isEmpty()) {
                try {
                    int v = Integer.parseInt(part);
                    if (v < -7) v = -7;
                    if (v > 7) v = 7;
                    speeds.add(v);
                } catch (NumberFormatException ignored) {
                    // skip invalid entries
                }
            }
        }
        if (speeds.isEmpty()) {
            speeds.add(0);
        }
        return speeds;
    }

    private void startMonitoring() {
        running = true;
        monitorThread = new Thread(new Runnable() {
            @Override
            public void run() {
                runGeteventLoop();
            }
        });
        monitorThread.start();
    }

    /**
     * Runs "su -c getevent -lt" and parses its output line by line.
     * Restarts automatically if the process dies unexpectedly.
     */
    private void runGeteventLoop() {
        while (running) {
            try {
                suProcess = Runtime.getRuntime().exec(new String[]{"su", "-c", "getevent -lt"});
                BufferedReader reader = new BufferedReader(
                        new InputStreamReader(suProcess.getInputStream()));
                String line;
                while (running && (line = reader.readLine()) != null) {
                    handleEventLine(line);
                }
                reader.close();
            } catch (IOException e) {
                // ignore and retry below
            }
            if (running) {
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException ignored) {
                }
            }
        }
    }

    /**
     * Example getevent -lt line:
     * [   12345.678901] /dev/input/event3: EV_KEY       KEY_0               DOWN
     */
    private void handleEventLine(String line) {
        if (!line.contains("EV_KEY")) return;

        String[] tokens = line.trim().split("\\s+");
        if (tokens.length < 2) return;

        String keyName = tokens[tokens.length - 2];
        String action = tokens[tokens.length - 1];

        boolean isZero = "KEY_0".equals(keyName) || "KEY_KP0".equals(keyName);
        if (!isZero) return;

        if ("DOWN".equals(action)) {
            onKeyZeroDown();
        } else if ("UP".equals(action)) {
            onKeyZeroUp();
        }
        // REPEAT events are ignored - we only care about DOWN/UP transitions
    }

    private void onKeyZeroDown() {
        if (keyDown) return;
        keyDown = true;
        final long holdMs = getHoldMs();
        longPressRunnable = new Runnable() {
            @Override
            public void run() {
                if (keyDown) {
                    cyclePointerSpeed();
                }
            }
        };
        mainHandler.postDelayed(longPressRunnable, holdMs);
    }

    private void onKeyZeroUp() {
        keyDown = false;
        if (longPressRunnable != null) {
            mainHandler.removeCallbacks(longPressRunnable);
            longPressRunnable = null;
        }
    }

    private void cyclePointerSpeed() {
        final List<Integer> speeds = getSpeeds();
        SharedPreferences prefs = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE);
        int index = prefs.getInt(MainActivity.KEY_SPEED_INDEX, 0);
        index = (index + 1) % speeds.size();
        final int newSpeed = speeds.get(index);
        prefs.edit().putInt(MainActivity.KEY_SPEED_INDEX, index).apply();

        new Thread(new Runnable() {
            @Override
            public void run() {
                boolean ok = setPointerSpeed(newSpeed);
                final String msg = ok
                        ? getString(R.string.speed_changed, newSpeed)
                        : getString(R.string.speed_change_failed);
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        Toast.makeText(KeyMonitorService.this, msg, Toast.LENGTH_SHORT).show();
                    }
                });
            }
        }).start();
    }

    /**
     * Runs "settings put system pointer_speed <speed>" as root.
     * pointer_speed ranges from -7 (slowest) to 7 (fastest).
     */
    private boolean setPointerSpeed(int speed) {
        Process p = null;
        try {
            p = Runtime.getRuntime().exec("su");
            DataOutputStream os = new DataOutputStream(p.getOutputStream());
            os.writeBytes("settings put system pointer_speed " + speed + "\n");
            os.writeBytes("exit\n");
            os.flush();
            return p.waitFor() == 0;
        } catch (Exception e) {
            return false;
        } finally {
            if (p != null) {
                p.destroy();
            }
        }
    }
}
