package com.aiask;

import android.graphics.Bitmap;
import android.util.Base64;
import java.io.ByteArrayOutputStream;

public class Shot {
    /** MediaProjection (אנדרואיד 5-10), נשמר כאובייקט כדי לא לטעון מחלקות חדשות במכשירים ישנים */
    public static Object mp;

    public interface Cb { void done(Bitmap b, String err); }

    private static Bitmap fit(Bitmap b, int max) {
        int m = Math.max(b.getWidth(), b.getHeight());
        if (m <= max) return b;
        float f = (float) max / m;
        return Bitmap.createScaledBitmap(b, Math.round(b.getWidth() * f), Math.round(b.getHeight() * f), true);
    }

    public static Bitmap scaled(Bitmap b) { return fit(b, 1280); }
    public static Bitmap thumb(Bitmap b) { return fit(b, 480); }

    public static String toB64(Bitmap b) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        b.compress(Bitmap.CompressFormat.JPEG, 80, o);
        return Base64.encodeToString(o.toByteArray(), Base64.NO_WRAP);
    }
}