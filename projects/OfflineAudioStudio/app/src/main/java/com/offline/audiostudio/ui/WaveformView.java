package com.offline.audiostudio.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

import com.offline.audiostudio.engine.MixSettings;
import com.offline.audiostudio.engine.Project;
import com.offline.audiostudio.engine.Session;

import java.util.List;

/** תצוגת גל קול אינטראקטיבית: זום, גלילה, בחירה, סמן ניגון, A-B ו-Fade. */
public final class WaveformView extends View {
    public interface Listener {
        void onSeek(int frame);
        void onSelectionChanged();
    }

    private final Session session;
    private Listener listener;
    private float spp = 0;          // פריימים לפיקסל
    private double scroll = 0;      // פריים בקצה השמאלי
    private int selA = -1, selB = -1;
    private boolean selectMode = true;
    private boolean userTouching;
    private int playhead;

    private final Paint wave = new Paint(), sel = new Paint(), ph = new Paint(), grid = new Paint(),
            txt = new Paint(), mark = new Paint(), fade = new Paint(), take = new Paint(), seg = new Paint();
    private final Path fadePath = new Path();
    private final GestureDetector gd;
    private final ScaleGestureDetector sgd;
    private float downX;
    private int downFrame;
    private int[] segStarts = new int[0];

    public WaveformView(Context c, Session s) {
        super(c);
        session = s;
        setLayoutDirection(LAYOUT_DIRECTION_LTR);
        wave.setColor(Ui.ACCENT);
        wave.setStrokeWidth(1f);
        sel.setColor(0x334DA3FF);
        ph.setColor(0xFFFFFFFF);
        ph.setStrokeWidth(Ui.dp(c, 2));
        grid.setColor(0xFF2A313C);
        txt.setColor(Ui.DIM);
        txt.setAntiAlias(true);
        txt.setTextSize(Ui.dp(c, 10));
        mark.setStrokeWidth(Ui.dp(c, 2));
        mark.setAntiAlias(true);
        mark.setTextSize(Ui.dp(c, 12));
        fade.setColor(0x55FF9F43);
        fade.setAntiAlias(true);
        take.setColor(0xCCE5484D);
        seg.setColor(0x88FFFFFF);
        seg.setStrokeWidth(1f);
        setBackgroundColor(0xFF0C0F13);

        gd = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }

            @Override public boolean onSingleTapUp(MotionEvent e) {
                int f = xToFrame(e.getX());
                if (listener != null) listener.onSeek(f);
                return true;
            }

