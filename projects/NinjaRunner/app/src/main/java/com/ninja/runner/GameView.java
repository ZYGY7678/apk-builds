package com.ninja.runner;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.KeyEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Random;

public class GameView extends SurfaceView implements SurfaceHolder.Callback, Runnable {

    // ---- object types ----
    private static final int T_BARRIER = 0; // jump over
    private static final int T_BEAM = 1;    // slide under
    private static final int T_BLOCK = 2;   // change lane
    private static final int T_COIN = 3;

    private static final int ST_READY = 0, ST_PLAY = 1, ST_OVER = 2;

    private static final float SPAWN_Z = 7f;
    private static final float JUMP_DUR = 0.75f;
    private static final float SLIDE_DUR = 0.65f;
    private static final float DEAD_DUR = 0.8f;

    private static class Obj {
        int type; int lane; float z; boolean taken;
        Obj(int t, int l, float z) { type = t; lane = l; this.z = z; }
    }

    private final Object lock = new Object();
    private Thread thread;
    private volatile boolean running;
    private boolean hasSurface;
    private boolean resumed = true;
    private final SurfaceHolder holder;

    private final Bitmap[][] orig = new Bitmap[4][10]; // 0 run,1 jump,2 slide,3 dead
    private Bitmap[][] scaled = new Bitmap[4][10];

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rf = new RectF();
    private final Random rnd = new Random();
    private final ArrayList<Obj> objs = new ArrayList<Obj>();
    private final SharedPreferences prefs;

    private int W, H;
    private float horizon, groundY, laneNear, ph, cx;
    private Paint skyPaint;

    private int state = ST_READY;
    private float speed, score, stripeOff, animT, deadT, spawnGap;
    private int coins, best;
    private int lane = 1;
    private float laneF = 1f;
    private float jumpT = -1f, slideT = -1f;

