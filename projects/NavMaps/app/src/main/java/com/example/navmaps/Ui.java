package com.example.navmaps;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.View;

import java.util.Calendar;

/** כלי עיצוב בסגנון Waze: צבעים, צורות מעוגלות, אייקונים ומד מהירות מצוירים בקוד. */
public final class Ui {
    private Ui() {}

    public static final class Pal {
        public boolean dark;
        public int bg, card, text, sub, hint, accent, stroke, press, good, bad, nav;
    }

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static Pal pal(Context c) {
        int mode = Prefs.i(c, Prefs.UI_THEME, 0);
        boolean dark;
        if (mode == 1) dark = true;
        else if (mode == 2) {
            int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
            dark = h >= 19 || h < 6;
        } else dark = false;
        Pal p = new Pal();
        p.dark = dark;
        p.good = 0xFF2ECC71; p.bad = 0xFFFF4D4F; p.nav = 0xFF1B2D45;
        if (dark) {
            p.bg = 0xFF0F1823; p.card = 0xFF1B2735; p.text = 0xFFF1F5F9; p.sub = 0xFF98A9BA;
            p.hint = 0xFF7A8B9C; p.accent = 0xFF33CCFF; p.stroke = 0xFF2B3A4B; p.press = 0xFF263647;
        } else {
            p.bg = 0xFFF4F7FA; p.card = 0xFFFFFFFF; p.text = 0xFF1D2B3A; p.sub = 0xFF6B7C8C;
            p.hint = 0xFF8A99A8; p.accent = 0xFF1E9BFF; p.stroke = 0xFFDCE4EC; p.press = 0xFFE3ECF5;
        }
        return p;
    }

    public static int alpha(int color, int a) { return (color & 0x00FFFFFF) | (a << 24); }

