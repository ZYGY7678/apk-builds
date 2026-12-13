package com.mitmachim.prayermode;

import android.content.Context;
import android.content.SharedPreferences;

public class PrefsHelper {

    public static final String PREFS_NAME = "prayer_prefs";

    public static final String KEY_HAS_SMS = "has_sms";
    public static final String KEY_MESSAGE = "message";
    public static final String KEY_SHACHARIT_MIN = "shacharit_minutes";
    public static final String KEY_MINCHA_MIN = "mincha_minutes";
    public static final String KEY_ARVIT_MIN = "arvit_minutes";
    public static final String KEY_ACTIVE = "active";
    public static final String KEY_ACTIVE_MODE = "active_mode";
    public static final String KEY_END_TIME = "end_time";
    public static final String KEY_LAST_SMS_NUMBER = "last_sms_number";
    public static final String KEY_LAST_SMS_TIME = "last_sms_time";
    public static final String KEY_DARK_MODE = "dark_mode";

    public static final int DEFAULT_SHACHARIT_MIN = 90;
    public static final int DEFAULT_MINCHA_MIN = 30;
    public static final int DEFAULT_ARVIT_MIN = 20;

    public static SharedPreferences get(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static String getMessage(Context context) {
        SharedPreferences prefs = get(context);
        return prefs.getString(KEY_MESSAGE, context.getString(R.string.default_sms_message));
    }

    public static boolean getHasSms(Context context) {
        return get(context).getBoolean(KEY_HAS_SMS, true);
    }

    public static int getShacharitMinutes(Context context) {
        return get(context).getInt(KEY_SHACHARIT_MIN, DEFAULT_SHACHARIT_MIN);
    }

    public static int getMinchaMinutes(Context context) {
        return get(context).getInt(KEY_MINCHA_MIN, DEFAULT_MINCHA_MIN);
    }

    public static int getArvitMinutes(Context context) {
        return get(context).getInt(KEY_ARVIT_MIN, DEFAULT_ARVIT_MIN);
    }

    public static boolean isActive(Context context) {
        return get(context).getBoolean(KEY_ACTIVE, false);
    }

    public static String getActiveMode(Context context) {
        return get(context).getString(KEY_ACTIVE_MODE, "");
    }

    public static long getEndTime(Context context) {
        return get(context).getLong(KEY_END_TIME, 0L);
    }

    public static boolean isDarkMode(Context context) {
        return get(context).getBoolean(KEY_DARK_MODE, false);
    }

    public static void setDarkMode(Context context, boolean enabled) {
        get(context).edit().putBoolean(KEY_DARK_MODE, enabled).apply();
    }
}
