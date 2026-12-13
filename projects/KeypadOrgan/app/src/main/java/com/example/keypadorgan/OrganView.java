package com.example.keypadorgan;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

public class OrganView extends View {
    final Synth synth = new Synth();
    static final int[] ACC = {0xFFFFC857, 0xFFFF6B6B, 0xFF4ECDC4, 0xFFFF9F43, 0xFF74B9FF, 0xFFA29BFE, 0xFFFD79A8};
    static final String[] SOL = {"דו", "רה", "מי", "פה", "סול", "לה", "סי", "דו", "רה", "מי"};
    static final int[] SEMI = {0, 2, 4, 5, 7, 9, 11, 12, 14, 16};
    static final boolean[] BLACK = {true, true, false, true, true, true, false, true, true, false};

    final boolean[] down = new boolean[10];
    final float[] glow = new float[10], bglow = new float[10];
    boolean sharp, flat;
    int inst, oct, touchKey = -1;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final RectF r = new RectF();
    final Path path = new Path();
    Shader bg;
    float kx, kw, ky, kh;

    public OrganView(Context c) {
        super(c);
        p.setTextAlign(Paint.Align.CENTER);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        bg = new LinearGradient(0, 0, 0, h, 0xFF0F1030, 0xFF2B1B4E, Shader.TileMode.CLAMP);
        kx = w * .04f; kw = w * .92f / 10; ky = h * .54f; kh = h * .33f;
    }

    static int lerp(int a, int b, float t) {
        int res = 0;
        for (int s = 24; s >= 0; s -= 8) {
            int x = (a >> s) & 255, y = (b >> s) & 255;
            res |= ((int) (x + (y - x) * t) & 255) << s;
        }
        return res;
    }

    void t(Canvas c, String s, float x, float y, float size, int col, boolean bold) {
        p.setTextSize(size);
        p.setColor(col);
        p.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        c.drawText(s, x, y, p);
    }

    void tri(Canvas c, float cx, float cy, float s, boolean left, int col) {
        path.reset();
        float d = left ? -1 : 1;
        path.moveTo(cx + d * s, cy);
        path.lineTo(cx - d * s * .6f, cy - s);
        path.lineTo(cx - d * s * .6f, cy + s);
        path.close();
        p.setColor(col);
        c.drawPath(path, p);
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        int acc = ACC[inst];
        p.setStyle(Paint.Style.FILL);
        p.setShader(bg);
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);

        t(c, "אורגן מקשים", w / 2f, h * .085f, w * .065f, 0xFFFFFFFF, true);

        // instrument card
        r.set(w * .06f, h * .12f, w * .94f, h * .50f);
        p.setColor(0x22FFFFFF);
        c.drawRoundRect(r, w * .04f, w * .04f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2);
        p.setColor((acc & 0xFFFFFF) | 0x88000000);
        c.drawRoundRect(r, w * .04f, w * .04f, p);
        p.setStyle(Paint.Style.FILL);
        tri(c, w * .12f, h * .20f, w * .03f, true, acc);
        tri(c, w * .88f, h * .20f, w * .03f, false, acc);
        t(c, Synth.NAMES[inst], w / 2f, h * .215f, w * .08f, acc, true);
        for (int i = 0; i < 7; i++) {
            p.setColor(i == inst ? acc : 0x44FFFFFF);
            c.drawCircle(w / 2f + (i - 3) * w * .05f, h * .25f, w * .012f, p);
        }
        t(c, "אוקטבה", w / 2f, h * .295f, w * .035f, 0xAAFFFFFF, false);
        for (int i = 0; i < 3; i++) {
            p.setColor(i == oct + 1 ? acc : 0x44FFFFFF);
            r.set(w / 2f + (i - 1) * w * .06f - w * .02f, h * .31f, w / 2f + (i - 1) * w * .06f + w * .02f, h * .318f);
            c.drawRoundRect(r, 4, 4, p);
        }
        // equalizer bars
        float maxH = h * .14f, base = h * .48f, step = w * .74f / 10;
        for (int k = 0; k < 10; k++) {
            float bh = maxH * (.04f + glow[k] * .96f);
            p.setColor(lerp(0x55FFFFFF, acc, glow[k]));
            r.set(w * .13f + k * step, base - bh, w * .13f + k * step + step * .6f, base);
            c.drawRoundRect(r, 5, 5, p);
        }

