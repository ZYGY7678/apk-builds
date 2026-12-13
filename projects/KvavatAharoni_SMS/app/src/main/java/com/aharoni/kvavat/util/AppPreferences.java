package com.aharoni.kvavat.util;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;

public class AppPreferences {
    private static final String PREFS_NAME = "kvavat_prefs";

    private static final String KEY_USER_NAME = "user_name";
    private static final String KEY_DARK_MODE = "dark_mode";
    private static final String KEY_FONT_SIZE = "font_size";
    private static final String KEY_FONT_COLOR = "font_color";
    private static final String KEY_FONT_TYPE = "font_type";
    private static final String KEY_BG_COLOR = "bg_color";
    private static final String KEY_SEND_SOUND = "send_sound";
    private static final String KEY_RECV_SOUND = "recv_sound";
    private static final String KEY_SEND_SOUND_URI = "send_sound_uri";
    private static final String KEY_RECV_SOUND_URI = "recv_sound_uri";

    private SharedPreferences prefs;
    private static AppPreferences instance;

    public static AppPreferences getInstance(Context context) {
        if (instance == null) instance = new AppPreferences(context.getApplicationContext());
        return instance;
    }

    private AppPreferences(Context context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public String getUserName() { return prefs.getString(KEY_USER_NAME, ""); }
    public void setUserName(String name) { prefs.edit().putString(KEY_USER_NAME, name).apply(); }

    public boolean isDarkMode() { return prefs.getBoolean(KEY_DARK_MODE, false); }
    public void setDarkMode(boolean dark) { prefs.edit().putBoolean(KEY_DARK_MODE, dark).apply(); }

    public float getFontSize() { return prefs.getFloat(KEY_FONT_SIZE, 14f); }
    public void setFontSize(float size) { prefs.edit().putFloat(KEY_FONT_SIZE, size).apply(); }

    public int getFontColor() { return prefs.getInt(KEY_FONT_COLOR, Color.BLACK); }
    public void setFontColor(int color) { prefs.edit().putInt(KEY_FONT_COLOR, color).apply(); }

    public String getFontType() { return prefs.getString(KEY_FONT_TYPE, "default"); }
    public void setFontType(String type) { prefs.edit().putString(KEY_FONT_TYPE, type).apply(); }

    public int getBgColor() { return prefs.getInt(KEY_BG_COLOR, Color.WHITE); }
    public void setBgColor(int color) { prefs.edit().putInt(KEY_BG_COLOR, color).apply(); }

    public int getSendSound() { return prefs.getInt(KEY_SEND_SOUND, 0); }
    public void setSendSound(int resId) { prefs.edit().putInt(KEY_SEND_SOUND, resId).apply(); }

    public int getRecvSound() { return prefs.getInt(KEY_RECV_SOUND, 0); }
    public void setRecvSound(int resId) { prefs.edit().putInt(KEY_RECV_SOUND, resId).apply(); }

    public String getSendSoundUri() { return prefs.getString(KEY_SEND_SOUND_URI, null); }
    public void setSendSoundUri(String uri) { prefs.edit().putString(KEY_SEND_SOUND_URI, uri).apply(); }

    public String getRecvSoundUri() { return prefs.getString(KEY_RECV_SOUND_URI, null); }
    public void setRecvSoundUri(String uri) { prefs.edit().putString(KEY_RECV_SOUND_URI, uri).apply(); }
}
