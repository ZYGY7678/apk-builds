package com.keyplayer.app.ui.widget;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.keyplayer.app.ui.Theme;
import com.keyplayer.app.util.Dp;
import com.keyplayer.app.util.KeyAction;

/**
 * מציג תמונה במסך מלא עם הגדלה והזזה במקשים. כל המקשים מגיעים אליו מ-KeyDispatcher (כמו OverlayMenu),
 * ולכן ←→ כאן מזיזים את התמונה ולא מחליפים כרטיסייה.
 *   ↑ / ↓        הגדלה / הקטנה (החזקה = רציף)
 *   ← →  או 4 6  הזזה שמאלה / ימינה
 *   2 / 8        הזזה למעלה / למטה
 *   OK או 5      זום מהיר (פעם ראשונה x2.5, אחר כך חזרה להתאמה למסך)
 *   Back / אפשרויות  סגירה
 */
public class ImageViewer extends FrameLayout {
    public interface Listener {
        void onDismiss();
    }

    private static final float MAX_ZOOM = 8f;
    private static final float STEP = 1.4f;
    private static final float QUICK_ZOOM = 2.5f;
    private static final float PAN = 0.25f;   // חלק מהחלון הגלוי בכל הזזה

    private final ZoomView zoom;
    private final TextView level;
    private final Listener listener;
    private boolean dismissed;

    /** host = אזור התוכן (כך הכותרת והפס התחתון נשארים גלויים). */
    public static ImageViewer show(ViewGroup host, String title, Listener l) {
        ImageViewer v = new ImageViewer(host.getContext(), title, l);
        host.addView(v, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return v;
    }

    private ImageViewer(Context c, String title, Listener l) {
        super(c);
        this.listener = l;
        setBackgroundColor(Color.BLACK);
        setClickable(true);

        zoom = new ZoomView(c);
        addView(zoom, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView top = label(c, title, 13, 0xFFFFFFFF);
        top.setSingleLine(true);
        top.setEllipsize(android.text.TextUtils.TruncateAt.END);
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP);
        addView(top, tp);

        level = label(c, "", 12, Theme.accent);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.START);
        addView(level, lp);

        TextView hint = label(c, "\u2191\u2193 זום \u00B7 \u2190\u2192 הזזה \u00B7 2/8 מעלה/מטה", 11, 0xFFBBBBBB);
        hint.setSingleLine(true);
        FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.END);
        addView(hint, hp);
        updateLevel();
    }

    private TextView label(Context c, String text, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setBackgroundColor(0x99000000);
        t.setPadding(Dp.px(8), Dp.px(3), Dp.px(8), Dp.px(3));
        return t;
    }

    /** התמונה מגיעה אחרי טעינה ברקע. */
    public void setBitmap(Bitmap b) {
        if (dismissed) return;
        zoom.setBitmap(b);
        updateLevel();
    }

    private void updateLevel() {
        String z = zoom.zoom() < 1.05f ? "התאמה למסך" : "x" + (Math.round(zoom.zoom() * 10f) / 10f);
        level.setText(z);
    }

    /** כל מקש שמגיע בזמן שהמציג פתוח. */
    public void onAction(KeyAction a) {
        switch (a) {
            case UP:
                zoom.zoomBy(STEP);
                break;
            case DOWN:
                zoom.zoomBy(1f / STEP);
                break;
            case LEFT:
            case PREVIOUS:
                zoom.pan(-PAN, 0f);
                break;
            case RIGHT:
            case NEXT:
                zoom.pan(PAN, 0f);
                break;
            case VOLUME_UP:
                zoom.pan(0f, -PAN);
                break;
            case VOLUME_DOWN:
                zoom.pan(0f, PAN);
                break;
            case OK:
            case PLAY_PAUSE:
                zoom.setZoom(zoom.zoom() < 1.05f ? QUICK_ZOOM : 1f);
                break;
            case BACK:
            case OPTIONS:
                dismiss();
                return;
            default:
                return;
        }
        updateLevel();
    }

    public void dismiss() {
        if (dismissed) return;
        dismissed = true;
        zoom.release();
        ViewParent p = getParent();
        if (p instanceof ViewGroup) ((ViewGroup) p).removeView(this);
        listener.onDismiss();
    }

    // ---------------------------------------------------------------- ציור

    /** תמונה + זום + מרכז חלון הצפייה (בקואורדינטות התמונה). זום 1 = התאמה למסך. */
    private static final class ZoomView extends View {
        private Bitmap bmp;
        private float zoom = 1f;
        private float cx, cy;
        private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final Matrix m = new Matrix();

        ZoomView(Context c) {
            super(c);
        }

        void setBitmap(Bitmap b) {
            bmp = b;
            zoom = 1f;
            if (b != null) {
                cx = b.getWidth() / 2f;
                cy = b.getHeight() / 2f;
            }
            invalidate();
        }

        void release() {
            bmp = null;
        }

        float zoom() {
            return zoom;
        }

        void setZoom(float z) {
            zoom = Math.max(1f, Math.min(MAX_ZOOM, z));
            invalidate();
        }

        void zoomBy(float f) {
            setZoom(zoom * f);
        }

        /** dx, dy = חלק מהחלון הגלוי (-0.25 = רבע חלון שמאלה). */
        void pan(float dx, float dy) {
            if (bmp == null || getWidth() == 0 || getHeight() == 0) return;
            float sc = scale();
            cx += dx * (getWidth() / sc);
            cy += dy * (getHeight() / sc);
            invalidate();
        }

        private float scale() {
            float fit = Math.min((float) getWidth() / bmp.getWidth(), (float) getHeight() / bmp.getHeight());
            return fit * zoom;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            Bitmap b = bmp;
            if (b == null || getWidth() == 0 || getHeight() == 0) return;
            float vw = getWidth(), vh = getHeight();
            float sc = scale();
            float halfW = vw / (2f * sc), halfH = vh / (2f * sc);
            // התמונה קטנה מהחלון: ממורכזת. אחרת המרכז לא יוצא מגבולות התמונה.
            if (2f * halfW >= b.getWidth()) cx = b.getWidth() / 2f;
            else cx = Math.max(halfW, Math.min(b.getWidth() - halfW, cx));
            if (2f * halfH >= b.getHeight()) cy = b.getHeight() / 2f;
            else cy = Math.max(halfH, Math.min(b.getHeight() - halfH, cy));
            m.setScale(sc, sc);
            m.postTranslate(vw / 2f - cx * sc, vh / 2f - cy * sc);
            canvas.drawBitmap(b, m, paint);
        }
    }
}
