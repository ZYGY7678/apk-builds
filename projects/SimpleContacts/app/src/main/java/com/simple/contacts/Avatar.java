package com.simple.contacts;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.util.LruCache;
import android.widget.TextView;

import java.io.IOException;
import java.io.InputStream;

/** תמונה עגולה של איש קשר, או עיגול צבעוני עם האות הראשונה. */
final class Avatar {
    private static final int[] COLORS = {
            0xFF1E88E5, 0xFF43A047, 0xFFF4511E, 0xFF8E24AA, 0xFF00897B,
            0xFFE53935, 0xFF3949AB, 0xFFFB8C00, 0xFF6D4C41, 0xFF546E7A
    };
    private static final LruCache<String, Bitmap> CACHE = new LruCache<String, Bitmap>(80);

    private Avatar() {}

    static void clearCache() {
        CACHE.evictAll();
    }

    static void bind(TextView view, String name, String photoUri, int size) {
        Bitmap photo = null;
        if (photoUri != null) {
            String key = photoUri + "@" + size;
            photo = CACHE.get(key);
            if (photo == null) {
                Bitmap raw = decode(view.getContext().getContentResolver(), Uri.parse(photoUri), size, true);
                if (raw != null) {
                    photo = circle(raw);
                    CACHE.put(key, photo);
                }
            }
        }
        if (photo != null) {
            view.setText("");
            view.setBackground(new BitmapDrawable(view.getResources(), photo));
            return;
        }

        String n = name == null ? "" : name.trim();
        String initial = "#";
        if (n.length() > 0) {
            int cp = n.codePointAt(0);
            if (Character.isLetter(cp)) {
                initial = new String(Character.toChars(Character.toUpperCase(cp)));
            }
        }
        view.setText(initial);
        view.setBackgroundResource(R.drawable.bg_avatar);
        Drawable bg = view.getBackground().mutate();
        if (bg instanceof GradientDrawable) {
            ((GradientDrawable) bg).setColor(COLORS[(n.hashCode() & 0x7fffffff) % COLORS.length]);
        }
    }

    /** טוען תמונה בגודל מוקטן; square=true חותך לריבוע מהמרכז. */
    static Bitmap decode(ContentResolver cr, Uri uri, int size, boolean square) {
        InputStream in = null;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            in = cr.openInputStream(uri);
            if (in == null) return null;
            BitmapFactory.decodeStream(in, null, bounds);
            in.close();

            int sample = 1;
            while (bounds.outWidth / (sample * 2) >= size && bounds.outHeight / (sample * 2) >= size) {
                sample *= 2;
            }
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            in = cr.openInputStream(uri);
            if (in == null) return null;
            Bitmap b = BitmapFactory.decodeStream(in, null, opts);
            if (b == null || !square) return b;

            int w = b.getWidth();
            int h = b.getHeight();
            int s = Math.min(w, h);
            if (w != h) b = Bitmap.createBitmap(b, (w - s) / 2, (h - s) / 2, s, s);
            if (s > size) b = Bitmap.createScaledBitmap(b, size, size, true);
            return b;
        } catch (Exception e) {
            return null;
        } catch (OutOfMemoryError e) {
            return null;
        } finally {
            if (in != null) {
                try { in.close(); } catch (IOException ignored) {}
            }
        }
    }

    private static Bitmap circle(Bitmap src) {
        int s = Math.min(src.getWidth(), src.getHeight());
        Bitmap out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setShader(new BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        canvas.drawCircle(s / 2f, s / 2f, s / 2f, paint);
        return out;
    }
}