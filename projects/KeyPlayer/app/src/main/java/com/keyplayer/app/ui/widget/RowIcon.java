package com.keyplayer.app.ui.widget;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.widget.TextView;

import com.keyplayer.app.util.Dp;

/**
 * אייקון קו קטן לשורות תפריט והגדרות (מצויר בקוד, רשת 24x24, באותו סגנון של IconView).
 * נצמד לתחילת השורה כ-compound drawable, כך שהשורה עצמה (פוקוס, לחיצה, צבעים) לא משתנה.
 */
public final class RowIcon extends Drawable {
    public static final int EQ = 0, SLIDERS = 1, TIMER = 2, SCAN = 3, GEAR = 4, INFO = 5, HELP = 6,
            POWER = 7, THEME = 8, SEARCH = 9, LANG = 10, UI = 11, VOLUME = 12, TAG = 13,
            HEADPHONES = 14, BELL = 15, WIDGET = 16, LOCK = 17, BACKUP = 18, IMAGE = 19, PLAY = 20,
            SHUFFLE = 21, QUEUE = 22, PLAYLIST = 23, TRASH = 24, CLOSE = 25, DOT = 26;

    private final int type;
    private final int size = Dp.px(24);
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rf = new RectF();

    public RowIcon(int type, int color) {
        this.type = type;
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(color);
    }

    /** מצמיד אייקון בתחילת השורה (ימין ב-RTL). */
    public static void apply(TextView tv, int type, int color) {
        tv.setCompoundDrawablesRelativeWithIntrinsicBounds(new RowIcon(type, color), null, null, null);
        tv.setCompoundDrawablePadding(Dp.px(10));
    }

    /** אייקון לפריט תפריט אפשרויות כללי לפי המפתח שלו. */
    public static int forOption(String id) {
        if ("opt_scan".equals(id)) return SCAN;
        if ("opt_settings".equals(id)) return GEAR;
        if ("opt_eq".equals(id)) return EQ;
        if ("opt_sleep".equals(id)) return TIMER;
        if ("opt_theme".equals(id)) return THEME;
        if ("opt_about".equals(id)) return INFO;
        return DOT;
    }

    /** אייקון לפריט תפריט ייחודי למסך, לפי המילים בכיתוב. */
    public static int forLabel(String label) {
        if (label == null) return DOT;
        if (label.contains("תמונ")) return IMAGE;
        if (label.contains("ערבב")) return SHUFFLE;
        if (label.contains("נגן")) return PLAY;
        if (label.contains("סגור")) return CLOSE;
        if (label.contains("נקה")) return TRASH;
        if (label.contains("שמור")) return PLAYLIST;
        if (label.contains("תור")) return QUEUE;
        return DOT;
    }

    @Override public int getIntrinsicWidth() { return size; }

    @Override public int getIntrinsicHeight() { return size; }

    @Override public void setAlpha(int alpha) { p.setAlpha(alpha); }

