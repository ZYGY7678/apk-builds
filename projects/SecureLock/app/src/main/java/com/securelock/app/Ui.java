package com.securelock.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Vibrator;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.TextView;
import java.security.MessageDigest;

public class Ui {
    public static final int BG = Color.parseColor("#0F1220");
    public static final int BG2 = Color.parseColor("#1A1440");
    public static final int CARD = Color.parseColor("#1B2038");
    public static final int ACCENT = Color.parseColor("#6C8CFF");
    public static final int RED = Color.parseColor("#FF4D6A");
    public static final int GREEN = Color.parseColor("#2EBD85");

    public static GradientDrawable round(int color, float r) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(r);
        return d;
    }
    public static int dp(Context c, int v) {
        return (int) (v * c.getResources().getDisplayMetrics().density);
    }
    public static Button button(Context c, String t, int color) {
        Button b = new Button(c);
        b.setText(t);
        b.setTextColor(Color.WHITE);
        b.setTextSize(16);
        b.setAllCaps(false);
        b.setBackgroundDrawable(round(color, dp(c, 16)));
        pressable(b);
        return b;
    }
    public static TextView text(Context c, String t, int size, int color) {
        TextView v = new TextView(c);
        v.setText(t);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setGravity(Gravity.CENTER);
        return v;
    }
    public static void pressable(View v) {
        v.setOnTouchListener(new View.OnTouchListener() {
            public boolean onTouch(View x, MotionEvent e) {
                int a = e.getAction();
                if (a == MotionEvent.ACTION_DOWN)
                    x.animate().scaleX(.92f).scaleY(.92f).setDuration(80).start();
                else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL)
                    x.animate().scaleX(1f).scaleY(1f).setDuration(180)
                        .setInterpolator(new OvershootInterpolator(3f)).start();
                return false;
            }
        });
    }
    public static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("sl", Context.MODE_PRIVATE);
    }
    public static boolean vibOn(Context c) { return prefs(c).getBoolean("vib", true); }
    public static void tick(Context c) {
        if (vibOn(c)) ((Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE)).vibrate(18);
    }
    public static void errorBuzz(Context c) {
        if (vibOn(c)) ((Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE))
            .vibrate(new long[]{0, 140, 70, 140, 70, 320}, -1);
    }
    public static void okBuzz(Context c) {
        if (vibOn(c)) ((Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE))
            .vibrate(new long[]{0, 30, 50, 60}, -1);
    }
    public static String hash(String pin) {
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(("sl$alt" + pin).getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte x : h) sb.append(String.format("%02x", x));
            return sb.toString();
        } catch (Exception e) { return ""; }
    }
}