package com.keyplayer.app.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.DisplayMetrics;

import com.keyplayer.app.ui.widget.KeyIcons;

import java.util.HashMap;

/**
 * שלב 16: אייקוני הקו של האפליקציה כ-Bitmap, עבור RemoteViews (ווידג'ט והתראה ב-API 19-20),
 * שם אי אפשר להשתמש ב-View מצויר בקוד. מטמון לפי סוג, גודל, צבע ומילוי.
 */
public final class IconBitmaps {
    /** סוג נוסף (מעבר ל-KeyIcons): X לסגירה. */
    public static final int CLOSE = 100;

    private static final HashMap<String, Bitmap> CACHE = new HashMap<String, Bitmap>();

    private IconBitmaps() {}

    public static int px(Context c, float dp) {
        DisplayMetrics m = c.getResources().getDisplayMetrics();
        return Math.max(1, Math.round(dp * m.density));
    }

    /** filled: מילוי (כוכב מועדף פעיל, משולשי נגן). */
    public static synchronized Bitmap get(int type, int sizePx, int color, boolean filled) {
        String key = type + ":" + sizePx + ":" + color + ":" + filled;
        Bitmap b = CACHE.get(key);
        if (b != null && !b.isRecycled()) return b;
        b = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        float k = sizePx / 24f;
        cv.scale(k, k);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        if (type == CLOSE) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2f);
            p.setStrokeCap(Paint.Cap.ROUND);
            cv.drawLine(6, 6, 18, 18, p);
            cv.drawLine(18, 6, 6, 18, p);
        } else {
            if (filled) fill(cv, type, color);
            KeyIcons.draw(cv, type, p);
        }
        if (CACHE.size() > 80) CACHE.clear();
        CACHE.put(key, b);
        return b;
    }

    private static void fill(Canvas cv, int type, int color) {
        Paint f = new Paint(Paint.ANTI_ALIAS_FLAG);
        f.setColor(color);
        f.setStyle(Paint.Style.FILL);
        Path p = new Path();
        switch (type) {
            case KeyIcons.STAR:
                p.moveTo(12, 3);
                p.lineTo(14.6f, 9);
                p.lineTo(21, 9.5f);
                p.lineTo(16.2f, 13.8f);
                p.lineTo(17.7f, 20.2f);
                p.lineTo(12, 16.9f);
                p.lineTo(6.3f, 20.2f);
                p.lineTo(7.8f, 13.8f);
                p.lineTo(3, 9.5f);
                p.lineTo(9.4f, 9);
                p.close();
                break;
            case KeyIcons.PLAY:
                p.moveTo(7, 4);
                p.lineTo(19, 12);
                p.lineTo(7, 20);
                p.close();
                break;
            case KeyIcons.NEXT:
                p.moveTo(5, 5);
                p.lineTo(15, 12);
                p.lineTo(5, 19);
                p.close();
                break;
            case KeyIcons.PREV:
                p.moveTo(19, 5);
                p.lineTo(9, 12);
                p.lineTo(19, 19);
                p.close();
                break;
            default:
                return;
        }
        cv.drawPath(p, f);
    }

    /** ממוצע צבע של תמונה (לצבע ההתראה לפי האלבום). הכהיה כדי שאייקונים לבנים יהיו קריאים. */
    public static int dominantDark(Bitmap src, int fallback) {
        if (src == null || src.isRecycled()) return fallback;
        try {
            Bitmap one = Bitmap.createScaledBitmap(src, 1, 1, true);
            int c = one.getPixel(0, 0);
            if (one != src) one.recycle();
            int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, bl = c & 0xFF;
            float lum = (0.299f * r + 0.587f * g + 0.114f * bl) / 255f;
            float f = lum > 0.38f ? 0.38f / lum : 1f;
            return 0xFF000000 | (Math.round(r * f) << 16) | (Math.round(g * f) << 8) | Math.round(bl * f);
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    public static boolean isLight(int color) {
        int r = (color >> 16) & 0xFF, g = (color >> 8) & 0xFF, b = color & 0xFF;
        return (0.299f * r + 0.587f * g + 0.114f * b) / 255f > 0.6f;
    }
}