    public GameView(Context c) {
        super(c);
        holder = getHolder();
        holder.addCallback(this);
        setFocusable(true);
        setFocusableInTouchMode(true);
        prefs = c.getSharedPreferences("ninja", Context.MODE_PRIVATE);
        best = prefs.getInt("best", 0);
        String[] names = {"run", "jump", "slide", "dead"};
        for (int k = 0; k < 4; k++) {
            for (int i = 0; i < 10; i++) {
                try {
                    InputStream in = c.getAssets().open("ninja/" + names[k] + "_" + i + ".png");
                    orig[k][i] = BitmapFactory.decodeStream(in);
                    in.close();
                } catch (Exception e) {
                    orig[k][i] = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888);
                }
            }
        }
        resetGame();
    }

    // ---------------------------------------------------------------- lifecycle

    @Override public void surfaceCreated(SurfaceHolder h) { hasSurface = true; startLoop(); }

    @Override public void surfaceChanged(SurfaceHolder h, int f, int w, int hh) {
        synchronized (lock) {
            W = w; H = hh;
            cx = W / 2f;
            horizon = H * 0.30f;
            groundY = H * 0.82f;
            laneNear = W * 0.30f;
            ph = H * 0.22f;
            float factor = ph / 200f;
            for (int k = 0; k < 4; k++) {
                for (int i = 0; i < 10; i++) {
                    Bitmap o = orig[k][i];
                    int nw = Math.max(1, Math.round(o.getWidth() * factor));
                    int nh = Math.max(1, Math.round(o.getHeight() * factor));
                    scaled[k][i] = Bitmap.createScaledBitmap(o, nw, nh, true);
                }
            }
            skyPaint = new Paint();
            skyPaint.setShader(new LinearGradient(0, 0, 0, horizon,
                    Color.rgb(40, 20, 90), Color.rgb(255, 150, 90), Shader.TileMode.CLAMP));
        }
    }

    @Override public void surfaceDestroyed(SurfaceHolder h) { hasSurface = false; stopLoop(); }

    public void pauseGame() { resumed = false; stopLoop(); }
    public void resumeGame() { resumed = true; if (hasSurface) startLoop(); }

    private void startLoop() {
        if (running || !resumed || !hasSurface) return;
        running = true;
        thread = new Thread(this);
        thread.start();
    }

    private void stopLoop() {
        running = false;
        if (thread != null) {
            try { thread.join(500); } catch (InterruptedException ignored) {}
            thread = null;
        }
    }

    // ---------------------------------------------------------------- input

    public boolean handleKey(int code) {
        synchronized (lock) {
            switch (code) {
                case KeyEvent.KEYCODE_DPAD_CENTER:
                case KeyEvent.KEYCODE_ENTER:
                case KeyEvent.KEYCODE_5:
                    if (state == ST_READY || (state == ST_OVER && deadT > DEAD_DUR)) {
                        resetGame();
                        state = ST_PLAY;
                    }
                    return true;
                case KeyEvent.KEYCODE_DPAD_LEFT:
                case KeyEvent.KEYCODE_4:
                    if (state == ST_PLAY && lane > 0) lane--;
                    return true;
                case KeyEvent.KEYCODE_DPAD_RIGHT:
                case KeyEvent.KEYCODE_6:
                    if (state == ST_PLAY && lane < 2) lane++;
                    return true;
                case KeyEvent.KEYCODE_DPAD_UP:
                case KeyEvent.KEYCODE_2:
                    if (state == ST_PLAY) {
                        slideT = -1f;
                        if (jumpT < 0f) jumpT = 0f;
                    }
                    return true;
                case KeyEvent.KEYCODE_DPAD_DOWN:
                case KeyEvent.KEYCODE_8:
                    if (state == ST_PLAY) {
                        jumpT = -1f;
                        if (slideT < 0f) slideT = 0f;
                    }
                    return true;
            }
        }
        return false;
    }

    // ---------------------------------------------------------------- game logic

    private void resetGame() {
        objs.clear();
        speed = 2.2f;
        score = 0; coins = 0;
        lane = 1; laneF = 1f;
        jumpT = -1f; slideT = -1f;
        spawnGap = 2f;
        deadT = 0f;
        stripeOff = 0f;
        state = ST_READY;
    }

    private float jumpH() { // in pixels
        if (jumpT < 0f) return 0f;
        float t = jumpT / JUMP_DUR;
        return 4f * 0.85f * ph * t * (1f - t);
    }

    private void update(float dt) {
        animT += dt;
        if (state == ST_READY) { return; }
        if (state == ST_OVER) { deadT += dt; return; }

        speed = Math.min(6f, speed + 0.04f * dt);
        score += speed * dt * 10f;
        stripeOff = (stripeOff + speed * dt) % 0.8f;

        // lane smoothing
        float d = lane - laneF;
        float step = 9f * dt;
        if (Math.abs(d) <= step) laneF = lane; else laneF += d > 0 ? step : -step;

        if (jumpT >= 0f) { jumpT += dt; if (jumpT >= JUMP_DUR) jumpT = -1f; }
        if (slideT >= 0f) { slideT += dt; if (slideT >= SLIDE_DUR) slideT = -1f; }

        // spawn
        spawnGap -= speed * dt;
        if (spawnGap <= 0f) { spawnRow(); spawnGap = 2.4f + rnd.nextFloat() * 1.4f; }

        // move + collide
        float jh = jumpH();
        for (int i = objs.size() - 1; i >= 0; i--) {
            Obj o = objs.get(i);
            o.z -= speed * dt;
            if (o.z < -0.8f) { objs.remove(i); continue; }
            if (o.taken || o.z > 0.12f || o.z < -0.12f) continue;
            float dl = Math.abs(laneF - o.lane);
            if (o.type == T_COIN) {
                if (dl < 0.6f) { o.taken = true; coins++; score += 25; }
                continue;
            }
            boolean hit = false;
            if (o.type == T_BLOCK) hit = dl < 0.62f;
            else if (o.type == T_BARRIER) hit = dl < 0.5f && jh < 0.38f * ph;
            else if (o.type == T_BEAM) hit = dl < 0.5f && slideT < 0f;
            if (hit) { gameOver(); return; }
        }
    }

    private void spawnRow() {
        int free = rnd.nextInt(3);
        int count = rnd.nextInt(3) == 0 ? 2 : 1;
        boolean[] used = new boolean[3];
        used[free] = true; // always keep one lane free
        int placed = 0, guard = 0;
        while (placed < count && guard++ < 10) {
            int l = rnd.nextInt(3);
            if (used[l]) continue;
            used[l] = true;
            int r = rnd.nextInt(10);
            int type = r < 4 ? T_BARRIER : (r < 7 ? T_BEAM : T_BLOCK);
            objs.add(new Obj(type, l, SPAWN_Z));
            placed++;
        }
        // coins line in the free lane
        if (rnd.nextInt(3) != 0) {
            for (int k = 0; k < 4; k++) objs.add(new Obj(T_COIN, free, SPAWN_Z + k * 0.35f));
        }
    }

    private void gameOver() {
        state = ST_OVER;
        deadT = 0f;
        int s = (int) score;
        if (s > best) { best = s; prefs.edit().putInt("best", best).apply(); }
    }

    // ---------------------------------------------------------------- loop

    @Override public void run() {
        long last = System.nanoTime();
        while (running) {
            long now = System.nanoTime();
            float dt = (now - last) / 1e9f;
            last = now;
            if (dt > 0.05f) dt = 0.05f;
            Canvas c = null;
            try {
                c = holder.lockCanvas();
                if (c != null) {
                    synchronized (lock) {
                        if (W > 0) { update(dt); draw(c); }
                    }
                }
            } finally {
                if (c != null) holder.unlockCanvasAndPost(c);
            }
            long spent = (System.nanoTime() - now) / 1000000L;
            if (spent < 16) { try { Thread.sleep(16 - spent); } catch (InterruptedException ignored) {} }
        }
    }

    // ---------------------------------------------------------------- drawing

    private float sOf(float z) { return 1f / (1f + z); }
    private float yOf(float s) { return horizon + (groundY - horizon) * s; }
    private float xOf(float laneVal, float s) { return cx + (laneVal - 1f) * laneNear * s; }

    private void draw(Canvas c) {
        // sky
        p.setShader(null);
        c.drawRect(0, 0, W, horizon, skyPaint);
        // ground (sides)
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.rgb(30, 70, 40));
        c.drawRect(0, horizon, W, H, p);

        // road
        float sFar = 0f, sNear = 1.45f;
        float halfFar = 1.5f * laneNear * sFar, halfNear = 1.5f * laneNear * sNear;
        path.reset();
        path.moveTo(cx - halfFar, yOf(sFar));
        path.lineTo(cx + halfFar, yOf(sFar));
        path.lineTo(cx + halfNear, yOf(sNear));
        path.lineTo(cx - halfNear, yOf(sNear));
        path.close();
        p.setColor(Color.rgb(70, 70, 80));
        c.drawPath(path, p);

        // moving stripes
        p.setColor(Color.argb(60, 255, 255, 255));
        for (int k = 0; k < 12; k++) {
            float z0 = k * 0.8f - stripeOff;
            float z1 = z0 + 0.4f;
            if (z1 < -0.3f) continue;
            if (z0 < -0.3f) z0 = -0.3f;
            float s0 = sOf(z0), s1 = sOf(z1);
            path.reset();
            path.moveTo(cx - 1.5f * laneNear * s0, yOf(s0));
            path.lineTo(cx + 1.5f * laneNear * s0, yOf(s0));
            path.lineTo(cx + 1.5f * laneNear * s1, yOf(s1));
            path.lineTo(cx - 1.5f * laneNear * s1, yOf(s1));
            path.close();
            c.drawPath(path, p);
        }

        // lane lines + edges
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(2f, W * 0.008f));
        p.setColor(Color.argb(200, 255, 255, 255));
        for (int b = -1; b <= 1; b += 2) {
            c.drawLine(cx, yOf(0), cx + b * 0.5f * laneNear * sNear, yOf(sNear), p);
        }
        p.setColor(Color.rgb(255, 200, 40));
        for (int b = -1; b <= 1; b += 2) {
            c.drawLine(cx, yOf(0), cx + b * 1.5f * laneNear * sNear, yOf(sNear), p);
        }
        p.setStyle(Paint.Style.FILL);

        // objects far -> near
        for (int i = 0; i < objs.size(); i++) {
            // objs are spawned in increasing z; sort by z descending via simple scan
        }
        ArrayList<Obj> sorted = new ArrayList<Obj>(objs);
        java.util.Collections.sort(sorted, new java.util.Comparator<Obj>() {
            @Override public int compare(Obj a, Obj b) { return Float.compare(b.z, a.z); }
        });
        boolean playerDrawn = false;
        for (int i = 0; i < sorted.size(); i++) {
            Obj o = sorted.get(i);
            if (!playerDrawn && o.z < 0f) { drawPlayer(c); playerDrawn = true; }
            if (o.taken || o.z > SPAWN_Z + 1.5f) continue;
            drawObj(c, o);
        }
        if (!playerDrawn) drawPlayer(c);

        drawHud(c);
    }

    private void drawObj(Canvas c, Obj o) {
        float s = sOf(Math.max(o.z, -0.5f));
        float baseY = yOf(s);
        float xc = xOf(o.lane, s);
        float w = laneNear * 0.78f * s;
        float h = ph * s;
        if (o.type == T_BARRIER) {
            float bh = 0.35f * h;
            rf.set(xc - w / 2, baseY - bh, xc + w / 2, baseY);
            p.setColor(Color.rgb(200, 40, 40));
            c.drawRect(rf, p);
            p.setColor(Color.WHITE);
            float sw = w / 6f;
            for (int k = 0; k < 6; k += 2) c.drawRect(rf.left + k * sw, rf.top, rf.left + (k + 1) * sw, rf.bottom, p);
        } else if (o.type == T_BEAM) {
            float pw = Math.max(2f, w * 0.08f);
            p.setColor(Color.rgb(90, 90, 90));
            c.drawRect(xc - w / 2, baseY - 1.3f * h, xc - w / 2 + pw, baseY, p);
            c.drawRect(xc + w / 2 - pw, baseY - 1.3f * h, xc + w / 2, baseY, p);
            p.setColor(Color.rgb(240, 190, 30));
            c.drawRect(xc - w / 2, baseY - 1.3f * h, xc + w / 2, baseY - 0.72f * h, p);
            p.setColor(Color.rgb(40, 40, 40));
            float sw = w / 8f;
            for (int k = 0; k < 8; k += 2) c.drawRect(xc - w / 2 + k * sw, baseY - 1.3f * h, xc - w / 2 + (k + 1) * sw, baseY - 0.72f * h, p);
        } else if (o.type == T_BLOCK) {
            float bh = 1.45f * h;
            p.setColor(Color.rgb(40, 90, 170));
            c.drawRect(xc - w / 2, baseY - bh, xc + w / 2, baseY, p);
            p.setColor(Color.rgb(25, 55, 110));
            c.drawRect(xc - w / 2, baseY - bh, xc + w / 2, baseY - bh + 0.12f * h, p);
            p.setColor(Color.rgb(255, 235, 150));
            float ww = w * 0.26f, wh = bh * 0.22f;
            c.drawRect(xc - w * 0.36f, baseY - bh * 0.78f, xc - w * 0.36f + ww, baseY - bh * 0.78f + wh, p);
            c.drawRect(xc + w * 0.10f, baseY - bh * 0.78f, xc + w * 0.10f + ww, baseY - bh * 0.78f + wh, p);
        } else {
            float r = Math.max(2f, 0.11f * h);
            float spin = Math.abs((float) Math.cos(animT * 6f + o.z * 3f));
            rf.set(xc - r * (0.3f + 0.7f * spin), baseY - 0.5f * h - r, xc + r * (0.3f + 0.7f * spin), baseY - 0.5f * h + r);
            p.setColor(Color.rgb(255, 210, 40));
            c.drawOval(rf, p);
        }
    }

    private void drawPlayer(Canvas c) {
        float px = xOf(laneF, 1f);
        float jh = jumpH();
        // shadow
        p.setColor(Color.argb(90, 0, 0, 0));
        float sh = 1f - Math.min(1f, jh / (ph * 1.2f)) * 0.5f;
        rf.set(px - ph * 0.35f * sh, groundY - ph * 0.04f, px + ph * 0.35f * sh, groundY + ph * 0.04f);
        c.drawOval(rf, p);

        Bitmap b;
        if (state == ST_OVER) {
            int f = Math.min(9, (int) (deadT / DEAD_DUR * 10f));
            b = scaled[3][f];
        } else if (jumpT >= 0f) {
            b = scaled[1][Math.min(9, (int) (jumpT / JUMP_DUR * 10f))];
        } else if (slideT >= 0f) {
            b = scaled[2][Math.min(9, (int) (slideT / SLIDE_DUR * 10f))];
        } else {
            b = scaled[0][(int) (animT * 20f) % 10];
        }
        if (b != null) c.drawBitmap(b, px - b.getWidth() / 2f, groundY - jh - b.getHeight(), null);
    }

    private void drawHud(Canvas c) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.WHITE);
        p.setTextSize(H * 0.04f);
        p.setTextAlign(Paint.Align.LEFT);
        c.drawText("" + (int) score, W * 0.04f, H * 0.055f, p);
        p.setTextAlign(Paint.Align.RIGHT);
        c.drawText("\u25CF " + coins, W * 0.96f, H * 0.055f, p);
        p.setTextAlign(Paint.Align.CENTER);

        if (state == ST_READY) {
            c.drawColor(Color.argb(120, 0, 0, 0));
            p.setTextSize(H * 0.07f);
            c.drawText("\u05E0\u05D9\u05E0\u05D2\u05F3\u05D4 \u05E8\u05E5", cx, H * 0.30f, p);
            p.setTextSize(H * 0.035f);
            c.drawText("OK \u05DC\u05D4\u05EA\u05D7\u05DC\u05D4", cx, H * 0.40f, p);
            c.drawText("4 / 6  \u05D4\u05D7\u05DC\u05E4\u05EA \u05DE\u05E1\u05DC\u05D5\u05DC", cx, H * 0.50f, p);
            c.drawText("2  \u05E7\u05E4\u05D9\u05E6\u05D4   8  \u05D4\u05EA\u05D2\u05DC\u05D2\u05DC\u05D5\u05EA", cx, H * 0.56f, p);
            c.drawText("\u05E9\u05D9\u05D0: " + best, cx, H * 0.66f, p);
        } else if (state == ST_OVER && deadT > DEAD_DUR * 0.6f) {
            c.drawColor(Color.argb(140, 0, 0, 0));
            p.setTextSize(H * 0.07f);
            c.drawText("\u05E0\u05E4\u05E1\u05DC\u05EA!", cx, H * 0.32f, p);
            p.setTextSize(H * 0.04f);
            c.drawText("\u05E0\u05D9\u05E7\u05D5\u05D3: " + (int) score, cx, H * 0.42f, p);
            c.drawText("\u05E9\u05D9\u05D0: " + best, cx, H * 0.48f, p);
            if (deadT > DEAD_DUR) c.drawText("OK \u05DC\u05D4\u05EA\u05D7\u05DC\u05D4 \u05DE\u05D7\u05D3\u05E9", cx, H * 0.58f, p);
        }
    }
}