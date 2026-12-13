package com.chayashiomi.groupsms.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;

public class PrefsManager {

    private static final String PREF_NAME = "groupsms_settings";

    private static final String KEY_USERNAME       = "username";
    private static final String KEY_DARK_MODE      = "dark_mode";
    private static final String KEY_FONT_SIZE       = "font_size";
    private static final String KEY_FONT_COLOR      = "font_color";
    private static final String KEY_BG_COLOR        = "bg_color";
    private static final String KEY_SEND_SOUND      = "send_sound";
    private static final String KEY_RECEIVE_SOUND   = "receive_sound";
    private static final String KEY_FONT_NAME       = "font_name";

    private SharedPreferences prefs;

    private static PrefsManager instance;

    private PrefsManager(Context ctx) {
        prefs = ctx.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static PrefsManager getInstance(Context ctx) {
        if (instance == null) instance = new PrefsManager(ctx);
        return instance;
    }

    public String getUsername() {
        return prefs.getString(KEY_USERNAME, "");
    }
    public void setUsername(String name) {
        prefs.edit().putString(KEY_USERNAME, name).apply();
    }

    public boolean isDarkMode() {
        return prefs.getBoolean(KEY_DARK_MODE, false);
    }
    public void setDarkMode(boolean dark) {
        prefs.edit().putBoolean(KEY_DARK_MODE, dark).apply();
    }

    public int getFontSize() {
        return prefs.getInt(KEY_FONT_SIZE, 16);
    }
    public void setFontSize(int size) {
        prefs.edit().putInt(KEY_FONT_SIZE, size).apply();
    }

    public int getFontColor() {
        return prefs.getInt(KEY_FONT_COLOR, Color.BLACK);
    }
    public void setFontColor(int color) {
        prefs.edit().putInt(KEY_FONT_COLOR, color).apply();
    }

    public int getBgColor() {
        return prefs.getInt(KEY_BG_COLOR, Color.WHITE);
    }
    public void setBgColor(int color) {
        prefs.edit().putInt(KEY_BG_COLOR, color).apply();
    }

    public String getSendSound() {
        return prefs.getString(KEY_SEND_SOUND, "default");
    }
    public void setSendSound(String path) {
        prefs.edit().putString(KEY_SEND_SOUND, path).apply();
    }

    public String getReceiveSound() {
        return prefs.getString(KEY_RECEIVE_SOUND, "default");
    }
    public void setReceiveSound(String path) {
        prefs.edit().putString(KEY_RECEIVE_SOUND, path).apply();
    }

    public String getFontName() {
        return prefs.getString(KEY_FONT_NAME, "default");
    }
    public void setFontName(String font) {
        prefs.edit().putString(KEY_FONT_NAME, font).apply();
    }
}
