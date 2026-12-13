package com.mitmachim.prayermode;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import com.mitmachim.prayermode.receivers.PrayerScheduleReceiver;

import java.util.Calendar;

/**
 * Schedules/cancels the daily recurring alarms that automatically start
 * Shacharit/Mincha/Arvit prayer mode at a fixed time of day.
 */
public class PrayerScheduleManager {

    public static final String EXTRA_MODE = "mode";
    public static final String MODE_SHACHARIT = "shacharit";
    public static final String MODE_MINCHA = "mincha";
    public static final String MODE_ARVIT = "arvit";

    private static final int REQUEST_SHACHARIT = 5001;
    private static final int REQUEST_MINCHA = 5002;
    private static final int REQUEST_ARVIT = 5003;

    public static void rescheduleAll(Context context) {
        applySchedule(context, MODE_SHACHARIT,
                PrefsHelper.isShacharitScheduleEnabled(context),
                PrefsHelper.getShacharitScheduleHour(context),
                PrefsHelper.getShacharitScheduleMinute(context),
                REQUEST_SHACHARIT);

        applySchedule(context, MODE_MINCHA,
                PrefsHelper.isMinchaScheduleEnabled(context),
                PrefsHelper.getMinchaScheduleHour(context),
                PrefsHelper.getMinchaScheduleMinute(context),
                REQUEST_MINCHA);

        applySchedule(context, MODE_ARVIT,
                PrefsHelper.isArvitScheduleEnabled(context),
                PrefsHelper.getArvitScheduleHour(context),
                PrefsHelper.getArvitScheduleMinute(context),
                REQUEST_ARVIT);
    }

    private static void applySchedule(Context context, String mode, boolean enabled,
                                       int hour, int minute, int requestCode) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) {
            return;
        }

        Intent intent = new Intent(context, PrayerScheduleReceiver.class);
        intent.putExtra(EXTRA_MODE, mode);
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT);

        if (!enabled) {
            alarmManager.cancel(pendingIntent);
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
}
