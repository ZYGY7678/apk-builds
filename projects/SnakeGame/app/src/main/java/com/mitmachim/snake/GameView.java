package com.mitmachim.snake;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.view.Choreographer;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Random;

public class GameView extends View implements Choreographer.FrameCallback {

    // כיוונים / מקש אמצע
    static final int UP = 0, RIGHT = 1, DOWN = 2, LEFT = 3, C = 4;
    static final int[] DX = {0, 1, 0, -1};
    static final int[] DY = {-1, 0, 1, 0};
    // מסכים
    static final int S_MENU = 0, S_GAME = 1, S_SPEED = 2, S_SCORES = 3, S_MAP = 4, S_ABOUT = 5;
    // מצבי משחק
    static final int ST_READY = 0, ST_RUN = 1, ST_PAUSE = 2, ST_OVER = 3;
    // פריטי תפריט
    static final int M_CONT = 0, M_NEW = 1, M_SPEED = 2, M_SOUND = 3, M_SCORES = 4, M_MAP = 5, M_ABOUT = 6;

    static final int[] SPEED_MS = {320, 240, 180, 140, 110, 85, 62, 42}; // 8 מהירויות
    static final int[] MAPS = {8, 12, 16, 20, 24, 30};                   // ריבועים לרוחב
    static final int[] PAY = {0, 3, 5, 6, 9, 12, 15};                    // לפי שניות שנותרו (1..6)

    final SharedPreferences sp;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final RectF rf = new RectF();
    final RectF[] rects = new RectF[10];
    final Random rnd = new Random();
    int nRects;

    int screen = S_MENU, sel = 0, st = ST_READY;
    int speed, mapIdx;
    boolean sound;
    String saveStr;

    int w, h, hudH, cols, rows, cell, offX, offY;
    int[] body;
    boolean[] occ;
    int len, dir, food = -1, bonusPos = -1, score, eaten;
    long bonusNs, popupNs;
    String popup = "";
    boolean inTable, win;

    long acc, lastNs;
    boolean attached;
    ToneGenerator tg;
    float tx, ty;
    boolean moved;

    public GameView(Context c) {
        super(c);
        sp = c.getSharedPreferences("snake", 0);
        speed = Math.max(1, Math.min(8, sp.getInt("speed", 3)));
        mapIdx = Math.max(0, Math.min(MAPS.length - 1, sp.getInt("map", 2)));
        sound = sp.getBoolean("sound", true);
        saveStr = sp.getString("save", null);
        for (int i = 0; i < rects.length; i++) rects[i] = new RectF();
    }

    float dp(float v) { return v * getResources().getDisplayMetrics().density; }