    public static GradientDrawable round(Context c, int fill, float radiusDp, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(c, radiusDp));
        if (stroke != 0) g.setStroke(Math.max(1, dp(c, 1)), stroke);
        return g;
    }

    /** רקע עם מצב לחוץ/ממוקד (חשוב למקשים). */
    public static StateListDrawable stateBg(Context c, int fill, int pressed, float radiusDp, int stroke) {
        StateListDrawable s = new StateListDrawable();
        GradientDrawable p = round(c, pressed, radiusDp, stroke);
        s.addState(new int[]{android.R.attr.state_pressed}, p);
        s.addState(new int[]{android.R.attr.state_focused}, p);
        s.addState(new int[]{}, round(c, fill, radiusDp, stroke));
        return s;
    }

    /** אייקון מצויר בקוד. */
    public static class Icon extends View {
        public static final int PLUS = 0, MINUS = 1, LOCATE = 2, GEAR = 3, SEARCH = 4, MAP = 5, CLOSE = 6, BACK = 7,
                TURN_LEFT = 8, TURN_RIGHT = 9, STRAIGHT = 10, UTURN = 11, ROUNDABOUT = 12, ARRIVE = 13,
                STAR = 14, SOUND = 15, MUTE = 16;
        private int type;
        private int color;
        private boolean filled;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        public Icon(Context c, int type, int color) {
            super(c);
            this.type = type;
            this.color = color;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
        }

        public void setColor(int c) { color = c; invalidate(); }
        public void setType(int t) { if (t != type) { type = t; invalidate(); } }
        public void setFilled(boolean f) { if (f != filled) { filled = f; invalidate(); } }

        private void head(Canvas cv, float x, float y, float dx, float dy, float s) {
            // ראש חץ בנקודה (x,y) לכיוון (dx,dy) מנורמל
            float px = -dy, py = dx;
            cv.drawLine(x, y, x - dx * s + px * s * 0.9f, y - dy * s + py * s * 0.9f, p);
            cv.drawLine(x, y, x - dx * s - px * s * 0.9f, y - dy * s - py * s * 0.9f, p);
        }

        private void turn(Canvas cv, float cx, float cy, float r, float s) {
            Path a = new Path();
            float x0 = cx - s * r * 0.3f;
            a.moveTo(x0, cy + r);
            a.lineTo(x0, cy + r * 0.15f);
            a.quadTo(x0, cy - r * 0.1f, x0 + s * r * 0.3f, cy - r * 0.1f);
            a.lineTo(cx + s * r * 0.85f, cy - r * 0.1f);
            cv.drawPath(a, p);
            head(cv, cx + s * r * 0.85f, cy - r * 0.1f, s, 0, r * 0.5f);
        }

        @Override
        protected void onDraw(Canvas cv) {
            float w = getWidth(), h = getHeight(), cx = w / 2, cy = h / 2;
            float m = Math.min(w, h);
            float r = m * 0.27f;
            p.setColor(color);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(2f, m * 0.075f));
            switch (type) {
                case PLUS:
                    cv.drawLine(cx - r, cy, cx + r, cy, p);
                    cv.drawLine(cx, cy - r, cx, cy + r, p);
                    break;
                case MINUS:
                    cv.drawLine(cx - r, cy, cx + r, cy, p);
                    break;
                case CLOSE:
                    cv.drawLine(cx - r * 0.8f, cy - r * 0.8f, cx + r * 0.8f, cy + r * 0.8f, p);
                    cv.drawLine(cx - r * 0.8f, cy + r * 0.8f, cx + r * 0.8f, cy - r * 0.8f, p);
                    break;
                case BACK: {
                    Path a = new Path();
                    a.moveTo(cx - r * 0.5f, cy - r);
                    a.lineTo(cx + r * 0.5f, cy);
                    a.lineTo(cx - r * 0.5f, cy + r);
                    cv.drawPath(a, p);
                    break;
                }
                case SEARCH:
                    cv.drawCircle(cx - r * 0.15f, cy - r * 0.15f, r * 0.75f, p);
                    cv.drawLine(cx + r * 0.4f, cy + r * 0.4f, cx + r * 1.0f, cy + r * 1.0f, p);
                    break;
                case LOCATE:
                    cv.drawCircle(cx, cy, r * 0.7f, p);
                    cv.drawLine(cx, cy - r * 1.25f, cx, cy - r * 0.9f, p);
                    cv.drawLine(cx, cy + r * 0.9f, cx, cy + r * 1.25f, p);
                    cv.drawLine(cx - r * 1.25f, cy, cx - r * 0.9f, cy, p);
                    cv.drawLine(cx + r * 0.9f, cy, cx + r * 1.25f, cy, p);
                    p.setStyle(Paint.Style.FILL);
                    cv.drawCircle(cx, cy, r * 0.28f, p);
                    break;
                case GEAR:
                    cv.drawCircle(cx, cy, r * 0.72f, p);
                    cv.drawCircle(cx, cy, r * 0.28f, p);
                    for (int i = 0; i < 8; i++) {
                        double ang = Math.PI / 4 * i;
                        float cs = (float) Math.cos(ang), sn = (float) Math.sin(ang);
                        cv.drawLine(cx + cs * r * 0.9f, cy + sn * r * 0.9f, cx + cs * r * 1.2f, cy + sn * r * 1.2f, p);
                    }
                    break;
                case MAP: {
                    Path a = new Path();
                    a.moveTo(cx - r, cy - r * 0.8f);
                    a.lineTo(cx - r / 3, cy - r);
                    a.lineTo(cx + r / 3, cy - r * 0.8f);
                    a.lineTo(cx + r, cy - r);
                    a.lineTo(cx + r, cy + r * 0.8f);
                    a.lineTo(cx + r / 3, cy + r);
                    a.lineTo(cx - r / 3, cy + r * 0.8f);
                    a.lineTo(cx - r, cy + r);
                    a.close();
                    cv.drawPath(a, p);
                    cv.drawLine(cx - r / 3, cy - r, cx - r / 3, cy + r * 0.8f, p);
                    cv.drawLine(cx + r / 3, cy - r * 0.8f, cx + r / 3, cy + r, p);
                    break;
                }
                case TURN_RIGHT: p.setStrokeWidth(Math.max(3f, m * 0.1f)); turn(cv, cx, cy, m * 0.34f, 1f); break;
                case TURN_LEFT:  p.setStrokeWidth(Math.max(3f, m * 0.1f)); turn(cv, cx, cy, m * 0.34f, -1f); break;
                case STRAIGHT: {
                    float rr = m * 0.34f;
                    p.setStrokeWidth(Math.max(3f, m * 0.1f));
                    cv.drawLine(cx, cy + rr, cx, cy - rr, p);
                    head(cv, cx, cy - rr, 0, -1, rr * 0.5f);
                    break;
                }
                case UTURN: {
                    float rr = m * 0.34f;
                    p.setStrokeWidth(Math.max(3f, m * 0.1f));
                    Path a = new Path();
                    a.moveTo(cx + rr * 0.4f, cy + rr);
                    a.lineTo(cx + rr * 0.4f, cy - rr * 0.2f);
                    a.arcTo(new RectF(cx - rr * 0.4f, cy - rr * 0.8f, cx + rr * 0.4f, cy + rr * 0.4f), 0, -180);
                    a.lineTo(cx - rr * 0.4f, cy + rr * 0.5f);
                    cv.drawPath(a, p);
                    head(cv, cx - rr * 0.4f, cy + rr * 0.55f, 0, 1, rr * 0.5f);
                    break;
                }
                case ROUNDABOUT: {
                    float rr = m * 0.34f;
                    p.setStrokeWidth(Math.max(3f, m * 0.09f));
                    cv.drawCircle(cx, cy + rr * 0.1f, rr * 0.45f, p);
                    cv.drawLine(cx, cy + rr, cx, cy + rr * 0.55f, p);
                    cv.drawLine(cx, cy - rr * 0.35f, cx, cy - rr, p);
                    head(cv, cx, cy - rr, 0, -1, rr * 0.45f);
                    break;
                }
                case ARRIVE: {
                    float rr = m * 0.34f;
                    p.setStrokeWidth(Math.max(3f, m * 0.09f));
                    cv.drawCircle(cx, cy - rr * 0.25f, rr * 0.6f, p);
                    cv.drawLine(cx - rr * 0.55f, cy + rr * 0.05f, cx, cy + rr, p);
                    cv.drawLine(cx + rr * 0.55f, cy + rr * 0.05f, cx, cy + rr, p);
                    p.setStyle(Paint.Style.FILL);
                    cv.drawCircle(cx, cy - rr * 0.25f, rr * 0.2f, p);
                    break;
                }
                case STAR: {
                    Path a = new Path();
                    float ro = r * 1.15f, ri = r * 0.5f;
                    for (int i = 0; i < 10; i++) {
                        double ang = -Math.PI / 2 + Math.PI / 5 * i;
                        float rad = (i % 2 == 0) ? ro : ri;
                        float x = cx + (float) Math.cos(ang) * rad, y = cy + 0.05f * m + (float) Math.sin(ang) * rad;
                        if (i == 0) a.moveTo(x, y); else a.lineTo(x, y);
                    }
                    a.close();
                    if (filled) p.setStyle(Paint.Style.FILL_AND_STROKE);
                    cv.drawPath(a, p);
                    break;
                }
                case SOUND:
                case MUTE: {
                    Path a = new Path();
                    a.moveTo(cx - r, cy - r * 0.4f);
                    a.lineTo(cx - r * 0.5f, cy - r * 0.4f);
                    a.lineTo(cx, cy - r * 0.9f);
                    a.lineTo(cx, cy + r * 0.9f);
                    a.lineTo(cx - r * 0.5f, cy + r * 0.4f);
                    a.lineTo(cx - r, cy + r * 0.4f);
                    a.close();
                    cv.drawPath(a, p);
                    if (type == SOUND) {
                        cv.drawArc(new RectF(cx - r * 0.3f, cy - r * 0.6f, cx + r * 0.8f, cy + r * 0.6f), -50, 100, false, p);
                    } else {
                        cv.drawLine(cx + r * 0.3f, cy - r * 0.5f, cx + r * 1.0f, cy + r * 0.5f, p);
                        cv.drawLine(cx + r * 0.3f, cy + r * 0.5f, cx + r * 1.0f, cy - r * 0.5f, p);
                    }
                    break;
                }
            }
        }
    }

    /** מד מהירות עגול בסגנון Waze + שלט מגבלת מהירות קטן. */
    public static class Speed extends View {
        private int speed, limit;
        private boolean over;
        private String unit = "קמ״ש";
        private Pal pal;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        public Speed(Context c, Pal pal) { super(c); this.pal = pal; p.setTextAlign(Paint.Align.CENTER); }

        public void setPal(Pal pal) { this.pal = pal; invalidate(); }

        public void set(int speed, String unit, int limit, boolean over) {
            if (speed == this.speed && limit == this.limit && over == this.over && unit.equals(this.unit)) return;
            this.speed = speed; this.unit = unit; this.limit = limit; this.over = over;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas cv) {
            float m = Math.min(getWidth(), getHeight());
            float cx = m * 0.42f, cy = m * 0.58f, R = m * 0.39f;
            p.setStyle(Paint.Style.FILL);
            p.setColor(over ? pal.bad : pal.card);
            cv.drawCircle(cx, cy, R, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(m * 0.05f);
            p.setColor(over ? 0xFFFFFFFF : pal.accent);
            cv.drawCircle(cx, cy, R, p);
            p.setStyle(Paint.Style.FILL);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setColor(over ? 0xFFFFFFFF : pal.text);
            p.setTextSize(m * (speed >= 100 ? 0.28f : 0.34f));
            cv.drawText(String.valueOf(speed), cx, cy + m * 0.07f, p);
            p.setTypeface(Typeface.DEFAULT);
            p.setTextSize(m * 0.12f);
            p.setColor(over ? 0xFFFFFFFF : pal.sub);
            cv.drawText(unit, cx, cy + m * 0.22f, p);
            if (limit > 0) {
                float sx = m * 0.79f, sy = m * 0.2f, sr = m * 0.19f;
                p.setColor(0xFFFFFFFF);
                cv.drawCircle(sx, sy, sr, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(m * 0.045f);
                p.setColor(0xFFE02020);
                cv.drawCircle(sx, sy, sr, p);
                p.setStyle(Paint.Style.FILL);
                p.setTypeface(Typeface.DEFAULT_BOLD);
                p.setColor(0xFF111111);
                p.setTextSize(m * (limit >= 100 ? 0.15f : 0.19f));
                cv.drawText(String.valueOf(limit), sx, sy + m * 0.06f, p);
            }
        }
    }
}