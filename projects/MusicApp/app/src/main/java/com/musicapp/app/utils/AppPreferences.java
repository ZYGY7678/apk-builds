package com.musicapp.app.utils;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

public class AppPreferences {
    private static final String PREF_NAME = "MusicAppPrefs";
    private static final String KEY_FONT_SIZE = "font_size";
    private static final String KEY_FONT_COLOR = "font_color";
    private static final String KEY_JUMP_SECONDS = "jump_seconds";
    private static final String KEY_FAVORITES = "favorites";

    private SharedPreferences prefs;

    public AppPreferences(Context context) {
        prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public int getFontSize() {
        return prefs.getInt(KEY_FONT_SIZE, 16);
    }

    public void setFontSize(int size) {
        prefs.edit().putInt(KEY_FONT_SIZE, size).apply();
    }

    public int getFontColor() {
        return prefs.getInt(KEY_FONT_COLOR, 0xFFFFFFFF);
    }

    public void setFontColor(int color) {
        prefs.edit().putInt(KEY_FONT_COLOR, color).apply();
    }

    public int getJumpSeconds() {
        return prefs.getInt(KEY_JUMP_SECONDS, 10);
    }

    public void setJumpSeconds(int seconds) {
        prefs.edit().putInt(KEY_JUMP_SECONDS, seconds).apply();
    }

    public Set<String> getFavoriteIds() {
        return prefs.getStringSet(KEY_FAVORITES, new HashSet<String>());
    }

    public void saveFavoriteIds(Set<String> ids) {
        prefs.edit().putStringSet(KEY_FAVORITES, ids).apply();
    }

    public boolean isFavorite(long songId) {
        return getFavoriteIds().contains(String.valueOf(songId));
    }

    public void toggleFavorite(long songId) {
        Set<String> favs = new HashSet<>(getFavoriteIds());
        String id = String.valueOf(songId);
        if (favs.contains(id)) {
            favs.remove(id);
        } else {
            favs.add(id);
        }
        saveFavoriteIds(favs);
    }
}

// (סגירה ידנית של הקובץ – ראה למטה)