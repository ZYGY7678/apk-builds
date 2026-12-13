package com.nokia.snake;

import android.content.Context;
import android.content.SharedPreferences;

public class GameSettings {

    private static final String PREFS = "snake_prefs";
    private static final String KEY_SPEED = "speed";
    private static final String KEY_GRID = "grid";
    private static final String KEY_SOUND = "sound";

    public static final int SPEED_SLOW = 0;
    public static final int SPEED_NORMAL = 1;
    public static final int SPEED_FAST = 2;

    public static final int GRID_SMALL = 0;
    public static final int GRID_MEDIUM = 1;
    public static final int GRID_LARGE = 2;

    public static int getSpeed(Context ctx) {
        return prefs(ctx).getInt(KEY_SPEED, SPEED_NORMAL);
    }

    public static void setSpeed(Context ctx, int speed) {
        prefs(ctx).edit().putInt(KEY_SPEED, speed).apply();
    }

    public static int getGrid(Context ctx) {
        return prefs(ctx).getInt(KEY_GRID, GRID_MEDIUM);
    }

    public static void setGrid(Context ctx, int grid) {
        prefs(ctx).edit().putInt(KEY_GRID, grid).apply();
    }

    public static boolean isSoundOn(Context ctx) {
        return prefs(ctx).getBoolean(KEY_SOUND, true);
    }

    public static void setSoundOn(Context ctx, boolean on) {
        prefs(ctx).edit().putBoolean(KEY_SOUND, on).apply();
    }

    // Returns tick interval in milliseconds
    public static int getTickMs(Context ctx) {
        switch (getSpeed(ctx)) {
            case SPEED_SLOW: return 300;
            case SPEED_FAST: return 100;
            default: return 180;
        }
    }

    // Returns cell size in pixels based on grid setting
    public static int getCellSize(Context ctx, int screenWidth, int screenHeight) {
        int minDim = Math.min(screenWidth, screenHeight);
        switch (getGrid(ctx)) {
            case GRID_SMALL: return minDim / 25;
            case GRID_LARGE: return minDim / 12;
            default: return minDim / 18;
        }
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
