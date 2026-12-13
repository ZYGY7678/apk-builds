package com.tiles.rhythm;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.KeyEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.animation.OvershootInterpolator;

import java.util.Random;

public class GameView extends SurfaceView implements SurfaceHolder.Callback, Runnable {
    static final int PLAYING = 0, PAUSED = 1, OVER = 2, DONE = 3;
    static final long WIN = 230;      // hit window (ms) around each tile
    static final long PERFECT = 90;
    static final long LEAD = 1800;    // ms a tile takes to fall from top to the hit line

    static final int[] COL = {0xFF00E5FF, 0xFFFF4081, 0xFFFFC400};
    static final int MAXP = 64, MAXR = 8, NSTARS = 28;

    private final Context ctx;
    private final int songIndex;
    private final PianoSynth synth;
    private final Object lock = new Object();
    private final Random rnd = new Random();
    private final float dens;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bgP = new Paint();
    private final RectF rf = new RectF();
    private final RectF rg = new RectF();
    private final Path path = new Path();
    private final OvershootInterpolator over = new OvershootInterpolator(2f);

    private final long[] flash = new long[3];
    private final Song.Note[] holding = new Song.Note[3];
    private final boolean[] keyDown = new boolean[3];
    private final float[] pad = new float[3];
    private final String[] popText = new String[3];
    private final long[] popStart = new long[3];
    private final int[] popColor = new int[3];

    // background stars
    private final float[] sx = new float[NSTARS], sy = new float[NSTARS],
            sv = new float[NSTARS], sr = new float[NSTARS];
    // particles
    private final float[] px = new float[MAXP], py = new float[MAXP],
            pvx = new float[MAXP], pvy = new float[MAXP],
            plife = new float[MAXP], pmax = new float[MAXP];
    private final int[] pcol = new int[MAXP];
    // ripples
    private final float[] rx = new float[MAXR], ry = new float[MAXR];
    private final long[] rt = new long[MAXR];
    private final int[] rc = new int[MAXR];
    private int ripIdx;
    private float holdAcc;

    private int W, H;
    private Song song;
    private int state;
    private double songTime;
    private int score, combo, perfects, stars;
    private float displayScore, overFrac;
    private boolean saved, newBest;
    private long ovT0, shakeUntil, deathT0, comboPopT0;
    private Thread thread;
    private volatile boolean running;

    public GameView(Context context, int songIndex, PianoSynth synth) {
        super(context);
        this.ctx = context;
        this.songIndex = songIndex;
        this.synth = synth;
        this.dens = context.getResources().getDisplayMetrics().density;
        p.setTypeface(Typeface.DEFAULT_BOLD);
        getHolder().addCallback(this);
        setFocusable(true);
        synth.prepare(SongLibrary.build(songIndex));
        restart();
    }

    // ---------------------------------------------------------------- state

    private void restart() {
        synchronized (lock) {
            song = SongLibrary.build(songIndex);
            state = PLAYING;
            songTime = -LEAD;
            score = 0;
            combo = 0;
            perfects = 0;
            stars = 0;
            displayScore = 0;
            saved = false;
            newBest = false;
            deathT0 = 0;
            shakeUntil = 0;
            for (int i = 0; i < 3; i++) {
                holding[i] = null;
                popText[i] = null;
                keyDown[i] = false;
            }
            for (int i = 0; i < MAXP; i++) plife[i] = 0;
            for (int i = 0; i < MAXR; i++) rt[i] = 0;
        }
    }

    public void pause() {
        synchronized (lock) {
            if (state == PLAYING) {
                state = PAUSED;
                ovT0 = System.currentTimeMillis();
            }
        }
    }

    /** @return true if the back key was consumed (pause). */
    public boolean onBack() {
        synchronized (lock) {
            if (state == PLAYING) {
                state = PAUSED;
                ovT0 = System.currentTimeMillis();
                return true;
            }
            return false;
        }
    }

    private static int colFor(int k) {
        switch (k) {
            case KeyEvent.KEYCODE_1:
            case KeyEvent.KEYCODE_NUMPAD_1:
            case KeyEvent.KEYCODE_DPAD_LEFT:
                return 0;
            case KeyEvent.KEYCODE_2:
            case KeyEvent.KEYCODE_NUMPAD_2:
            case KeyEvent.KEYCODE_DPAD_UP:
                return 1;
            case KeyEvent.KEYCODE_3:
            case KeyEvent.KEYCODE_NUMPAD_3:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                return 2;
            default:
                return -1;
        }
    }