            @Override public boolean onScroll(MotionEvent e1, MotionEvent e2, float dx, float dy) {
                if (sgd.isInProgress()) return true;
                if (selectMode) {
                    int f = xToFrame(e2.getX());
                    selA = Math.min(downFrame, f);
                    selB = Math.max(downFrame, f);
                    if (listener != null) listener.onSelectionChanged();
                } else {
                    scroll += dx * spp;
                    clampScroll();
                }
                invalidate();
                return true;
            }
        });
        gd.setIsLongpressEnabled(false);
        sgd = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector d) {
                zoomAt(d.getFocusX(), 1f / d.getScaleFactor());
                return true;
            }
        });
    }

    public void setListener(Listener l) { listener = l; }
    public void setSelectMode(boolean b) { selectMode = b; }
    public boolean isSelectMode() { return selectMode; }
    public int getSelA() { return selA; }
    public int getSelB() { return selB; }
    public boolean hasSelection() { return selA >= 0 && selB - selA > 441; }

    public void setSelection(int a, int b) { selA = a; selB = b; invalidate(); }
    public void clearSelection() { selA = selB = -1; invalidate(); if (listener != null) listener.onSelectionChanged(); }

    private int length() {
        Project p = session.project;
        return p == null ? 0 : p.edl.length;
    }

    private int xToFrame(float x) {
        int f = (int) (scroll + x * spp);
        return Math.max(0, Math.min(length(), f));
    }

    private float frameToX(double f) { return (float) ((f - scroll) / spp); }

    public void zoomToFit() {
        int w = getWidth();
        if (w <= 0) return;
        spp = Math.max(1f, length() / (float) w);
        scroll = 0;
        invalidate();
    }

    public void zoom(float factor) { zoomAt(getWidth() / 2f, factor); }

    private void zoomAt(float fx, float factor) {
        if (spp <= 0) return;
        double anchor = scroll + fx * spp;
        float maxSpp = Math.max(1f, length() / (float) Math.max(1, getWidth()));
        spp = Math.max(4f, Math.min(maxSpp, spp * factor));
        scroll = anchor - fx * spp;
        clampScroll();
        invalidate();
    }

    private void clampScroll() {
        double max = Math.max(0, length() - getWidth() * (double) spp);
        if (scroll > max) scroll = max;
        if (scroll < 0) scroll = 0;
    }

    public void setPlayhead(int f, boolean follow) {
        playhead = f;
        if (follow && !userTouching && spp > 0) {
            float x = frameToX(f);
            if (x > getWidth() * 0.92f || x < 0) {
                scroll = f - getWidth() * 0.08 * spp;
                clampScroll();
            }
        }
        invalidate();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            userTouching = true;
            downX = e.getX();
            downFrame = xToFrame(downX);
            getParent().requestDisallowInterceptTouchEvent(true);
        } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
            userTouching = false;
        }
        sgd.onTouchEvent(e);
        gd.onTouchEvent(e);
        return true;
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        if (spp <= 0 || ow == 0) zoomToFit(); else clampScroll();
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        Project p = session.project;
        if (p == null || w == 0) return;
        if (spp <= 0) { spp = Math.max(1f, p.edl.length / (float) w); }
        Project.Edl e = p.edl;
        MixSettings ms = session.settings;
        int rulerH = Ui.dp(getContext(), 14);
        int takeH = p.takes.isEmpty() ? 0 : Ui.dp(getContext(), 8);
        float top = rulerH, bottom = h - takeH;
        float mid = (top + bottom) / 2f, amp = (bottom - top) / 2f - 2;

        // סרגל זמן
        double secPerPx = spp / 44100.0;
        double[] steps = {0.1, 0.5, 1, 2, 5, 10, 15, 30, 60, 120, 300};
        double step = steps[steps.length - 1];
        for (double s : steps) if (s / secPerPx >= Ui.dp(getContext(), 60)) { step = s; break; }
        double t0 = Math.floor(scroll / 44100.0 / step) * step;
        for (double t = t0; ; t += step) {
            float x = frameToX(t * 44100);
            if (x > w) break;
            if (x < 0) continue;
            c.drawLine(x, 0, x, h, grid);
            c.drawText(Ui.time((long) (t * 44100)), x + 3, rulerH - 3, txt);
        }

        // לולאה
        if (ms.loopValid()) {
            float xa = frameToX(ms.loopA), xb = frameToX(ms.loopB);
            if (ms.loopOn) { sel.setColor(0x222EC4B6); c.drawRect(xa, top, xb, bottom, sel); }
        }
        // בחירה
        if (selA >= 0 && selB > selA) {
            sel.setColor(0x444DA3FF);
            c.drawRect(frameToX(selA), top, frameToX(selB), bottom, sel);
        }

        // גל קול
        List<Project.Segment> segs = e.segs;
        if (segStarts.length != segs.size() + 1) segStarts = new int[segs.size() + 1];
        int acc = 0;
        for (int i = 0; i < segs.size(); i++) { segStarts[i] = acc; acc += segs.get(i).length(); }
        segStarts[segs.size()] = acc;
        int si = 0;
        boolean sep = p.anySeparated();
        wave.setColor(sep ? Ui.ORANGE : Ui.ACCENT);
        for (int x = 0; x < w; x++) {
            double f0 = scroll + x * (double) spp;
            double f1 = f0 + spp;
            if (f0 >= e.length) break;
            while (si < segs.size() - 1 && segStarts[si + 1] <= f0) si++;
            float peak = 0;
            int sj = si;
            double a0 = f0;
            while (sj < segs.size() && a0 < f1) {
                Project.Segment s = segs.get(sj);
                int s0 = segStarts[sj], s1 = segStarts[sj + 1];
                double b0 = Math.max(a0, s0), b1 = Math.min(f1, s1);
                if (b1 > b0) {
                    int src0 = (int) (s.start + (b0 - s0)), src1 = (int) Math.ceil(s.start + (b1 - s0));
                    int k0 = src0 / Project.PEAK_BLOCK, k1 = Math.max(k0, (src1 - 1) / Project.PEAK_BLOCK);
                    byte[] pk = s.src.peaks;
                    for (int k = k0; k <= k1 && k < pk.length; k++) if (pk[k] > peak) peak = pk[k];
                }
                if (s1 >= f1) break;
                a0 = s1;
                sj++;
            }
            float y = peak / 127f * amp;
            if (y < 0.5f) y = 0.5f;
            c.drawLine(x, mid - y, x, mid + y, wave);
        }
        // גבולות קטעים
        for (int i = 1; i < segs.size(); i++) {
            float x = frameToX(segStarts[i]);
            if (x >= 0 && x <= w) c.drawLine(x, top, x, bottom, seg);
        }
        // Fade
        if (e.fadeIn > 0) {
            fadePath.reset();
            fadePath.moveTo(frameToX(0), top);
            fadePath.lineTo(frameToX(e.fadeIn), top);
            fadePath.lineTo(frameToX(0), bottom);
            fadePath.close();
            c.drawPath(fadePath, fade);
        }
        if (e.fadeOut > 0) {
            fadePath.reset();
            fadePath.moveTo(frameToX(e.length - e.fadeOut), top);
            fadePath.lineTo(frameToX(e.length), top);
            fadePath.lineTo(frameToX(e.length), bottom);
            fadePath.close();
            c.drawPath(fadePath, fade);
        }
        // הקלטות
        if (takeH > 0) {
            for (Project.Take t : p.takes) {
                c.drawRect(frameToX(t.timelineStart), h - takeH + 1, frameToX(t.timelineStart + t.pcm.frames), h, take);
            }
        }
        // A / B
        if (ms.loopA >= 0) drawMarker(c, ms.loopA, "A", 0xFF3DDC84, top, bottom);
        if (ms.loopB >= 0) drawMarker(c, ms.loopB, "B", Ui.RED, top, bottom);
        // סמן ניגון
        float px = frameToX(playhead);
        if (px >= -2 && px <= w + 2) c.drawLine(px, 0, px, h, ph);
    }

    private void drawMarker(Canvas c, int f, String label, int color, float top, float bottom) {
        float x = frameToX(f);
        if (x < -20 || x > getWidth() + 20) return;
        mark.setColor(color);
        c.drawLine(x, top, x, bottom, mark);
        c.drawText(label, x + 4, top + mark.getTextSize(), mark);
    }
}