        // white keys
        for (int k = 0; k < 10; k++) {
            float g = glow[k];
            r.set(kx + k * kw + 1.5f, ky, kx + (k + 1) * kw - 1.5f, ky + kh);
            p.setColor(lerp(0xFFFFFFFF, acc, g));
            c.drawRoundRect(r, kw * .18f, kw * .18f, p);
            float cx = kx + (k + .5f) * kw;
            t(c, SOL[k], cx, ky + kh * .68f, kw * .27f, 0xFF55556A, false);
            t(c, k == 9 ? "0" : "" + (k + 1), cx, ky + kh * .9f, kw * .5f, 0xFF22223A, true);
        }
        // black keys (sharp / flat)
        for (int k = 0; k < 9; k++) {
            if (!BLACK[k]) continue;
            float cx = kx + (k + 1) * kw;
            r.set(cx - kw * .3f, ky - 1, cx + kw * .3f, ky + kh * .58f);
            p.setColor(lerp(0xFF1A1A2E, acc, bglow[k]));
            c.drawRoundRect(r, kw * .12f, kw * .12f, p);
        }

        // footer chips
        chip(c, "דיאז", "*", w * .06f, h * .905f, w * .44f, sharp, acc, w);
        chip(c, "במול", "#", w * .56f, h * .905f, w * .94f, flat, acc, w);
        t(c, "ימין ושמאל: כלי נגינה  |  מעלה ומטה: אוקטבה", w / 2f, h * .975f, w * .035f, 0x88FFFFFF, false);

        boolean again = false;
        for (int k = 0; k < 10; k++) {
            if (down[k]) glow[k] = 1; else glow[k] *= .9f;
            bglow[k] *= .9f;
            if (glow[k] > .02f || bglow[k] > .02f) again = true;
        }
        if (again) postInvalidateOnAnimation();
    }

    void chip(Canvas c, String label, String sym, float l, float tp, float rt, boolean on, int acc, int w) {
        r.set(l, tp, rt, tp + w * .075f);
        p.setColor(on ? acc : 0x22FFFFFF);
        c.drawRoundRect(r, w * .04f, w * .04f, p);
        int col = on ? 0xFF1A1A2E : 0xCCFFFFFF;
        t(c, label, (l + rt) / 2f + w * .03f, tp + w * .053f, w * .042f, col, true);
        t(c, sym, (l + rt) / 2f - w * .09f, tp + w * .06f, w * .06f, col, true);
    }

    void press(int k) {
        if (down[k]) return;
        down[k] = true;
        glow[k] = 1;
        int s = SEMI[k] + (sharp ? 1 : 0) - (flat ? 1 : 0) + 12 * oct;
        if (sharp && BLACK[k]) bglow[k] = 1;
        if (flat && k > 0 && BLACK[k - 1]) bglow[k - 1] = 1;
        synth.noteOn(k, (float) (261.63 * Math.pow(2, s / 12.0)), inst);
        invalidate();
    }

    void release(int k) {
        if (!down[k]) return;
        down[k] = false;
        synth.noteOff(k);
        invalidate();
    }

    void changeInst(int d) {
        inst = (inst + d + 7) % 7;
        invalidate();
    }

    public boolean onKey(int kc, boolean d) {
        int k = kc == KeyEvent.KEYCODE_0 ? 9
                : (kc >= KeyEvent.KEYCODE_1 && kc <= KeyEvent.KEYCODE_9 ? kc - KeyEvent.KEYCODE_1 : -1);
        if (k >= 0) { if (d) press(k); else release(k); return true; }
        if (kc == KeyEvent.KEYCODE_STAR) { sharp = d; invalidate(); return true; }
        if (kc == KeyEvent.KEYCODE_POUND) { flat = d; invalidate(); return true; }
        boolean dp = kc == KeyEvent.KEYCODE_DPAD_LEFT || kc == KeyEvent.KEYCODE_DPAD_RIGHT
                || kc == KeyEvent.KEYCODE_DPAD_UP || kc == KeyEvent.KEYCODE_DPAD_DOWN;
        if (!dp) return false;
        if (d) {
            if (kc == KeyEvent.KEYCODE_DPAD_LEFT) changeInst(-1);
            else if (kc == KeyEvent.KEYCODE_DPAD_RIGHT) changeInst(1);
            else if (kc == KeyEvent.KEYCODE_DPAD_UP && oct < 1) { oct++; invalidate(); }
            else if (kc == KeyEvent.KEYCODE_DPAD_DOWN && oct > -1) { oct--; invalidate(); }
        }
        return true;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        float x = e.getX(), y = e.getY();
        if (a == MotionEvent.ACTION_DOWN) {
            int k = (y >= ky && y <= ky + kh && x >= kx && x < kx + kw * 10) ? (int) ((x - kx) / kw) : -1;
            if (k >= 0) { touchKey = k; press(k); }
            else if (y > getHeight() * .12f && y < getHeight() * .5f) changeInst(x < getWidth() / 2f ? -1 : 1);
        } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
            if (touchKey >= 0) release(touchKey);
            touchKey = -1;
        }
        return true;
    }
}