package com.gemini.agent;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;

import java.util.ArrayList;

/**
 * Full-screen, touch-transparent layer that shows what the agent touches: a ripple where it taps,
 * a ring that fills for a long press, a moving finger with a trail for swipes/scrolls and a green frame
 * around the field it types into.
 */
public class TouchOverlay {

    private static final Handler main = new Handler(Looper.getMainLooper());
    private static volatile TouchView view;
    private static WindowManager wm;

    public static void start(final Context ctx) {
        final Context c = ctx.getApplicationContext();
        main.post(new Runnable() {
            @Override
            public void run() { doStart(c); }
        });
    }

    private static void doStart(Context c) {
        if (view != null) return;
        if (!KeyPool.prefs(c).getBoolean("show_touches", true)) return;
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(c)) return;
        wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE);
        TouchView v = new TouchView(c);
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        // at or below Android's "maximum obscuring opacity" so the user's own touches are not blocked by this layer
        lp.alpha = 0.8f;
        if (Build.VERSION.SDK_INT >= 28) {
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        try {
            wm.addView(v, lp);
            view = v;
        } catch (Throwable t) {
            view = null;
            AgentLog.add("⚠ לא ניתן להציג נגיעות על המסך: " + t.getMessage());
        }
    }

    public static void stop() {
        main.post(new Runnable() {
            @Override
            public void run() {
                TouchView v = view;
                view = null;
                if (v != null) {
                    try { wm.removeView(v); } catch (Throwable ignored) { }
                }
            }
        });
    }

    public static boolean isShown() { return view != null; }

    public static void setHiddenForShot(final boolean hidden) {
        main.post(new Runnable() {
            @Override
            public void run() {
                TouchView v = view;
                if (v != null) v.setVisibility(hidden ? View.INVISIBLE : View.VISIBLE);
            }
        });
    }

    public static void tap(final float x, final float y, final Rect r) {
        add(TouchView.TAP, x, y, x, y, r, 0);
    }

    public static void longTap(final float x, final float y, final Rect r) {
        add(TouchView.LONG, x, y, x, y, r, 0);
    }

    public static void swipe(float x1, float y1, float x2, float y2, long dur) {
        add(TouchView.SWIPE, x1, y1, x2, y2, null, dur);
    }

    public static void type(Rect r) {
        if (r == null) return;
        add(TouchView.TYPE, r.centerX(), r.centerY(), r.centerX(), r.centerY(), r, 0);
    }

    private static void add(final int kind, final float x1, final float y1, final float x2, final float y2,
                            final Rect r, final long dur) {
        if (view == null) return;
        if (Float.isNaN(x1) || Float.isNaN(y1) || Float.isNaN(x2) || Float.isNaN(y2)) return;
        main.post(new Runnable() {
            @Override
            public void run() {
                TouchView v = view;
                if (v != null) v.addMark(kind, x1, y1, x2, y2, r, dur);
            }
        });
    }

    // ------------------------------------------------------------------ the drawing view

    private static class TouchView extends View {
        static final int TAP = 0, LONG = 1, SWIPE = 2, TYPE = 3;

        private static class Mark {
            int kind;
            float x1, y1, x2, y2;
            long t0, life, moveDur;
            RectF r;
        }

        private final ArrayList<Mark> marks = new ArrayList<Mark>();
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float d;

        TouchView(Context c) {
            super(c);
            d = c.getResources().getDisplayMetrics().density;
            p.setStrokeCap(Paint.Cap.ROUND);
        }

        void addMark(int kind, float x1, float y1, float x2, float y2, Rect r, long dur) {
            Mark m = new Mark();
            m.kind = kind;
            m.x1 = x1; m.y1 = y1; m.x2 = x2; m.y2 = y2;
            if (r != null) m.r = new RectF(r);
            m.t0 = SystemClock.uptimeMillis();
            if (kind == SWIPE) {
                m.moveDur = Math.max(dur, 350);
                m.life = m.moveDur + 450;
            } else if (kind == LONG) {
                m.life = 1200;
            } else if (kind == TYPE) {
                m.life = 1300;
            } else {
                m.life = 800;
            }
            if (marks.size() > 12) marks.remove(0);
            marks.add(m);
            invalidate();
        }

        private static int alpha(int color, float a) {
            int v = Math.max(0, Math.min(255, (int) (a * 255)));
            return (v << 24) | (color & 0x00FFFFFF);
        }

        @Override
        protected void onDraw(Canvas c) {
            long now = SystemClock.uptimeMillis();
            for (int i = marks.size() - 1; i >= 0; i--) {
                Mark m = marks.get(i);
                long t = now - m.t0;
                if (t >= m.life) { marks.remove(i); continue; }
                switch (m.kind) {
                    case TAP: drawTap(c, m, t / (float) m.life); break;
                    case LONG: drawLong(c, m, t / (float) m.life); break;
                    case SWIPE: drawSwipe(c, m, t); break;
                    default: drawType(c, m, t, t / (float) m.life); break;
                }
            }
            if (!marks.isEmpty()) postInvalidateOnAnimation();
        }

        private void box(Canvas c, Mark m, int color, float a) {
            if (m.r == null) return;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2 * d);
            p.setColor(alpha(color, a));
            c.drawRoundRect(m.r, 10 * d, 10 * d, p);
        }

        private void drawTap(Canvas c, Mark m, float f) {
            float inv = 1f - f;
            box(c, m, Ui.BLUE, inv * 0.8f);
            p.setStyle(Paint.Style.FILL);
            p.setColor(alpha(Ui.BLUE, inv * 0.45f));
            c.drawCircle(m.x1, m.y1, (12 + 26 * f) * d, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3 * d);
            p.setColor(alpha(Ui.BLUE, inv));
            c.drawCircle(m.x1, m.y1, (12 + 34 * f) * d, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(alpha(0xFFFFFFFF, inv));
            c.drawCircle(m.x1, m.y1, 5 * d, p);
        }

        private void drawLong(Canvas c, Mark m, float f) {
            float g = Math.min(1f, f / 0.7f);
            float fade = f < 0.7f ? 1f : 1f - (f - 0.7f) / 0.3f;
            box(c, m, Ui.PURPLE, fade * 0.8f);
            float rad = (16 + 10 * g) * d;
            p.setStyle(Paint.Style.FILL);
            p.setColor(alpha(Ui.PURPLE, fade * 0.4f));
            c.drawCircle(m.x1, m.y1, rad, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(4 * d);
            p.setColor(alpha(Ui.PURPLE, fade));
            RectF oval = new RectF(m.x1 - rad, m.y1 - rad, m.x1 + rad, m.y1 + rad);
            c.drawArc(oval, -90, 360 * g, false, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(alpha(0xFFFFFFFF, fade));
            c.drawCircle(m.x1, m.y1, 5 * d, p);
        }

        private void drawSwipe(Canvas c, Mark m, long t) {
            float mv = Math.min(1f, t / (float) m.moveDur);
            float fade = t < m.moveDur ? 1f : 1f - (t - m.moveDur) / (float) (m.life - m.moveDur);
            float cx = m.x1 + (m.x2 - m.x1) * mv;
            float cy = m.y1 + (m.y2 - m.y1) * mv;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(5 * d);
            p.setColor(alpha(Ui.BLUE, fade * 0.6f));
            c.drawLine(m.x1, m.y1, cx, cy, p);
            p.setStrokeWidth(2 * d);
            p.setColor(alpha(Ui.BLUE, fade));
            c.drawCircle(m.x1, m.y1, 8 * d, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(alpha(0xFFFFFFFF, fade * 0.85f));
            c.drawCircle(cx, cy, 17 * d, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3 * d);
            p.setColor(alpha(Ui.BLUE, fade));
            c.drawCircle(cx, cy, 17 * d, p);
        }

        private void drawType(Canvas c, Mark m, long t, float f) {
            if (m.r == null) return;
            float fade = f < 0.75f ? 1f : 1f - (f - 0.75f) / 0.25f;
            float pulse = 0.5f + 0.5f * (float) Math.sin(t / 120.0);
            RectF r = new RectF(m.r.left - 3 * d, m.r.top - 3 * d, m.r.right + 3 * d, m.r.bottom + 3 * d);
            p.setStyle(Paint.Style.FILL);
            p.setColor(alpha(Ui.GREEN, fade * 0.15f));
            c.drawRoundRect(r, 10 * d, 10 * d, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2.5f * d);
            p.setColor(alpha(Ui.GREEN, fade * (0.6f + 0.4f * pulse)));
            c.drawRoundRect(r, 10 * d, 10 * d, p);
        }
    }
}