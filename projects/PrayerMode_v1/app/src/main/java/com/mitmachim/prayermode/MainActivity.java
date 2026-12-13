package com.mitmachim.prayermode;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.Handler;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import com.mitmachim.prayermode.receivers.PrayerEndReceiver;

public class MainActivity extends Activity {

    private static final int ALARM_REQUEST_CODE = 4001;

    private TextView tvStatus;
    private final Handler handler = new Handler();
    private Runnable statusUpdater;

    private boolean currentDarkMode;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        currentDarkMode = PrefsHelper.isDarkMode(this);
        setTheme(currentDarkMode
                ? android.R.style.Theme_Holo
                : android.R.style.Theme_Holo_Light);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvStatus = (TextView) findViewById(R.id.tvStatus);
        Button btnShacharit = (Button) findViewById(R.id.btnShacharit);
        Button btnMincha = (Button) findViewById(R.id.btnMincha);
        Button btnArvit = (Button) findViewById(R.id.btnArvit);
        Button btnStop = (Button) findViewById(R.id.btnStop);
        Button btnSettings = (Button) findViewById(R.id.btnSettings);

        btnShacharit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startPrayerMode(getString(R.string.btn_shacharit), PrefsHelper.getShacharitMinutes(MainActivity.this));
            }
        });

        btnMincha.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startPrayerMode(getString(R.string.btn_mincha), PrefsHelper.getMinchaMinutes(MainActivity.this));
            }
        });

        btnArvit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startPrayerMode(getString(R.string.btn_arvit), PrefsHelper.getArvitMinutes(MainActivity.this));
            }
        });

        btnStop.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                stopPrayerMode();
            }
        });

        btnSettings.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            }
        });

        statusUpdater = new Runnable() {
            @Override
            public void run() {
                updateStatus();
                handler.postDelayed(this, 30000);
            }
        };
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (currentDarkMode != PrefsHelper.isDarkMode(this)) {
            recreate();
            return;
        }
        handler.post(statusUpdater);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(statusUpdater);
    }

    private void startPrayerMode(String modeLabel, int minutes) {
        AudioManager audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        if (audioManager != null) {
            audioManager.setRingerMode(AudioManager.RINGER_MODE_SILENT);
        }

        long endTime = System.currentTimeMillis() + (minutes * 60000L);

        SharedPreferences.Editor editor = PrefsHelper.get(this).edit();
        editor.putBoolean(PrefsHelper.KEY_ACTIVE, true);
        editor.putString(PrefsHelper.KEY_ACTIVE_MODE, modeLabel);
        editor.putLong(PrefsHelper.KEY_END_TIME, endTime);
        editor.apply();

        scheduleEndAlarm(endTime);
        updateStatus();
    }

    private void stopPrayerMode() {
        AudioManager audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        if (audioManager != null) {
            audioManager.setRingerMode(AudioManager.RINGER_MODE_NORMAL);
        }

        SharedPreferences.Editor editor = PrefsHelper.get(this).edit();
        editor.putBoolean(PrefsHelper.KEY_ACTIVE, false);
        editor.apply();

        cancelEndAlarm();
        updateStatus();
    }

    private void scheduleEndAlarm(long endTime) {
        AlarmManager alarmManager = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(this, PrayerEndReceiver.class);
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                this, ALARM_REQUEST_CODE, intent, PendingIntent.FLAG_UPDATE_CURRENT);
        if (alarmManager != null) {
            alarmManager.set(AlarmManager.RTC_WAKEUP, endTime, pendingIntent);
        }
    }

    private void cancelEndAlarm() {
        AlarmManager alarmManager = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(this, PrayerEndReceiver.class);
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                this, ALARM_REQUEST_CODE, intent, PendingIntent.FLAG_UPDATE_CURRENT);
        if (alarmManager != null) {
            alarmManager.cancel(pendingIntent);
        }
    }

    private void updateStatus() {
        if (PrefsHelper.isActive(this)) {
            long remainingMs = PrefsHelper.getEndTime(this) - System.currentTimeMillis();
            if (remainingMs <= 0) {
                tvStatus.setText(getString(R.string.status_inactive));
                return;
            }
            long remainingMinutes = remainingMs / 60000L + 1;
            tvStatus.setText(getString(R.string.status_active,
                    PrefsHelper.getActiveMode(this), String.valueOf(remainingMinutes)));
        } else {
            tvStatus.setText(getString(R.string.status_inactive));
        }
    }
}