    private static boolean isOk(int k) {
        return k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER
                || k == KeyEvent.KEYCODE_NUMPAD_ENTER;
    }

    public boolean handleKey(int keyCode, KeyEvent e, boolean down) {
        int col = colFor(keyCode);
        synchronized (lock) {
            if (col >= 0) {
                if (down) {
                    if (e == null || e.getRepeatCount() == 0) {
                        keyDown[col] = true;
                        pressCol(col);
                    }
                } else {
                    keyDown[col] = false;
                    releaseCol(col);
                }
                return true;
            }
            if (down && isOk(keyCode)) {
                if (state == PAUSED) {
                    state = PLAYING;
                    return true;
                }
                if (state == OVER || state == DONE) {
                    restart();
                    return true;
                }
            }
        }
        return false;
    }

    // ---------------------------------------------------------------- gameplay

    private float hitY() {
        return H * 0.78f;
    }

    private void pressCol(int col) {
        if (state != PLAYING) return;
        if (songTime < -WIN * 2) return; // countdown, ignore
        Song.Note best = null;
        double bd = 1e9;
        for (Song.Note n : song.notes) {
            if (n.state == 0 && n.col == col) {
                double d = Math.abs(n.timeMs - songTime);
                if (d <= WIN && d < bd) {
                    best = n;
                    bd = d;
                }
                if (n.timeMs > songTime + WIN) break;
            }
        }
        if (best == null) {
            gameOver();
            return;
        }
        long now = System.currentTimeMillis();
        flash[col] = now;
        combo++;
        comboPopT0 = now;
        boolean perfect = bd <= PERFECT;
        if (perfect) {
            perfects++;
            score += 100;
        } else {
            score += 60;
        }
        popText[col] = perfect ? "מושלם" : "טוב";
        popColor[col] = perfect ? 0xFFFFD740 : 0xFF80D8FF;
        popStart[col] = now;
        spawnBurst(col, perfect ? 12 : 7);
        addRipple(col, now);
        synth.play(best.midi);
        if (best.hold) {
            best.state = 1;
            holding[col] = best;
        } else {
            best.state = 2;
        }
    }

    private void releaseCol(int col) {
        Song.Note h = holding[col];
        if (h == null || state != PLAYING) return;
        if (songTime < h.timeMs + h.durMs - 250) {
            gameOver();
        } else {
            h.state = 2;
            holding[col] = null;
            score += 50;
        }
    }

    private void gameOver() {
        state = OVER;
        combo = 0;
        stars = 0;
        long now = System.currentTimeMillis();
        ovT0 = now;
        deathT0 = now;
        shakeUntil = now + 450;
        overFrac = (float) Math.max(0, Math.min(1, songTime / Math.max(1, song.endMs)));
        for (int i = 0; i < 3; i++) holding[i] = null;
        synth.play(36);
        saveBest();
    }

    private void finishSong() {
        state = DONE;
        ovT0 = System.currentTimeMillis();
        float ratio = perfects / (float) Math.max(1, song.notes.size());
        stars = ratio >= 0.8f ? 3 : (ratio >= 0.5f ? 2 : 1);
        for (int i = 0; i < 3; i++) spawnBurst(i, 10);
        saveBest();
    }

    private void saveBest() {
        if (saved) return;
        saved = true;
        int prev = Prefs.best(ctx, songIndex);
        newBest = score > prev && score > 0;
        Prefs.save(ctx, songIndex, score, stars);
    }

    // ---------------------------------------------------------------- effects

    private int freeParticle() {
        for (int i = 0; i < MAXP; i++) if (plife[i] <= 0) return i;
        return -1;
    }

    private void spawnBurst(int col, int count) {
        if (W == 0) return;
        float cx = (col + 0.5f) * (W / 3f), cy = hitY();
        for (int k = 0; k < count; k++) {
            int i = freeParticle();
            if (i < 0) return;
            double a = rnd.nextDouble() * Math.PI * 2;
            float sp = (0.05f + rnd.nextFloat() * 0.15f) * dens;
            px[i] = cx;
            py[i] = cy;
            pvx[i] = (float) Math.cos(a) * sp;
            pvy[i] = (float) Math.sin(a) * sp - 0.06f * dens;
            plife[i] = pmax[i] = 400 + rnd.nextInt(300);
            pcol[i] = COL[col];
        }
    }