    // ---------------------------------------------------------------- lifecycle

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        attached = true;
        lastNs = 0;
        try { if (tg == null) tg = new ToneGenerator(AudioManager.STREAM_MUSIC, 80); } catch (Exception e) { tg = null; }
        Choreographer.getInstance().postFrameCallback(this);
    }

    @Override protected void onDetachedFromWindow() {
        attached = false;
        Choreographer.getInstance().removeFrameCallback(this);
        if (tg != null) { try { tg.release(); } catch (Exception e) { } tg = null; }
        super.onDetachedFromWindow();
    }

    @Override protected void onSizeChanged(int nw, int nh, int ow, int oh) {
        w = nw; h = nh;
        hudH = Math.max((int) (nh * 0.08f), 20);
    }

    public void pauseGame() {
        if (screen == S_GAME && st == ST_RUN) st = ST_PAUSE;
        if (screen == S_GAME && st == ST_PAUSE) saveGame();
    }

    // ---------------------------------------------------------------- game loop

    @Override public void doFrame(long ns) {
        if (lastNs == 0) lastNs = ns;
        long dt = ns - lastNs;
        lastNs = ns;
        if (dt > 100000000L) dt = 100000000L;
        if (dt < 0) dt = 0;
        if (screen == S_GAME) {
            if (st == ST_RUN) {
                acc += dt;
                long iv = SPEED_MS[speed - 1] * 1000000L;
                while (acc >= iv && st == ST_RUN) { acc -= iv; step(); }
                if (st == ST_RUN && bonusPos >= 0) {
                    bonusNs -= dt;
                    if (bonusNs <= 0) bonusPos = -1;
                }
                if (popupNs > 0) popupNs -= dt;
            }
            invalidate();
        }
        if (attached) Choreographer.getInstance().postFrameCallback(this);
    }

    // ---------------------------------------------------------------- game logic

    int layout(int c) {
        cell = Math.max(1, w / c);
        int r = (h - hudH) / cell;
        offX = (w - cell * c) / 2;
        offY = hudH + ((h - hudH) - cell * r) / 2;
        return r;
    }

    void alloc(int c) {
        cols = c;
        rows = layout(c);
        body = new int[cols * rows + 2];
        occ = new boolean[cols * rows];
    }

    void newGame() {
        clearSave();
        alloc(MAPS[mapIdx]);
        len = 3;
        int cx = cols / 2, cy = rows / 2;
        for (int k = 0; k < 3; k++) { body[k] = cy * cols + (cx - k); occ[body[k]] = true; }
        dir = RIGHT; score = 0; eaten = 0; bonusPos = -1; bonusNs = 0; popupNs = 0;
        inTable = false; win = false; acc = 0;
        placeFood();
        screen = S_GAME; st = ST_READY;
        invalidate();
    }

    void placeFood() {
        int n = cols * rows, s = rnd.nextInt(n);
        for (int k = 0; k < n; k++) {
            int q = (s + k) % n;
            if (!occ[q] && q != bonusPos) { food = q; return; }
        }
        food = -1;
    }

    void placeBonus() {
        int n = cols * rows, s = rnd.nextInt(n);
        for (int k = 0; k < n; k++) {
            int q = (s + k) % n;
            if (!occ[q] && q != food) { bonusPos = q; bonusNs = 6000000000L; return; }
        }
    }

    int bonusSecs() {
        int s = (int) ((bonusNs + 999999999L) / 1000000000L);
        return Math.max(1, Math.min(6, s));
    }

    void step() {
        int hx = body[0] % cols + DX[dir];
        int hy = body[0] / cols + DY[dir];
        if (hx < 0 || hy < 0 || hx >= cols || hy >= rows) { die(); return; }
        int np = hy * cols + hx;
        boolean eat = (np == food);
        if (!eat) occ[body[len - 1]] = false;
        if (occ[np]) { die(); return; }
        System.arraycopy(body, 0, body, 1, eat ? len : len - 1);
        if (eat) len++;
        body[0] = np;
        occ[np] = true;

        if (np == bonusPos) {
            int g = PAY[bonusSecs()];
            score += g;
            bonusPos = -1;
            popup = "+" + g; popupNs = 1200000000L;
            play(1);
        }
        if (eat) {
            score++; eaten++;
            play(0);
            if (len >= cols * rows) { win = true; die(); return; }
            placeFood();
            if (eaten % 6 == 0 && bonusPos < 0) placeBonus();
        }
    }

    void die() {
        st = ST_OVER;
        play(2);
        clearSave();
        inTable = addScore();
        invalidate();
    }

    // ---------------------------------------------------------------- save / resume / scores

    void clearSave() {
        saveStr = null;
        sp.edit().remove("save").apply();
    }

    void saveGame() {
        StringBuilder sb = new StringBuilder();
        sb.append(cols).append(',').append(rows).append(',').append(dir).append(',').append(food).append(',')
          .append(bonusPos).append(',').append(bonusNs / 1000000L).append(',').append(score).append(',')
          .append(eaten).append(',').append(len);
        for (int i = 0; i < len; i++) sb.append(',').append(body[i]);
        saveStr = sb.toString();
        sp.edit().putString("save", saveStr).apply();
    }

    void resumeGame() {
        try {
            String[] a = saveStr.split(",");
            int i = 0;
            int c = Integer.parseInt(a[i++]), r = Integer.parseInt(a[i++]);
            alloc(c);
            if (rows != r) throw new RuntimeException("size");
            dir = Integer.parseInt(a[i++]);
            food = Integer.parseInt(a[i++]);
            bonusPos = Integer.parseInt(a[i++]);
            bonusNs = Long.parseLong(a[i++]) * 1000000L;
            score = Integer.parseInt(a[i++]);
            eaten = Integer.parseInt(a[i++]);
            len = Integer.parseInt(a[i++]);
            for (int k = 0; k < len; k++) { body[k] = Integer.parseInt(a[i++]); occ[body[k]] = true; }
            screen = S_GAME; st = ST_PAUSE; acc = 0; popupNs = 0; inTable = false; win = false;
        } catch (Exception e) {
            clearSave();
            screen = S_MENU; sel = 0;
        }
        invalidate();
    }

    ArrayList<int[]> loadScores() {
        ArrayList<int[]> l = new ArrayList<int[]>();
        String s = sp.getString("scores", "");
        if (s.length() > 0) for (String e : s.split(";")) {
            try {
                String[] a = e.split(":");
                l.add(new int[]{Integer.parseInt(a[0]), Integer.parseInt(a[1]), Integer.parseInt(a[2])});
            } catch (Exception x) { }
        }
        return l;
    }

    boolean addScore() {
        if (score <= 0) return false;
        ArrayList<int[]> l = loadScores();
        int[] me = new int[]{score, speed, cols};
        l.add(me);
        Collections.sort(l, new Comparator<int[]>() {
            public int compare(int[] a, int[] b) { return b[0] - a[0]; }
        });
        boolean in = l.indexOf(me) < 10;
        while (l.size() > 10) l.remove(l.size() - 1);
        StringBuilder sb = new StringBuilder();
        for (int[] e : l) sb.append(e[0]).append(':').append(e[1]).append(':').append(e[2]).append(';');
        sp.edit().putString("scores", sb.toString()).apply();
        return in;
    }

    void play(int t) {
        if (!sound || tg == null) return;
        try {
            if (t == 0) tg.startTone(ToneGenerator.TONE_DTMF_5, 60);
            else if (t == 1) tg.startTone(ToneGenerator.TONE_PROP_ACK, 250);
            else tg.startTone(ToneGenerator.TONE_PROP_NACK, 350);
        } catch (Exception e) { }
    }

    // ---------------------------------------------------------------- input

    static int dirOf(int k) {
        switch (k) {
            case KeyEvent.KEYCODE_DPAD_UP: case KeyEvent.KEYCODE_2: case KeyEvent.KEYCODE_NUMPAD_2: return UP;
            case KeyEvent.KEYCODE_DPAD_DOWN: case KeyEvent.KEYCODE_8: case KeyEvent.KEYCODE_NUMPAD_8: return DOWN;
            case KeyEvent.KEYCODE_DPAD_LEFT: case KeyEvent.KEYCODE_4: case KeyEvent.KEYCODE_NUMPAD_4: return LEFT;
            case KeyEvent.KEYCODE_DPAD_RIGHT: case KeyEvent.KEYCODE_6: case KeyEvent.KEYCODE_NUMPAD_6: return RIGHT;
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_5:
            case KeyEvent.KEYCODE_NUMPAD_5: case KeyEvent.KEYCODE_NUMPAD_ENTER: return C;
        }
        return -1;
    }

    public boolean mapped(int k) { return dirOf(k) >= 0; }

    public boolean onKey(int code, int rep) {
        int d = dirOf(code);
        if (d < 0) return false;
        if (screen == S_GAME) return gameKey(d, rep);
        menuKey(d, rep);
        return true;
    }

    // כל לחיצה מבוצעת מיד: הכיוון משתנה והנחש זז צעד באותו רגע, בלי להמתין לטיק.
    // שתי לחיצות מהירות (למשל למעלה ואז שמאלה) מבוצעות שתיהן, אחת אחרי השנייה, ללא תור וללא דילאי.
    boolean gameKey(int d, int rep) {
        if (d == C) {
            if (rep > 0) return true;
            if (st == ST_READY) { st = ST_RUN; acc = 0; }
            else if (st == ST_RUN) st = ST_PAUSE;
            else if (st == ST_PAUSE) { st = ST_RUN; acc = 0; }
            else toMenu();
            invalidate();
            return true;
        }
        if (st == ST_OVER) return true;
        if (d == ((dir + 2) & 3)) return true;       // אין היפוך של 180 מעלות
        if (st == ST_RUN && d == dir) return true;    // אותו כיוון - אין צורך
        dir = d;
        st = ST_RUN;
        step();
        acc = 0;
        invalidate();
        return true;
    }

    void toMenu() {
        if (st == ST_RUN || st == ST_PAUSE) saveGame();
        screen = S_MENU; sel = 0;
        invalidate();
    }

    public boolean back() {
        if (screen == S_GAME) { toMenu(); return true; }
        if (screen != S_MENU) { goHome(); return true; }
        return false;
    }

    int[] menuIds() {
        return saveStr != null
                ? new int[]{M_CONT, M_NEW, M_SPEED, M_SOUND, M_SCORES, M_MAP, M_ABOUT}
                : new int[]{M_NEW, M_SPEED, M_SOUND, M_SCORES, M_MAP, M_ABOUT};
    }

    int menuPos(int id) {
        int[] m = menuIds();
        for (int i = 0; i < m.length; i++) if (m[i] == id) return i;
        return 0;
    }

    int count() {
        switch (screen) {
            case S_MENU: return menuIds().length;
            case S_SPEED: return 8;
            case S_MAP: return MAPS.length;
        }
        return 0;
    }

    void goHome() {
        int id = M_NEW;
        if (screen == S_SPEED) id = M_SPEED;
        else if (screen == S_SCORES) id = M_SCORES;
        else if (screen == S_MAP) id = M_MAP;
        else if (screen == S_ABOUT) id = M_ABOUT;
        screen = S_MENU;
        sel = menuPos(id);
        invalidate();
    }

    void menuKey(int d, int rep) {
        if (screen == S_SCORES || screen == S_ABOUT) {
            if (d == C && rep == 0) goHome();
            return;
        }
        int n = count();
        if (d == UP) sel = (sel + n - 1) % n;
        else if (d == DOWN) sel = (sel + 1) % n;
        else if (d == C) { if (rep == 0) activate(); }
        else if (screen == S_MENU) adjust(d == RIGHT ? 1 : -1);
        invalidate();
    }

    void adjust(int dlt) {
        int id = menuIds()[sel];
        if (id == M_SPEED) {
            speed = Math.max(1, Math.min(8, speed + dlt));
            sp.edit().putInt("speed", speed).apply();
        } else if (id == M_SOUND) {
            sound = !sound;
            sp.edit().putBoolean("sound", sound).apply();
            play(0);
        } else if (id == M_MAP) {
            int m = Math.max(0, Math.min(MAPS.length - 1, mapIdx + dlt));
            if (m != mapIdx) { mapIdx = m; sp.edit().putInt("map", mapIdx).apply(); clearSave(); }
        }
        sel = menuPos(id);
    }

    void activate() {
        if (screen == S_MENU) {
            switch (menuIds()[sel]) {
                case M_CONT: resumeGame(); break;
                case M_NEW: newGame(); break;
                case M_SPEED: screen = S_SPEED; sel = speed - 1; break;
                case M_SOUND:
                    sound = !sound;
                    sp.edit().putBoolean("sound", sound).apply();
                    play(0);
                    break;
                case M_SCORES: screen = S_SCORES; break;
                case M_MAP: screen = S_MAP; sel = mapIdx; break;
                case M_ABOUT: screen = S_ABOUT; break;
            }
        } else if (screen == S_SPEED) {
            speed = sel + 1;
            sp.edit().putInt("speed", speed).apply();
            goHome();
        } else if (screen == S_MAP) {
            if (sel != mapIdx) { mapIdx = sel; sp.edit().putInt("map", mapIdx).apply(); clearSave(); }
            goHome();
        }
    }

    // תמיכה במגע (החלקה במשחק, לחיצה בתפריט)
    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                tx = e.getX(); ty = e.getY(); moved = false;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (screen == S_GAME) {
                    float dx = e.getX() - tx, dy = e.getY() - ty;
                    if (Math.max(Math.abs(dx), Math.abs(dy)) > dp(18)) {
                        gameKey(Math.abs(dx) > Math.abs(dy) ? (dx > 0 ? RIGHT : LEFT) : (dy > 0 ? DOWN : UP), 0);
                        tx = e.getX(); ty = e.getY(); moved = true;
                    }
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (!moved) {
                    if (screen == S_GAME) gameKey(C, 0);
                    else if (screen == S_SCORES || screen == S_ABOUT) menuKey(C, 0);
                    else for (int i = 0; i < nRects; i++) {
                        if (rects[i].contains(e.getX(), e.getY())) { sel = i; menuKey(C, 0); break; }
                    }
                }
                return true;
        }
        return true;
    }

    // ---------------------------------------------------------------- drawing

    void txt(Canvas cv, String s, float x, float y, float size, int color, Paint.Align a, float maxW) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        p.setTextAlign(a);
        p.setTextSize(size);
        if (maxW > 0) {
            float m = p.measureText(s);
            if (m > maxW) p.setTextSize(size * maxW / m);
        }
        cv.drawText(s, x, y, p);
    }

    @Override protected void onDraw(Canvas cv) {
        cv.drawColor(0xFF0B1620);
        switch (screen) {
            case S_GAME: drawGame(cv); break;
            case S_SCORES: drawScores(cv); break;
            case S_ABOUT: drawAbout(cv); break;
            case S_SPEED: {
                String[] l = new String[8];
                for (int i = 0; i < 8; i++) l[i] = "רמה " + (i + 1);
                drawList(cv, "מהירות", l, null, speed - 1);
                break;
            }
            case S_MAP: {
                String[] l = new String[MAPS.length];
                for (int i = 0; i < l.length; i++) l[i] = "רוחב " + MAPS[i] + " ריבועים";
                drawList(cv, "גודל מפה", l, null, mapIdx);
                break;
            }
            default: drawMenu(cv);
        }
    }

    void drawMenu(Canvas cv) {
        int[] m = menuIds();
        String[] l = new String[m.length], v = new String[m.length];
        for (int i = 0; i < m.length; i++) {
            switch (m[i]) {
                case M_CONT: l[i] = "המשך"; break;
                case M_NEW: l[i] = "משחק חדש"; break;
                case M_SPEED: l[i] = "מהירות"; v[i] = "" + speed; break;
                case M_SOUND: l[i] = "צלילים"; v[i] = sound ? "פועל" : "כבוי"; break;
                case M_SCORES: l[i] = "טבלת שיאים"; break;
                case M_MAP: l[i] = "גודל מפה"; v[i] = "" + MAPS[mapIdx]; break;
                case M_ABOUT: l[i] = "אודות"; break;
            }
        }
        drawList(cv, "סנייק", l, v, -1);
    }

    void drawList(Canvas cv, String title, String[] lab, String[] val, int cur) {
        int n = lab.length;
        txt(cv, title, w / 2f, h * 0.10f, Math.min(h * 0.065f, dp(30)), 0xFF76FF03, Paint.Align.CENTER, w * 0.9f);
        float top = h * 0.15f, margin = dp(10);
        float ih = Math.min((h - top - margin) / n, dp(54));
        float gap = Math.max(3f, ih * 0.14f);
        nRects = n;
        for (int i = 0; i < n; i++) {
            float y0 = top + i * ih;
            rf.set(margin, y0 + gap / 2, w - margin, y0 + ih - gap / 2);
            rects[i].set(rf);
            p.setStyle(Paint.Style.FILL);
            p.setColor(i == sel ? 0xFF2E7D32 : (i == cur ? 0xFF1F5C7A : 0xFF1B2F3E));
            cv.drawRect(rf, p);
            if (i == sel) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(dp(2));
                p.setColor(0xFFFFFFFF);
                cv.drawRect(rf, p);
            }
            float ts = (ih - gap) * 0.5f;
            float by = rf.centerY() + ts * 0.35f;
            txt(cv, lab[i], rf.right - dp(12), by, ts, 0xFFFFFFFF, Paint.Align.RIGHT, rf.width() * 0.62f);
            if (val != null && val[i] != null)
                txt(cv, val[i], rf.left + dp(12), by, ts, 0xFFFFD54F, Paint.Align.LEFT, rf.width() * 0.3f);
        }
    }

    void drawScores(Canvas cv) {
        txt(cv, "טבלת שיאים", w / 2f, h * 0.10f, Math.min(h * 0.065f, dp(30)), 0xFF76FF03, Paint.Align.CENTER, w * 0.9f);
        ArrayList<int[]> l = loadScores();
        if (l.isEmpty()) {
            txt(cv, "אין שיאים עדיין", w / 2f, h * 0.4f, dp(18), 0xFFB0BEC5, Paint.Align.CENTER, w * 0.9f);
        }
        float top = h * 0.15f;
        float rh = Math.min((h - top - dp(34)) / 10f, dp(32));
        float ts = rh * 0.6f;
        for (int i = 0; i < l.size(); i++) {
            int[] e = l.get(i);
            float y = top + i * rh + rh * 0.72f;
            txt(cv, (i + 1) + ".", w - dp(10), y, ts, 0xFF9ECBE6, Paint.Align.RIGHT, 0);
            txt(cv, "" + e[0], w - dp(50), y, ts, 0xFFFFD54F, Paint.Align.RIGHT, 0);
            txt(cv, "מהירות " + e[1] + " • מפה " + e[2], dp(10), y, ts * 0.8f, 0xFFB0BEC5, Paint.Align.LEFT, w * 0.5f);
        }
        txt(cv, "אמצע = חזרה", w / 2f, h - dp(10), dp(13), 0xFF78909C, Paint.Align.CENTER, w * 0.9f);
    }

    void drawAbout(Canvas cv) {
        txt(cv, "סנייק", w / 2f, h * 0.30f, Math.min(h * 0.09f, dp(40)), 0xFF76FF03, Paint.Align.CENTER, w * 0.9f);
        float s = Math.min(h * 0.045f, dp(20));
        txt(cv, "פותח על ידי חייא שיאומי", w / 2f, h * 0.45f, s, 0xFFFFFFFF, Paint.Align.CENTER, w * 0.92f);
        txt(cv, "ממתמחים טופ", w / 2f, h * 0.45f + s * 1.6f, s, 0xFFFFD54F, Paint.Align.CENTER, w * 0.92f);
        txt(cv, "אמצע = חזרה", w / 2f, h - dp(10), dp(13), 0xFF78909C, Paint.Align.CENTER, w * 0.9f);
    }

    void cellRect(int pos, float inset) {
        int x = pos % cols, y = pos / cols;
        rf.set(offX + x * cell + inset, offY + y * cell + inset, offX + (x + 1) * cell - inset, offY + (y + 1) * cell - inset);
    }

    void drawGame(Canvas cv) {
        float ts = hudH * 0.62f, by = hudH * 0.5f + ts * 0.35f;
        txt(cv, "ניקוד: " + score, w - dp(8), by, ts, 0xFFFFFFFF, Paint.Align.RIGHT, w * 0.4f);
        txt(cv, "מהירות " + speed, dp(8), by, ts, 0xFF9ECBE6, Paint.Align.LEFT, w * 0.3f);
        if (bonusPos >= 0) txt(cv, "" + bonusSecs(), w / 2f, by, ts, 0xFFFF5252, Paint.Align.CENTER, 0);
        else if (popupNs > 0) txt(cv, popup, w / 2f, by, ts, 0xFFFFEB3B, Paint.Align.CENTER, 0);

        float gw = cell * cols, gh = cell * rows;
        // רשת ריבועים
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1f);
        p.setColor(0xFF152633);
        for (int i = 0; i <= cols; i++) { float x = offX + i * cell; cv.drawLine(x, offY, x, offY + gh, p); }
        for (int j = 0; j <= rows; j++) { float y = offY + j * cell; cv.drawLine(offX, y, offX + gw, y, p); }
        p.setStrokeWidth(dp(2));
        p.setColor(0xFF4FC3F7);
        cv.drawRect(offX, offY, offX + gw, offY + gh, p);
        p.setStyle(Paint.Style.FILL);

        float inset = Math.max(1f, cell * 0.08f);
        if (food >= 0) { cellRect(food, inset); p.setColor(0xFFFFD54F); cv.drawRect(rf, p); }
        if (bonusPos >= 0) {
            int secs = bonusSecs();
            boolean show = secs > 2 || ((bonusNs / 150000000L) & 1L) == 0;
            if (show) {
                cellRect(bonusPos, 0f);
                p.setColor(0xFFFF1744);
                cv.drawRect(rf, p);
                if (cell >= dp(14)) txt(cv, "" + secs, rf.centerX(), rf.centerY() + cell * 0.25f, cell * 0.7f, 0xFFFFFFFF, Paint.Align.CENTER, 0);
            }
        }
        for (int i = len - 1; i >= 0; i--) {
            cellRect(body[i], inset);
            p.setColor(i == 0 ? 0xFF76FF03 : ((i & 1) == 0 ? 0xFF2E9E2E : 0xFF36B336));
            cv.drawRect(rf, p);
        }

        if (st == ST_READY) overlay(cv, "מוכן?", "לחץ על חץ להתחלה", null);
        else if (st == ST_PAUSE) overlay(cv, "מושהה", "לחץ על חץ להמשך", "חזור = תפריט");
        else if (st == ST_OVER)
            overlay(cv, win ? "ניצחת!" : "המשחק נגמר",
                    "ניקוד: " + score + (inTable ? "  - נכנסת לשיאים!" : ""), "אמצע = תפריט");
    }

    void overlay(Canvas cv, String a, String b, String c) {
        float bh = h * 0.28f, top = (h - bh) / 2f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xCC000000);
        cv.drawRect(0, top, w, top + bh, p);
        float s = bh * 0.2f;
        txt(cv, a, w / 2f, top + bh * 0.30f, s, 0xFFFFFFFF, Paint.Align.CENTER, w * 0.9f);
        if (b != null) txt(cv, b, w / 2f, top + bh * 0.58f, s * 0.75f, 0xFFFFD54F, Paint.Align.CENTER, w * 0.9f);
        if (c != null) txt(cv, c, w / 2f, top + bh * 0.86f, s * 0.65f, 0xFFB0BEC5, Paint.Align.CENTER, w * 0.9f);
    }
}
