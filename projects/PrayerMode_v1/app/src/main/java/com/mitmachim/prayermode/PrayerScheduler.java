package com.mitmachim.prayermode;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.content.SharedPreferences;

import com.mitmachim.prayermode.receivers.PrayerStartReceiver;

import java.util.Calendar;

public class PrayerScheduler {

    public static final String EXTRA_PRAYER_INDEX = "prayer_index";
    public static final int INDEX_SHACHARIT = 0;
    public static final int INDEX_MINCHA = 1;
    public static final int INDEX_ARVIT = 2;

    private static final int REQUEST_CODE_SHACHARIT = 5001;
    private static final int REQUEST_CODE_MINCHA = 5002;
    private static final int REQUEST_CODE_ARVIT = 5003;

    // Starts prayer mode: silences the ringer and schedules the automatic end alarm.
    public static void startPrayerMode(Context context, String modeLabel, int minutes) {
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

    private static void scheduleEndAlarm(Context context, long endTime) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(context, com.mitmachim.prayermode.receivers.PrayerEndReceiver.class);
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context, 4001, intent, PendingIntent.FLAG_UPDATE_CURRENT);
        if (alarmManager != null) {
            alarmManager.set(AlarmManager.RTC_WAKEUP, endTime, pendingIntent);
        }
    }

    // Re-reads the settings for all 3 prayers and schedules/cancels their daily start alarms.
    public static void rescheduleAll(Context context) {
        reschedulePrayer(context, INDEX_SHACHARIT,
                PrefsHelper.isShacharitSchedEnabled(context),
                PrefsHelper.getShacharitSchedHour(context),
                PrefsHelper.getShacharitSchedMinute(context));

        reschedulePrayer(context, INDEX_MINCHA,
                PrefsHelper.isMinchaSchedEnabled(context),
                PrefsHelper.getMinchaSchedHour(context),
                PrefsHelper.getMinchaSchedMinute(context));

        reschedulePrayer(context, INDEX_ARVIT,
                PrefsHelper.isArvitSchedEnabled(context),
                PrefsHelper.getArvitSchedHour(context),
                PrefsHelper.getArvitSchedMinute(context));
    }

    private static void reschedulePrayer(Context context, int prayerIndex, boolean enabled, int hour, int minute) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) {
            return;
        }

        PendingIntent pendingIntent = buildPendingIntent(context, prayerIndex);

        alarmManager.cancel(pendingIntent);

        if (!enabled) {
            return;
        }

        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, hour);
        calendar.set(Calendar.MINUTE, minute);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);

        if (calendar.getTimeInMillis() <= System.currentTimeMillis()) {
            calendar.add(Calendar.DAY_OF_YEAR, 1);
        }

        alarmManager.setRepeating(AlarmManager.RTC_WAKEUP, calendar.getTimeInMillis(),
                AlarmManager.INTERVAL_DAY, pendingIntent);
    }

    private static PendingIntent buildPendingIntent(Context context, int prayerIndex) {
        Intent intent = new Intent(context, PrayerStartReceiver.class);
        intent.putExtra(EXTRA_PRAYER_INDEX, prayerIndex);
        int requestCode = requestCodeFor(prayerIndex);
        return PendingIntent.getBroadcast(context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private static int requestCodeFor(int prayerIndex) {
        switch (prayerIndex) {
            case INDEX_MINCHA:
                return REQUEST_CODE_MINCHA;
            case INDEX_ARVIT:
                return REQUEST_CODE_ARVIT;
            default:
                return REQUEST_CODE_SHACHARIT;
        }
    }
}
