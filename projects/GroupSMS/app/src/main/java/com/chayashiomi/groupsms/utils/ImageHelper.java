package com.chayashiomi.groupsms.utils;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.widget.ImageView;

public class ImageHelper {

    /**
     * Load image from path into ImageView,
     * or draw a circle with initial letter if no image.
     */
    public static void loadAvatar(ImageView imageView, String imagePath, String name, int bgColor) {
        if (imagePath != null && !imagePath.isEmpty()) {
            Bitmap bmp = BitmapFactory.decodeFile(imagePath);
            if (bmp != null) {
                imageView.setImageBitmap(bmp);
                return;
            }
        }
        // fallback: draw initial
        String initial = (name != null && !name.isEmpty())
            ? String.valueOf(name.charAt(0)).toUpperCase()
            : "?";
        imageView.setImageBitmap(makeInitialBitmap(initial, bgColor));
    }

    public static Bitmap makeInitialBitmap(String initial, int bgColor) {
        int size = 120;
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);

        Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        bgPaint.setColor(bgColor);
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, bgPaint);

        Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(52);
        textPaint.setTextAlign(Paint.Align.CENTER);

        Rect bounds = new Rect();
        textPaint.getTextBounds(initial, 0, initial.length(), bounds);
        float y = size / 2f - bounds.exactCenterY();
        canvas.drawText(initial, size / 2f, y, textPaint);

        return bmp;
    }

    // Colors for avatars based on name hash
    public static int getAvatarColor(String name) {
        int[] colors = {
            0xFF1976D2, 0xFF388E3C, 0xFFF57C00,
            0xFF7B1FA2, 0xFFE53935, 0xFF00796B,
            0xFF5D4037, 0xFF455A64
        };
        if (name == null || name.isEmpty()) return colors[0];
        int idx = Math.abs(name.hashCode()) % colors.length;
        return colors[idx];
    }
}