    private void addRipple(int col, long now) {
        if (W == 0) return;
        rx[ripIdx] = (col + 0.5f) * (W / 3f);
        ry[ripIdx] = hitY();
        rt[ripIdx] = now;
        rc[ripIdx] = COL[col];
        ripIdx = (ripIdx + 1) % MAXR;
    }

    private void layoutFx(int w, int h) {
        W = w;
        H = h;
        bgP.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0xFF0A0F24, 0xFF1A1038, 0xFF0B1320}, null, Shader.TileMode.CLAMP));
        for (int i = 0; i < NSTARS; i++) {
            sx[i] = rnd.nextFloat() * w;
            sy[i] = rnd.nextFloat() * h;
            sv[i] = (0.01f + rnd.nextFloat() * 0.03f) * dens;
            sr[i] = (0.6f + rnd.nextFloat() * 1.4f) * dens;
        }
    }

    private void updateFx(double dt) {
        if (H == 0) return;
        float f = (float) dt;
        for (int i = 0; i < NSTARS; i++) {
            sy[i] += sv[i] * f;
            if (sy[i] > H) {
                sy[i] = 0;
                sx[i] = rnd.nextFloat() * W;
            }
        }
        for (int i = 0; i < MAXP; i++) {
            if (plife[i] <= 0) continue;
            px[i] += pvx[i] * f;
            py[i] += pvy[i] * f;
            pvy[i] += 0.0003f * dens * f;
            plife[i] -= f;
        }
        float k = Math.min(1f, f / 60f);
        for (int i = 0; i < 3; i++) {
            pad[i] += ((keyDown[i] ? 1f : 0f) - pad[i]) * k;
        }
        displayScore += (score - displayScore) * Math.min(1f, f / 110f);
        if (Math.abs(score - displayScore) < 1f) displayScore = score;

        if (state == PLAYING) {
            holdAcc += f;
            if (holdAcc > 60) {
                holdAcc = 0;
                for (int i = 0; i < 3; i++) if (holding[i] != null) spawnBurst(i, 2);
            }
        }
    }

    private void update(double dt) {
        synchronized (lock) {
            updateFx(dt);
            if (state != PLAYING) return;
            songTime += dt;
            boolean allDone = true;
            for (Song.Note n : song.notes) {
                if (n.state == 0) {
                    allDone = false;
                    if (songTime - n.timeMs > WIN) {
                        gameOver();
                        return;
                    }
                    if (n.timeMs > songTime + LEAD) break;
                } else if (n.state == 1) {
                    allDone = false;
                    if (songTime >= n.timeMs + n.durMs) {
                        n.state = 2;
                        holding[n.col] = null;
                        score += 50;
                    }
                }
            }
            if (allDone) finishSong();
        }
    }

    @Override
    public void run() {
        long last = System.nanoTime();
        while (running) {
            long now = System.nanoTime();
            double dt = (now - last) / 1e6;
            last = now;
            if (dt > 100) dt = 100;
            update(dt);
            Canvas c = null;
            try {
                c = getHolder().lockCanvas();
                if (c != null) draw(c);
            } catch (Exception ignored) {
            } finally {
                if (c != null) {
                    try {
                        getHolder().unlockCanvasAndPost(c);
                    } catch (Exception ignored) {
                    }
                }
            }
            long sleep = 33 - (System.nanoTime() - now) / 1000000;
            if (sleep > 0) {
                try {
                    Thread.sleep(sleep);
                } catch (InterruptedException ignored) {
                }
            }
        }
    }

    // ---------------------------------------------------------------- drawing

    private void txt(Canvas c, String s, float x, float y, float size, int color) {
        p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(size);
        p.setColor(color);
        c.drawText(s, x, y, p);
    }

    private void draw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w != W || h != H) layoutFx(w, h);
        long now = System.currentTimeMillis();

        synchronized (lock) {
            c.drawRect(0, 0, W, H, bgP);
            c.save();
            if (now < shakeUntil) {
                float amp = 7 * dens * (shakeUntil - now) / 450f;
                c.translate((rnd.nextFloat() - 0.5f) * 2 * amp, (rnd.nextFloat() - 0.5f) * 2 * amp);
            }
            drawWorld(c, now);
            c.restore();
            drawHud(c, now);
            if (state == PLAYING && songTime < 0) drawCountdown(c);
            if (now - deathT0 < 350) {
                p.setStyle(Paint.Style.FILL);
                p.setColor(Color.argb((int) (110 * (1 - (now - deathT0) / 350f)), 255, 40, 40));
                c.drawRect(0, 0, W, H, p);
            }
            if (state != PLAYING) drawOverlay(c, now);
        }
    }

    private void drawWorld(Canvas c, long now) {
        float hitY = hitY();
        float ppm = hitY / LEAD;
        float cw = W / 3f;
        float nh = H * 0.2f;
        float gap = 3 * dens;

        // background stars
        p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < NSTARS; i++) {
            p.setColor(Color.argb(40 + (int) (sr[i] * 25 / dens), 255, 255, 255));
            c.drawCircle(sx[i], sy[i], sr[i], p);
        }

        // lane flash
        for (int i = 0; i < 3; i++) {
            long age = now - flash[i];
            if (age < 200) {
                p.setColor(Fx.alpha(COL[i], 0.28f * (1 - age / 200f)));
                c.drawRect(i * cw, hitY - H * 0.5f, (i + 1) * cw, hitY + gap, p);
            }
        }

        // lane separators
        p.setStrokeWidth(Math.max(1, dens));
        p.setColor(0x33FFFFFF);
        c.drawLine(cw, 0, cw, hitY, p);
        c.drawLine(2 * cw, 0, 2 * cw, hitY, p);

        // hit line with glow
        p.setColor(0x2200E5FF);
        c.drawRect(0, hitY - 5 * dens, W, hitY + 5 * dens, p);
        p.setColor(0xFFFFFFFF);
        c.drawRect(0, hitY - dens, W, hitY + dens, p);

        // tiles
        float rad = 8 * dens;
        for (Song.Note n : song.notes) {
            if (n.state == 2) continue;
            float head = hitY - (float) (n.timeMs - songTime) * ppm;
            float bottom = head + nh / 2;
            float top = n.hold ? head - n.durMs * ppm - nh / 2 : head - nh / 2;
            if (n.state == 1) bottom = Math.min(bottom, hitY);
            if (bottom < 0) break;
            if (top > H) continue;
            float l = n.col * cw + gap, r = (n.col + 1) * cw - gap;
            int base = COL[n.col];
            if (n.state == 1) {
                float pulse = 0.5f + 0.5f * (float) Math.sin(now / 70.0);
                base = Fx.mix(base, 0xFFFFFFFF, 0.35f + 0.4f * pulse);
            }
            // glow
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(5 * dens);
            p.setColor(Fx.alpha(base, 0.22f));
            rg.set(l - 2 * dens, top - 2 * dens, r + 2 * dens, bottom + 2 * dens);
            c.drawRoundRect(rg, rad + 2 * dens, rad + 2 * dens, p);
            // body
            p.setStyle(Paint.Style.FILL);
            p.setColor(base);
            rf.set(l, top, r, bottom);
            c.drawRoundRect(rf, rad, rad, p);
            // highlight
            float hh = Math.min((bottom - top) * 0.4f, nh * 0.4f);
            p.setColor(0x44FFFFFF);
            rg.set(l + 3 * dens, top + 3 * dens, r - 3 * dens, top + 3 * dens + hh);
            c.drawRoundRect(rg, rad * 0.7f, rad * 0.7f, p);
            // border
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.5f * dens);
            p.setColor(0x99FFFFFF);
            c.drawRoundRect(rf, rad, rad, p);
            p.setStyle(Paint.Style.FILL);
        }

        // ripples
        for (int i = 0; i < MAXR; i++) {
            long age = now - rt[i];
            if (rt[i] == 0 || age < 0 || age > 400) continue;
            float t = age / 400f;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3 * dens * (1 - t) + 1);
            p.setColor(Fx.alpha(rc[i], 1 - t));
            c.drawCircle(rx[i], ry[i], cw * 0.15f + cw * 0.45f * t, p);
        }

        // particles
        p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < MAXP; i++) {
            if (plife[i] <= 0) continue;
            float a = plife[i] / pmax[i];
            p.setColor(Fx.alpha(pcol[i], a));
            c.drawCircle(px[i], py[i], (1.5f + 2.5f * a) * dens, p);
        }

        // judgement popups
        for (int i = 0; i < 3; i++) {
            if (popText[i] == null) continue;
            long age = now - popStart[i];
            if (age > 600) continue;
            float t = age / 600f;
            float s = 1f + 0.4f * Math.max(0f, 1f - age / 150f);
            c.save();
            float cx = (i + 0.5f) * cw, cy = hitY - nh * 1.1f - 18 * dens * t;
            c.scale(s, s, cx, cy);
            txt(c, popText[i], cx, cy, H / 20f, Fx.alpha(popColor[i], 1 - t * t));
            c.restore();
        }

        // key pads
        float padTop = hitY + 6 * dens, padBot = H - 6 * dens;
        for (int i = 0; i < 3; i++) {
            float inset = 3 * dens + pad[i] * 3 * dens;
            rf.set(i * cw + inset, padTop + pad[i] * 2 * dens, (i + 1) * cw - inset, padBot);
            p.setStyle(Paint.Style.FILL);
            p.setColor(Fx.alpha(COL[i], 0.10f + 0.65f * pad[i]));
            c.drawRoundRect(rf, 10 * dens, 10 * dens, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.5f * dens);
            p.setColor(Fx.alpha(COL[i], 0.7f));
            c.drawRoundRect(rf, 10 * dens, 10 * dens, p);
            txt(c, "" + (i + 1), (i + 0.5f) * cw, (padTop + padBot) / 2 + H / 36f, H / 12f,
                    Fx.mix(0xFF8899AA, 0xFFFFFFFF, pad[i]));
        }
    }

    private void drawHud(Canvas c, long now) {
        float size = H / 15f;
        p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.LEFT);
        p.setTextSize(size);
        p.setColor(0xFFFFFFFF);
        c.drawText("" + (int) displayScore, 8 * dens, size + 8 * dens, p);

        if (combo > 1) {
            float s = 1f + 0.6f * Math.max(0f, 1f - (now - comboPopT0) / 220f);
            float rxp = W - 8 * dens, ty = size + 8 * dens;
            c.save();
            c.scale(s, s, rxp, ty);
            p.setTextAlign(Paint.Align.RIGHT);
            p.setColor(0xFFFFD740);
            c.drawText("x" + combo, rxp, ty, p);
            c.restore();
        }

        float frac = (float) Math.max(0, Math.min(1, songTime / Math.max(1, song.endMs)));
        p.setColor(0x22FFFFFF);
        rf.set(0, 0, W, 4 * dens);
        c.drawRect(rf, p);
        p.setColor(0xFF00E5FF);
        rf.set(0, 0, W * frac, 4 * dens);
        c.drawRect(rf, p);
    }

    private void drawCountdown(Canvas c) {
        txt(c, song.name, W / 2f, H * 0.30f, H / 14f, 0xFFFFFFFF);
        double rem = -songTime;
        int num = (int) Math.ceil(rem / 600.0);
        if (num < 1 || num > 3) return;
        float frac = (float) ((rem % 600.0) / 600.0);
        float s = 1f + 0.5f * frac;
        c.save();
        c.scale(s, s, W / 2f, H * 0.5f);
        txt(c, "" + num, W / 2f, H * 0.5f, H / 5f, Fx.alpha(COL[(num - 1) % 3], 1 - frac * 0.6f));
        c.restore();
    }

    private void drawOverlay(Canvas c, long now) {
        float t = Math.min(1f, (now - ovT0) / 380f);
        float sc = 0.6f + 0.4f * over.getInterpolation(t);
        float al = Math.min(1f, t * 1.6f);

        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.argb((int) (170 * al), 0, 0, 0));
        c.drawRect(0, 0, W, H, p);

        float top, bot;
        int accent;
        if (state == PAUSED) {
            top = H * 0.30f;
            bot = H * 0.70f;
            accent = 0xFF00E5FF;
        } else {
            top = H * 0.14f;
            bot = H * 0.86f;
            accent = state == OVER ? 0xFFFF5252 : 0xFFFFD740;
        }
        float ch = bot - top;
        float big = H / 11f, mid = H / 16f, small = H / 20f;
        float blink = 0.65f + 0.35f * (float) Math.sin(now / 220.0);

        c.save();
        c.scale(sc, sc, W / 2f, H / 2f);
        rf.set(W * 0.07f, top, W * 0.93f, bot);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Fx.alpha(0xFF141B34, al));
        c.drawRoundRect(rf, 16 * dens, 16 * dens, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2 * dens);
        p.setColor(Fx.alpha(accent, al));
        c.drawRoundRect(rf, 16 * dens, 16 * dens, p);

        float cx = W / 2f;
        if (state == PAUSED) {
            txt(c, "מושהה", cx, top + ch * 0.32f, big, Fx.alpha(0xFFFFFFFF, al));
            txt(c, "לחץ OK להמשך", cx, top + ch * 0.60f, small, Fx.alpha(0xFF00E5FF, al * blink));
            txt(c, "לחץ חזרה ליציאה", cx, top + ch * 0.82f, small, Fx.alpha(0xFF8899AA, al));
        } else if (state == OVER) {
            txt(c, "המשחק נגמר", cx, top + ch * 0.20f, big, Fx.alpha(0xFFFF5252, al));
            txt(c, "ניקוד " + score, cx, top + ch * 0.38f, mid, Fx.alpha(0xFFFFFFFF, al));
            float l = W * 0.16f, r = W * 0.84f, y = top + ch * 0.50f;
            p.setStyle(Paint.Style.FILL);
            p.setColor(Fx.alpha(0xFF2A3350, al));
            rf.set(l, y, r, y + 8 * dens);
            c.drawRoundRect(rf, 4 * dens, 4 * dens, p);
            p.setColor(Fx.alpha(0xFFFF5252, al));
            rf.set(l, y, l + (r - l) * overFrac * t, y + 8 * dens);
            c.drawRoundRect(rf, 4 * dens, 4 * dens, p);
            txt(c, "התקדמות " + (int) (overFrac * 100) + "%", cx, top + ch * 0.64f, small,
                    Fx.alpha(0xFFB0BEC5, al));
            if (newBest) {
                txt(c, "שיא חדש", cx, top + ch * 0.74f, small, Fx.alpha(0xFFFFD740, al * blink));
            }
            txt(c, "לחץ OK לנסות שוב", cx, top + ch * 0.85f, small, Fx.alpha(0xFF00E5FF, al * blink));
            txt(c, "לחץ חזרה לתפריט", cx, top + ch * 0.94f, small * 0.9f, Fx.alpha(0xFF8899AA, al));
        } else {
            txt(c, "כל הכבוד", cx, top + ch * 0.18f, big, Fx.alpha(0xFFFFD740, al));
            float radius = W * 0.085f, cy = top + ch * 0.38f;
            for (int i = 0; i < 3; i++) {
                float sx0 = cx + (i - 1) * W * 0.24f;
                float st = (now - ovT0 - 250 - i * 220) / 300f;
                st = Math.max(0f, Math.min(1f, st));
                p.setStyle(Paint.Style.FILL);
                Fx.star(path, sx0, cy, radius);
                p.setColor(Fx.alpha(0xFF2A3350, al));
                c.drawPath(path, p);
                if (i < stars && st > 0) {
                    float s2 = over.getInterpolation(st);
                    Fx.star(path, sx0, cy, radius * s2);
                    p.setColor(0xFFFFD740);
                    c.drawPath(path, p);
                }
            }
            txt(c, "ניקוד " + score, cx, top + ch * 0.62f, mid, Fx.alpha(0xFFFFFFFF, al));
            if (newBest) {
                txt(c, "שיא חדש", cx, top + ch * 0.72f, small, Fx.alpha(0xFFFFD740, al * blink));
            }
            txt(c, "לחץ OK לשחק שוב", cx, top + ch * 0.85f, small, Fx.alpha(0xFF00E5FF, al * blink));
            txt(c, "לחץ חזרה לתפריט", cx, top + ch * 0.94f, small * 0.9f, Fx.alpha(0xFF8899AA, al));
        }
        c.restore();
    }

    // ---------------------------------------------------------------- surface

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        running = true;
        thread = new Thread(this, "game");
        thread.start();
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int w, int h) {
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        running = false;
        try {
            if (thread != null) thread.join();
        } catch (InterruptedException ignored) {
        }
    }
}