    @Override public void setColorFilter(ColorFilter cf) { p.setColorFilter(cf); }

    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }

    // ---------------------------------------------------------------- ציור

    private void line(Canvas cv, float x1, float y1, float x2, float y2) {
        cv.drawLine(x1, y1, x2, y2, p);
    }

    private void poly(Canvas cv, boolean close, float... xy) {
        path.reset();
        path.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) path.lineTo(xy[i], xy[i + 1]);
        if (close) path.close();
        cv.drawPath(path, p);
    }

    private void dot(Canvas cv, float x, float y, float r) {
        p.setStyle(Paint.Style.FILL);
        cv.drawCircle(x, y, r, p);
        p.setStyle(Paint.Style.STROKE);
    }

    private void arc(Canvas cv, float l, float t, float r, float b, float start, float sweep) {
        rf.set(l, t, r, b);
        cv.drawArc(rf, start, sweep, false, p);
    }

    private void rrect(Canvas cv, float l, float t, float r, float b, float rad) {
        rf.set(l, t, r, b);
        cv.drawRoundRect(rf, rad, rad, p);
    }

    @Override
    public void draw(Canvas cv) {
        Rect b = getBounds();
        float s = Math.min(b.width(), b.height()) / 24f;
        cv.save();
        cv.translate(b.left + (b.width() - 24 * s) / 2f, b.top + (b.height() - 24 * s) / 2f);
        cv.scale(s, s);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2f);

        switch (type) {
            case EQ: {
                float[] xs = {6, 12, 18};
                float[] ks = {15, 9, 13};
                for (int i = 0; i < 3; i++) {
                    line(cv, xs[i], 4, xs[i], ks[i] - 2.4f);
                    line(cv, xs[i], ks[i] + 2.4f, xs[i], 20);
                    cv.drawCircle(xs[i], ks[i], 2.2f, p);
                }
                break;
            }
            case SLIDERS: {
                float[] ys = {6, 12, 18};
                float[] ks = {15, 8, 13};
                for (int i = 0; i < 3; i++) {
                    line(cv, 4, ys[i], ks[i] - 2.4f, ys[i]);
                    line(cv, ks[i] + 2.4f, ys[i], 20, ys[i]);
                    cv.drawCircle(ks[i], ys[i], 2.2f, p);
                }
                break;
            }
            case TIMER:
                cv.drawCircle(12, 13, 8, p);
                line(cv, 12, 13, 12, 8.5f);
                line(cv, 12, 13, 15.5f, 15);
                line(cv, 10, 3, 14, 3);
                break;
            case SCAN:
                arc(cv, 4, 4, 20, 20, 40, 280);
                p.setStyle(Paint.Style.FILL);
                poly(cv, true, 20.06f, 9.16f, 19.62f, 3.65f, 14.72f, 7.77f);
                p.setStyle(Paint.Style.STROKE);
                break;
            case GEAR:
                cv.drawCircle(12, 12, 3, p);
                cv.drawCircle(12, 12, 7, p);
                for (int k = 0; k < 8; k++) {
                    double a = Math.toRadians(k * 45);
                    float c = (float) Math.cos(a), sn = (float) Math.sin(a);
                    line(cv, 12 + 7 * c, 12 + 7 * sn, 12 + 10 * c, 12 + 10 * sn);
                }
                break;
            case INFO:
                cv.drawCircle(12, 12, 9, p);
                line(cv, 12, 11, 12, 17);
                dot(cv, 12, 7.6f, 1.2f);
                break;
            case HELP:
                cv.drawCircle(12, 12, 9, p);
                path.reset();
                path.moveTo(9, 9.5f);
                path.quadTo(9, 6.5f, 12, 6.5f);
                path.quadTo(15, 6.5f, 15, 9.2f);
                path.quadTo(15, 11, 12.5f, 12);
                path.lineTo(12, 14);
                cv.drawPath(path, p);
                dot(cv, 12, 17.2f, 1.2f);
                break;
            case POWER:
                arc(cv, 5, 5, 19, 19, -60, 300);
                line(cv, 12, 3, 12, 12);
                break;
            case THEME:
                cv.drawCircle(12, 12, 9, p);
                rf.set(3, 3, 21, 21);
                p.setStyle(Paint.Style.FILL);
                cv.drawArc(rf, 90, 180, true, p);
                p.setStyle(Paint.Style.STROKE);
                break;
            case SEARCH:
                cv.drawCircle(10, 10, 6.5f, p);
                line(cv, 15, 15, 21, 21);
                break;
            case LANG:
                cv.drawCircle(12, 12, 9, p);
                line(cv, 3, 12, 21, 12);
                rf.set(8, 3, 16, 21);
                cv.drawOval(rf, p);
                break;
            case UI:
                rrect(cv, 3, 4, 21, 20, 2);
                line(cv, 3, 9, 21, 9);
                break;
            case VOLUME:
                poly(cv, true, 4, 9, 8, 9, 13, 5, 13, 19, 8, 15, 4, 15);
                arc(cv, 10, 7, 18, 17, -45, 90);
                arc(cv, 6, 3, 22, 21, -45, 90);
                break;
            case TAG:
                poly(cv, true, 3, 3, 12, 3, 21, 12, 12, 21, 3, 12);
                dot(cv, 8, 8, 1.5f);
                break;
            case HEADPHONES:
                arc(cv, 4, 3, 20, 19, 180, 180);
                p.setStyle(Paint.Style.FILL);
                rrect(cv, 3, 12, 7, 19, 1.5f);
                rrect(cv, 17, 12, 21, 19, 1.5f);
                p.setStyle(Paint.Style.STROKE);
                break;
            case BELL:
                path.reset();
                path.moveTo(6, 17);
                path.lineTo(6, 11);
                path.quadTo(6, 4.5f, 12, 4.5f);
                path.quadTo(18, 4.5f, 18, 11);
                path.lineTo(18, 17);
                cv.drawPath(path, p);
                line(cv, 4, 17, 20, 17);
                line(cv, 10, 20.5f, 14, 20.5f);
                break;
            case WIDGET:
                rrect(cv, 3, 3, 10.5f, 10.5f, 1.5f);
                rrect(cv, 3, 13.5f, 10.5f, 21, 1.5f);
                rrect(cv, 13.5f, 13.5f, 21, 21, 1.5f);
                p.setStyle(Paint.Style.FILL);
                rrect(cv, 13.5f, 3, 21, 10.5f, 1.5f);
                p.setStyle(Paint.Style.STROKE);
                break;
            case LOCK:
                rrect(cv, 5, 11, 19, 21, 2);
                arc(cv, 8, 3, 16, 13, 180, 180);
                line(cv, 8, 8, 8, 11);
                line(cv, 16, 8, 16, 11);
                dot(cv, 12, 16, 1.3f);
                break;
            case BACKUP:
                line(cv, 12, 3, 12, 15);
                poly(cv, false, 7.5f, 10.5f, 12, 15, 16.5f, 10.5f);
                poly(cv, false, 4, 15, 4, 20, 20, 20, 20, 15);
                break;
            case IMAGE:
                rrect(cv, 3, 4, 21, 20, 2);
                dot(cv, 8.5f, 9.5f, 1.8f);
                poly(cv, false, 3.5f, 17, 9, 12.5f, 13, 16, 16, 13.5f, 20.5f, 17.5f);
                break;
            case PLAY:
                cv.drawCircle(12, 12, 9, p);
                poly(cv, true, 10, 8, 16, 12, 10, 16);
                break;
            case SHUFFLE:
                poly(cv, false, 3, 7, 7, 7, 17, 17, 20, 17);
                poly(cv, false, 3, 17, 7, 17, 10, 13.5f);
                poly(cv, false, 14, 10.5f, 17, 7, 20, 7);
                poly(cv, false, 17.5f, 14.5f, 20.5f, 17, 17.5f, 19.5f);
                poly(cv, false, 17.5f, 4.5f, 20.5f, 7, 17.5f, 9.5f);
                break;
            case QUEUE:
                line(cv, 4, 6, 20, 6);
                line(cv, 4, 12, 12, 12);
                line(cv, 4, 18, 12, 18);
                poly(cv, true, 15, 11, 21, 15.5f, 15, 20);
                break;
            case PLAYLIST:
                line(cv, 3, 6, 16, 6);
                line(cv, 3, 12, 16, 12);
                line(cv, 3, 18, 10, 18);
                cv.drawCircle(16, 18, 2.5f, p);
                line(cv, 18.5f, 18, 18.5f, 9);
                break;
            case TRASH:
                line(cv, 4, 6, 20, 6);
                poly(cv, false, 9, 6, 9, 3, 15, 3, 15, 6);
                poly(cv, false, 6, 6, 7, 21, 17, 21, 18, 6);
                line(cv, 10, 10, 10, 17);
                line(cv, 14, 10, 14, 17);
                break;
            case CLOSE:
                line(cv, 6, 6, 18, 18);
                line(cv, 18, 6, 6, 18);
                break;
            case DOT:
            default:
                dot(cv, 12, 12, 3);
                break;
        }
        cv.restore();
    }
}
