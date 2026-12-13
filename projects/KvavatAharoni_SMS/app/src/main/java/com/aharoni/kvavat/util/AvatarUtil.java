package com.aharoni.kvavat.util;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;

public class AvatarUtil {

    private static final int[] COLORS = {
        0xFF1ABC9C, 0xFF2ECC71, 0xFF3498DB, 0xFF9B59B6,
        0xFFE74C3C, 0xFFE67E22, 0xFFF39C12, 0xFF16A085,
        0xFF27AE60, 0xFF2980B9, 0xFF8E44AD, 0xFFC0392B
    };

    public static Bitmap createAvatar(String name, int sizePx) {
        String initials = getInitials(name);
        int color = getColorForName(name);

        Bitmap bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);

        Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        bgPaint.setColor(color);
        canvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2f, bgPaint);

        Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(sizePx * 0.4f);
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        textPaint.setTextAlign(Paint.Align.CENTER);

        float x = sizePx / 2f;
        float y = sizePx / 2f - (textPaint.descent() + textPaint.ascent()) / 2;
        canvas.drawText(initials, x, y, textPaint);

        return bitmap;
    }

    private static String getInitials(String name) {
        if (name == null || name.trim().isEmpty()) return "?";
        String[] parts = name.trim().split("\\s+");
        if (parts.length >= 2) {
            return String.valueOf(parts[0].charAt(0)).toUpperCase();
        }
        return String.valueOf(name.charAt(0)).toUpperCase();
    }

    private static int getColorForName(String name) {
        if (name == null || name.isEmpty()) return COLORS[0];
        int hash = Math.abs(name.hashCode());
        return COLORS[hash % COLORS.length];
    }
}
