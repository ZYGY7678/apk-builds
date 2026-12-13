package com.keyplayer.app.util;

import android.content.ContentUris;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.util.LruCache;

import com.keyplayer.app.data.Song;

import java.io.File;
import java.io.FileDescriptor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * תמונת אלבום (שלב 4, אופציונלית). המקורות בסדר: MediaStore (albumart), תמונה מוטמעת בקובץ,
 * folder.jpg / cover.jpg בתיקיית השיר. הטעינה ברקע, והתוצאה חוזרת בתהליכון הראשי.
 * שלב 14 יוסיף הגדרה לבחירת המקורות.
 */
public final class AlbumArt {
    public interface Callback {
        /** bitmap = null כשאין תמונה. */
        void done(long songId, Bitmap bitmap);
    }

    private static final String[] FOLDER_FILES = {
            "folder.jpg", "cover.jpg", "folder.png", "cover.png", "albumart.jpg", "front.jpg"
    };
    private static final Uri ART_URI = Uri.parse("content://media/external/audio/albumart");

    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final LruCache<Long, Bitmap> CACHE = new LruCache<Long, Bitmap>(6);
    private static final Bitmap NONE = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888);

    private AlbumArt() {}

    public static void load(final Context ctx, final Song song, final int sizePx, final Callback cb) {
        Bitmap hit = CACHE.get(song.id);
        if (hit != null) {
            cb.done(song.id, hit == NONE ? null : hit);
            return;
        }
        final Context app = ctx.getApplicationContext();
        EXEC.execute(new Runnable() {
            @Override public void run() {
                Bitmap b = null;
                try {
                    b = fromMediaStore(app, song, sizePx);
                    if (b == null) b = fromEmbedded(song, sizePx);
                    if (b == null) b = fromFolder(song, sizePx);
                } catch (Throwable ignored) {
                    // כל כשל בפענוח = אין תמונה, לא מפילים את האפליקציה
                }
                final Bitmap result = b;
                CACHE.put(song.id, result == null ? NONE : result);
                MAIN.post(new Runnable() {
                    @Override public void run() { cb.done(song.id, result); }
                });
            }
        });
    }

    // ---------------------------------------------------------------- מקורות

    private static Bitmap fromMediaStore(Context c, Song s, int size) {
        if (s.albumId <= 0) return null;
        ParcelFileDescriptor pfd = null;
        try {
            Uri uri = ContentUris.withAppendedId(ART_URI, s.albumId);
            pfd = c.getContentResolver().openFileDescriptor(uri, "r");
            if (pfd == null) return null;
            FileDescriptor fd = pfd.getFileDescriptor();
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFileDescriptor(fd, null, o);
            o.inSampleSize = sample(o.outWidth, o.outHeight, size);
            o.inJustDecodeBounds = false;
            return BitmapFactory.decodeFileDescriptor(fd, null, o);
        } catch (Exception e) {
            return null;
        } finally {
            if (pfd != null) {
                try {
                    pfd.close();
                } catch (Exception ignored) {
                }
            }
        }
    }

    private static Bitmap fromEmbedded(Song s, int size) {
        if (s.path.length() == 0 || !new File(s.path).exists()) return null;
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try {
            r.setDataSource(s.path);
            byte[] data = r.getEmbeddedPicture();
            if (data == null || data.length == 0) return null;
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, o);
            o.inSampleSize = sample(o.outWidth, o.outHeight, size);
            o.inJustDecodeBounds = false;
            return BitmapFactory.decodeByteArray(data, 0, data.length, o);
        } catch (Exception e) {
            return null;
        } finally {
            try {
                r.release();
            } catch (Exception ignored) {
            }
        }
    }

    private static Bitmap fromFolder(Song s, int size) {
        if (s.folder.length() == 0) return null;
        for (String name : FOLDER_FILES) {
            File f = new File(s.folder, name);
            if (!f.isFile()) continue;
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getAbsolutePath(), o);
            o.inSampleSize = sample(o.outWidth, o.outHeight, size);
            o.inJustDecodeBounds = false;
            Bitmap b = BitmapFactory.decodeFile(f.getAbsolutePath(), o);
            if (b != null) return b;
        }
        return null;
    }

    private static int sample(int w, int h, int target) {
        int n = 1;
        if (w <= 0 || h <= 0 || target <= 0) return n;
        while ((w / (n * 2)) >= target && (h / (n * 2)) >= target) n *= 2;
        return n;
    }
}
