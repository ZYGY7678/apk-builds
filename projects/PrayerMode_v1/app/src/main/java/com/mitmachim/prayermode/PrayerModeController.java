package com.mitmachim.prayermode;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioManager;

import com.mitmachim.prayermode.receivers.PrayerEndReceiver;

/**
 * Holds the logic for starting/stopping a prayer mode so it can be triggered
 * both from the UI (MainActivity) and automatically from a scheduled alarm
 * (PrayerScheduleReceiver).
 */
public class PrayerModeController {

    private static final int END_ALARM_REQUEST_CODE = 4001;

    public static void start(Context context, String modeLabel, int minutes) {
        AudioManager audioManager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (audioManager != null) {
            audioManager.setRingerMode(AudioManager.RINGER_MODE_SILENT);
        }

        long endTime = System.currentTimeMillis() + (minutes * 60000L);

        SharedPreferences.Editor editor = PrefsHelper.get(context).edit();
        editor.putBoolean(PrefsHelper.KEY_ACTIVE, true);
        editor.putString(PrefsHelper.KEY_ACTIVE_MODE, modeLabel);
        editor.putLong(PrefsHelper.KEY_END_TIME, endTime);
        editor.apply();

        scheduleEndAlarm(context, endTime);
    }

    public static void stop(Context context) {
        AudioManager audioManager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (audioManager != null) {
            audioManager.setRingerMode(AudioManager.RINGER_MODE_NORMAL);
        }

        SharedPreferences.Editor editor = PrefsHelper.get(context).edit();
        editor.putBoolean(PrefsHelper.KEY_ACTIVE, false);
        editor.apply();

        cancelEndAlarm(context);
    }

    private static void scheduleEndAlarm(Context context, long endTime) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(context, PrayerEndReceiver.class);
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context, END_ALARM_REQUEST_CODE, intent, PendingIntent.FLAG_UPDATE_CURRENT);
        if (alarmManager != null) {
            alarmManager.set(AlarmManager.RTC_WAKEUP, endTime, pendingIntent);
        }
    }

    private static void cancelEndAlarm(Context context) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(context, PrayerEndReceiver.class);
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context, END_ALARM_REQUEST_CODE, intent, PendingIntent.FLAG_UPDATE_CURRENT);
        if (alarmManager != null) {
            alarmManager.cancel(pendingIntent);
        }
    }
}
