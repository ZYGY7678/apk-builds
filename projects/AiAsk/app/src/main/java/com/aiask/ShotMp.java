package com.aiask;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.os.Handler;
import android.util.DisplayMetrics;
import android.view.WindowManager;
import java.nio.ByteBuffer;

/** צילום מסך דרך MediaProjection (אנדרואיד 5-10) */
public class ShotMp {
    public static void take(Context ctx, final Handler h, final Shot.Cb cb) {
        try {
            DisplayMetrics dm = new DisplayMetrics();
            ((WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay().getRealMetrics(dm);
            final int w = dm.widthPixels, hgt = dm.heightPixels;
            final ImageReader ir = ImageReader.newInstance(w, hgt, PixelFormat.RGBA_8888, 2);
            final VirtualDisplay vd = ((MediaProjection) Shot.mp).createVirtualDisplay("aiask", w, hgt,
                    dm.densityDpi, 16, ir.getSurface(), null, h);
            final boolean[] done = new boolean[1];
            ir.setOnImageAvailableListener(new ImageReader.OnImageAvailableListener() {
                @Override public void onImageAvailable(ImageReader r) {
                    if (done[0]) return;
                    Image img = null;
                    try {
                        img = r.acquireLatestImage();
                        if (img == null) return;
                        done[0] = true;
                        Image.Plane p = img.getPlanes()[0];
                        ByteBuffer buf = p.getBuffer();
                        int pix = p.getPixelStride(), row = p.getRowStride();
                        Bitmap full = Bitmap.createBitmap(row / pix, hgt, Bitmap.Config.ARGB_8888);
                        full.copyPixelsFromBuffer(buf);
                        Bitmap b = Bitmap.createBitmap(full, 0, 0, w, hgt);
                        if (b != full) full.recycle();
                        cb.done(b, null);
                    } catch (Exception e) {
                        done[0] = true;
                        cb.done(null, "שגיאה בצילום המסך");
                    } finally {
                        if (img != null) img.close();
                        try { vd.release(); r.close(); } catch (Exception e) { }
                    }
                }
            }, h);
            h.postDelayed(new Runnable() {
                @Override public void run() {
                    if (done[0]) return;
                    done[0] = true;
                    try { vd.release(); ir.close(); } catch (Exception e) { }
                    cb.done(null, "צילום המסך נתקע");
                }
            }, 3000);
        } catch (Exception e) {
            Shot.mp = null;
            cb.done(null, "NEED_PERM");
        }
    }
}