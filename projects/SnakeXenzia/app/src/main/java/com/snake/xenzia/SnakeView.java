package com.snake.xenzia;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.media.ToneGenerator;
import android.os.Handler;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.Random;

public class SnakeView extends View {
    static final int COLS = 12;
    static final int MENU = 0;
    static final int SCORE = 1;
    static final int PLAY = 2;
    static final int OVER = 3;
    static final int SUB = 4;
    static final int TOP = 5;
    static final int SPEEDS = 9;

    static final String TITLE = "סנייק קסנזיה";
    static final String T_OK = "אישור";
    static final String T_SELECT = "בחר";
    static final String T_BACK = "חזרה";
    static final String[] ITEMS = {"משחק חדש", "רמה", "סוג משחק", "שיא", "צלילים"};
    static final String[] TYPES = {"קלאסי", "בלי קירות"};
    static final String[] ONOFF = {"מופעל", "כבוי"};
    static final int[] DX = {0, 1, 0, -1};
    static final int[] DY = {-1, 0, 1, 0};

    // ----- Palette -----
    static final int BG_TOP = 0xFF0A0F24;
    static final int BG_BOT = 0xFF1A1040;
    static final int ACCENT = 0xFF7C5CFF;
    static final int ACCENT2 = 0xFF2FB8FF;
    static final int MINT = 0xFF34F5C5;
    static final int TEAL = 0xFF0E78B4;
    static final int FOOD_COL = 0xFFFFA62B;
    static final int BONUS_COL = 0xFFFF2D3B;
    static final int GOLD = 0xFFFFD60A;
    static final int TEXT_DIM = 0xFF8E97C8;
    static final int TEXT_SOFT = 0xFFD7DCF5;

    // ----- Bonus (red dot) -----
    static final long BONUS_MS = 6000L;

    private int apples;
    private final int[] best;
    private long bonusEnd;
    private boolean bonusOn;
    private int bx;
    private int by;
    private int cell;
    private int hud;
    private int dir;
    private int fx;
    private int fy;
    private final Handler h;
    private long lastStep;
    private float listIh;
    private float listY0;
    private int ox;
    private int oy;
    private final Paint p;
    private final Paint sh;
    private final RectF rf;
    private final ArrayList<Integer> q;
    private int rank;
    private final Random rnd;
    private int rows;
    private int score;
    private int sel;
    private final ArrayList<int[]> snake;
    private boolean sound;
    private final SharedPreferences sp;
    private int speed;
    private int state;
    private int subKind;
    private int subN;
    private int subSel;
    private boolean swiped;
    private float sx;
    private float sy;
    private ToneGenerator tg;
    private final Runnable tickR;
    private int type;
    private final Typeface reg;
    private final Typeface bold;
    private Shader bgShader;
    private Shader glow1;
    private Shader glow2;

    public SnakeView(Context context) {
        super(context);
        this.p = new Paint(Paint.ANTI_ALIAS_FLAG);
        this.sh = new Paint(Paint.ANTI_ALIAS_FLAG);
        this.rf = new RectF();
        this.h = new Handler();
        this.rnd = new Random();
        this.state = MENU;
        this.sel = 0;
        this.speed = 4;
        this.type = 1;
        this.score = 0;
        this.rank = -1;
        this.subKind = 0;
        this.subSel = 0;
        this.subN = 0;
        this.sound = true;
        this.best = new int[TOP];
        this.listY0 = 0.0f;
        this.listIh = 1.0f;
        this.snake = new ArrayList<int[]>();
        this.q = new ArrayList<Integer>();
        this.dir = 1;
        this.fx = -1;
        this.fy = -1;
        this.apples = 0;
        this.bonusOn = false;
        this.bonusEnd = 0L;
        this.lastStep = 0L;
        this.reg = Typeface.SANS_SERIF;
        this.bold = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD);
        this.tickR = new Runnable() {
            @Override
            public void run() {
                SnakeView.this.tick();
            }
        };
        this.sp = context.getSharedPreferences("snake", 0);
        this.speed = this.sp.getInt("speed", 4);
        if (this.speed < 1 || this.speed > SPEEDS) {
            this.speed = 4;
        }
        this.type = this.sp.getInt("type", 1);
        if (this.type < 0 || this.type > 1) {
            this.type = 1;
        }
        this.sound = this.sp.getBoolean("sound", true);
        loadScores();
        setFocusable(true);
        setFocusableInTouchMode(true);
    }

    // =====================================================================
    // Scores
    // =====================================================================

    private void loadScores() {
        Arrays.fill(this.best, 0);
        String string = this.sp.getString("scores", "");
        if (string.length() > 0) {
            String[] split = string.split(",");
            for (int i = 0; i < split.length && i < TOP; i++) {
                try {
                    this.best[i] = Integer.parseInt(split[i].trim());
                } catch (NumberFormatException e) {
                    this.best[i] = 0;
                }
            }
            Arrays.sort(this.best);
            for (int i2 = 0; i2 < 2; i2++) {
                int t = this.best[i2];
                this.best[i2] = this.best[4 - i2];
                this.best[4 - i2] = t;
            }
            return;
        }
        int old = this.sp.getInt("high", 0);
        if (old > 0) {
            this.best[0] = old;
        }
    }

    private void save() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < TOP; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(this.best[i]);
        }
        this.sp.edit().putInt("speed", this.speed).putInt("type", this.type)
                .putBoolean("sound", this.sound).putString("scores", sb.toString()).commit();
    }

    private int addScore(int s) {
        if (s <= 0) {
            return -1;
        }
        int pos = -1;
        for (int i = 0; i < TOP; i++) {
            if (s > this.best[i]) {
                pos = i;
                break;
            }
        }
        if (pos < 0) {
            return -1;
        }
        for (int i = TOP - 1; i > pos; i--) {
            this.best[i] = this.best[i - 1];
        }
        this.best[pos] = s;
        return pos;
    }

    // =====================================================================
    // Layout
    // =====================================================================

    @Override
    protected void onSizeChanged(int w, int hh, int ow, int oh) {
        this.cell = Math.max(1, w / COLS);
        this.hud = (this.cell * 19) / 10;
        this.ox = (w - this.cell * COLS) / 2;
        int avail = hh - this.hud;
        this.rows = Math.max(1, avail / this.cell);
        this.oy = this.hud + (avail - this.rows * this.cell) / 2;

        float big = Math.max(w, hh) * 0.6f;
        this.bgShader = new LinearGradient(0, 0, 0, hh, BG_TOP, BG_BOT, Shader.TileMode.CLAMP);
        this.glow1 = new RadialGradient(w * 0.92f, hh * 0.04f, big, 0x407C5CFF, 0x007C5CFF, Shader.TileMode.CLAMP);
        this.glow2 = new RadialGradient(w * 0.04f, hh * 0.96f, big, 0x302FB8FF, 0x002FB8FF, Shader.TileMode.CLAMP);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        this.h.removeCallbacks(this.tickR);
        if (this.tg != null) {
            this.tg.release();
            this.tg = null;
        }
    }

    // =====================================================================
    // Game logic
    // =====================================================================

    private void startGame() {
        this.snake.clear();
        int mid = this.rows / 2;
        this.snake.add(new int[]{4, mid});
        this.snake.add(new int[]{3, mid});
        this.snake.add(new int[]{2, mid});
        this.dir = 1;
        this.q.clear();
        this.score = 0;
        this.rank = -1;
        this.apples = 0;
        this.bonusOn = false;
        this.fx = -1;
        this.fy = -1;
        this.state = PLAY;
        if (placeFood()) {
            this.h.removeCallbacks(this.tickR);
            this.lastStep = SystemClock.uptimeMillis();
            this.h.postDelayed(this.tickR, delay());
            invalidate();
            return;
        }
        die();
    }

    private int delay() {
        return 240 - ((this.speed - 1) * 22);
    }

    private ArrayList<int[]> freeCells() {
        ArrayList<int[]> list = new ArrayList<int[]>();
        for (int i = 0; i < COLS; i++) {
            for (int j = 0; j < this.rows; j++) {
                if ((i == this.fx && j == this.fy) || (this.bonusOn && i == this.bx && j == this.by)) {
                    continue;
                }
                boolean taken = false;
                Iterator<int[]> it = this.snake.iterator();
                while (it.hasNext()) {
                    int[] s = it.next();
                    if (s[0] == i && s[1] == j) {
                        taken = true;
                        break;
                    }
                }
                if (!taken) {
                    list.add(new int[]{i, j});
                }
            }
        }
        return list;
    }

    private boolean placeFood() {
        ArrayList<int[]> free = freeCells();
        if (free.isEmpty()) {
            return false;
        }
        int[] c = free.get(this.rnd.nextInt(free.size()));
        this.fx = c[0];
        this.fy = c[1];
        return true;
    }

    private void spawnBonus() {
        ArrayList<int[]> free = freeCells();
        if (!free.isEmpty()) {
            int[] c = free.get(this.rnd.nextInt(free.size()));
            this.bx = c[0];
            this.by = c[1];
            this.bonusOn = true;
            this.bonusEnd = SystemClock.uptimeMillis() + BONUS_MS;
        }
    }

    /** Which second of the bonus we're in: 6 right after it appears, down to 1. */
    private int bonusSeconds(long now) {
        return Math.max(1, Math.min(6, (int) Math.ceil((this.bonusEnd - now) / 1000.0d)));
    }

    /** Catching the red dot at second 6 = 10, 5 = 8, 4 = 6, 3 = 4, 2 = 2, 1 = 1. */
    private int pointsForSecond(int sec) {
        if (sec >= 2) {
            return (sec - 1) * 2;
        }
        return 1;
    }

    private int bonusPoints(long now) {
        return pointsForSecond(bonusSeconds(now));
    }

    public void tick() {
        if (this.state != PLAY) {
            return;
        }
        long now = SystemClock.uptimeMillis();
        if (this.bonusOn && now >= this.bonusEnd) {
            this.bonusOn = false;
        }
        if (!this.q.isEmpty()) {
            this.dir = this.q.remove(0).intValue();
        }
        int[] head = this.snake.get(0);
        int nx = head[0] + DX[this.dir];
        int ny = head[1] + DY[this.dir];
        if (this.type == 0 && !(nx >= 0 && nx < COLS && ny >= 0 && ny < this.rows)) {
            die();
            return;
        }
        int cx = (nx + COLS) % COLS;
        int cy = (ny + this.rows) % this.rows;
        boolean ateFood = cx == this.fx && cy == this.fy;
        boolean ateBonus = this.bonusOn && cx == this.bx && cy == this.by;
        int size = this.snake.size() - (ateFood ? 0 : 1);
        for (int i = 0; i < size; i++) {
            int[] s = this.snake.get(i);
            if (s[0] == cx && s[1] == cy) {
                die();
                return;
            }
        }
        this.snake.add(0, new int[]{cx, cy});
        if (ateFood) {
            this.score++;
            this.apples++;
            beep(24, 60);
            if (placeFood()) {
                if (this.apples % TOP == 0 && !this.bonusOn) {
                    spawnBonus();
                }
            } else {
                die();
                return;
            }
        } else {
            this.snake.remove(this.snake.size() - 1);
            if (ateBonus) {
                this.score += bonusPoints(now);
                this.bonusOn = false;
                beep(25, 100);
            }
        }
        this.lastStep = now;
        invalidate();
        this.h.postDelayed(this.tickR, delay());
    }

    private void die() {
        this.h.removeCallbacks(this.tickR);
        this.state = OVER;
        this.rank = addScore(this.score);
        if (this.rank >= 0) {
            save();
        }
        beep(26, 250);
        invalidate();
    }

    private void beep(int tone, int ms) {
        if (this.sound) {
            try {
                if (this.tg == null) {
                    this.tg = new ToneGenerator(3, 70);
                }
                this.tg.startTone(tone, ms);
            } catch (Throwable th) {
                // ignore
            }
        }
    }

    public void pause() {
        this.h.removeCallbacks(this.tickR);
        if (this.state == PLAY) {
            this.state = MENU;
        }
        invalidate();
    }

    public boolean onBack() {
        if (this.state == MENU) {
            return false;
        }
        this.h.removeCallbacks(this.tickR);
        this.state = MENU;
        invalidate();
        return true;
    }

    // =====================================================================
    // Input
    // =====================================================================

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        int d = -1;
        switch (keyCode) {
            case 9:
            case 19:
                d = 0;
                break;
            case 11:
            case 21:
                d = 3;
                break;
            case 13:
            case 22:
                d = 1;
                break;
            case 15:
            case 20:
                d = 2;
                break;
            default:
                break;
        }
        boolean ok = keyCode == 23 || keyCode == 66 || keyCode == 82 || keyCode == 1 || keyCode == 12;
        if (d < 0 && !ok) {
            return super.onKeyDown(keyCode, event);
        }
        if (d >= 0) {
            dirKey(d);
        } else {
            okKey();
        }
        invalidate();
        return true;
    }

    private void dirKey(int d) {
        switch (this.state) {
            case MENU:
                if (d == 0) {
                    this.sel = ((this.sel + ITEMS.length) - 1) % ITEMS.length;
                } else if (d == 2) {
                    this.sel = (this.sel + 1) % ITEMS.length;
                }
                break;
            case PLAY:
                turn(d);
                break;
            case SUB:
                if (d == 0) {
                    this.subSel = ((this.subSel + this.subN) - 1) % this.subN;
                } else if (d == 2) {
                    this.subSel = (this.subSel + 1) % this.subN;
                }
                break;
            default:
                break;
        }
    }

    private void turn(int d) {
        int last = this.q.isEmpty() ? this.dir : this.q.get(this.q.size() - 1).intValue();
        if (d != last && d != (last + 2) % 4 && this.q.size() < 3) {
            this.q.add(Integer.valueOf(d));
            if (SystemClock.uptimeMillis() - this.lastStep >= delay() / 2) {
                this.h.removeCallbacks(this.tickR);
                tick();
            }
        }
    }

    private void okKey() {
        switch (this.state) {
            case MENU:
                activate();
                break;
            case SCORE:
            case OVER:
                this.state = MENU;
                break;
            case PLAY:
                this.h.removeCallbacks(this.tickR);
                this.state = MENU;
                break;
            case SUB:
                applySub();
                break;
            default:
                break;
        }
    }

    private void activate() {
        switch (this.sel) {
            case 0:
                startGame();
                break;
            case 1:
                openSub(0, SPEEDS, this.speed - 1);
                break;
            case 2:
                openSub(1, TYPES.length, this.type);
                break;
            case 3:
                this.state = SCORE;
                break;
            case 4:
                openSub(2, 2, this.sound ? 0 : 1);
                break;
            default:
                break;
        }
    }

    private void openSub(int kind, int n, int cur) {
        this.subKind = kind;
        this.subN = n;
        this.subSel = cur;
        this.state = SUB;
    }

    private String[] subItems() {
        if (this.subKind == 1) {
            return TYPES;
        }
        if (this.subKind == 2) {
            return ONOFF;
        }
        String[] arr = new String[SPEEDS];
        for (int i = 0; i < SPEEDS; i++) {
            arr[i] = String.valueOf(i + 1);
        }
        return arr;
    }

    private int subCurrent() {
        if (this.subKind == 0) {
            return this.speed - 1;
        }
        if (this.subKind == 1) {
            return this.type;
        }
        return this.sound ? 0 : 1;
    }

    private void applySub() {
        if (this.subKind == 0) {
            this.speed = this.subSel + 1;
        } else if (this.subKind == 1) {
            this.type = this.subSel;
        } else {
            this.sound = this.subSel == 0;
        }
        save();
        this.state = MENU;
        beep(24, 60);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int d = 2;
        switch (e.getAction()) {
            case MotionEvent.ACTION_DOWN:
                this.sx = e.getX();
                this.sy = e.getY();
                this.swiped = false;
                return true;
            case MotionEvent.ACTION_UP:
                if (this.swiped) {
                    return true;
                }
                tap(e.getX(), e.getY());
                return true;
            case MotionEvent.ACTION_MOVE:
                if (this.state != PLAY) {
                    return true;
                }
                float dx = e.getX() - this.sx;
                float dy = e.getY() - this.sy;
                if (Math.max(Math.abs(dx), Math.abs(dy)) < this.cell * 0.9f) {
                    return true;
                }
                if (Math.abs(dx) > Math.abs(dy)) {
                    d = dx > 0.0f ? 1 : 3;
                } else if (dy <= 0.0f) {
                    d = 0;
                }
                turn(d);
                this.sx = e.getX();
                this.sy = e.getY();
                this.swiped = true;
                invalidate();
                return true;
            default:
                return super.onTouchEvent(e);
        }
    }

    private void tap(float x, float y) {
        int w = getWidth();
        int hh = getHeight();
        if (this.state == PLAY || y <= hh * 0.88f) {
            if (this.state == MENU || this.state == SUB) {
                int len = this.state == MENU ? ITEMS.length : this.subN;
                int i = (int) ((y - this.listY0) / this.listIh);
                if (y >= this.listY0 && i >= 0 && i < len) {
                    if (this.state == MENU) {
                        this.sel = i;
                    } else {
                        this.subSel = i;
                    }
                    okKey();
                }
            } else if (this.state == SCORE || this.state == OVER) {
                okKey();
            }
        } else if (this.state == MENU || x < w * 0.65f) {
            okKey();
        } else {
            onBack();
        }
        invalidate();
    }

    // =====================================================================
    // Drawing helpers
    // =====================================================================

    private static int lerp(int a, int b, float t) {
        int aa = (a >>> 24) & 255, ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int ba = (b >>> 24) & 255, br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return ((int) (aa + (ba - aa) * t) << 24)
                | ((int) (ar + (br - ar) * t) << 16)
                | ((int) (ag + (bg - ag) * t) << 8)
                | (int) (ab + (bb - ab) * t);
    }

    private void txt(Canvas c, String s, float x, float y, float size, int color, Paint.Align a, boolean b) {
        this.p.setShader(null);
        this.p.setStyle(Paint.Style.FILL);
        this.p.setTypeface(b ? this.bold : this.reg);
        this.p.setTextSize(size);
        this.p.setColor(color);
        this.p.setTextAlign(a);
        c.drawText(s, x, y, this.p);
    }

    private void rr(Canvas c, float l, float t, float r, float b, float rad, int color) {
        this.rf.set(l, t, r, b);
        this.p.setShader(null);
        this.p.setStyle(Paint.Style.FILL);
        this.p.setColor(color);
        c.drawRoundRect(this.rf, rad, rad, this.p);
    }

    private void rrStroke(Canvas c, float l, float t, float r, float b, float rad, float sw, int color) {
        this.rf.set(l, t, r, b);
        this.p.setShader(null);
        this.p.setStyle(Paint.Style.STROKE);
        this.p.setStrokeWidth(sw);
        this.p.setColor(color);
        c.drawRoundRect(this.rf, rad, rad, this.p);
        this.p.setStyle(Paint.Style.FILL);
    }

    private void rrGrad(Canvas c, float l, float t, float r, float b, float rad, int c1, int c2) {
        this.rf.set(l, t, r, b);
        this.sh.setStyle(Paint.Style.FILL);
        this.sh.setShader(new LinearGradient(l, 0, r, 0, c1, c2, Shader.TileMode.CLAMP));
        c.drawRoundRect(this.rf, rad, rad, this.sh);
        this.sh.setShader(null);
    }

    private void circle(Canvas c, float x, float y, float r, int color) {
        this.p.setShader(null);
        this.p.setStyle(Paint.Style.FILL);
        this.p.setColor(color);
        c.drawCircle(x, y, r, this.p);
    }

    private void glow(Canvas c, float x, float y, float r, int color) {
        int clear = color & 0x00FFFFFF;
        this.sh.setStyle(Paint.Style.FILL);
        this.sh.setShader(new RadialGradient(x, y, r, color, clear, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r, this.sh);
        this.sh.setShader(null);
    }

    private void drawBg(Canvas c, int w, int hh) {
        if (this.bgShader == null) {
            c.drawColor(BG_TOP);
            return;
        }
        this.sh.setStyle(Paint.Style.FILL);
        this.sh.setShader(this.bgShader);
        c.drawRect(0, 0, w, hh, this.sh);
        this.sh.setShader(this.glow1);
        c.drawRect(0, 0, w, hh, this.sh);
        this.sh.setShader(this.glow2);
        c.drawRect(0, 0, w, hh, this.sh);
        this.sh.setShader(null);
    }

    private void geom(int n, int w, int hh) {
        this.listY0 = hh * 0.17f;
        this.listIh = Math.min(w * 0.17f, ((hh * 0.87f) - this.listY0) / n);
    }

    // =====================================================================
    // Drawing
    // =====================================================================

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int hh = getHeight();
        switch (this.state) {
            case MENU:
                drawList(canvas, w, hh, TITLE, ITEMS, this.sel, -1);
                soft(canvas, w, hh, T_SELECT, false);
                break;
            case SCORE:
                drawScores(canvas, w, hh);
                break;
            case SUB:
                int k = this.subKind == 0 ? 1 : this.subKind == 1 ? 2 : 4;
                drawList(canvas, w, hh, ITEMS[k], subItems(), this.subSel, subCurrent());
                soft(canvas, w, hh, T_SELECT, true);
                break;
            case PLAY:
            case OVER:
            default:
                drawGame(canvas, w, hh);
                if (this.state == OVER) {
                    drawOver(canvas, w, hh);
                }
                break;
        }
    }

    /** Bottom action bar: primary pill (matches tap area left of 65%) and optional back pill. */
    private void soft(Canvas c, int w, int hh, String label, boolean showBack) {
        float t = hh * 0.905f;
        float b = hh * 0.968f;
        float rad = (b - t) / 2f;
        float r = showBack ? w * 0.63f : w * 0.94f;
        rrGrad(c, w * 0.06f, t, r, b, rad, ACCENT, ACCENT2);
        txt(c, label, (w * 0.06f + r) / 2f, (t + b) / 2f + hh * 0.011f, hh * 0.031f, 0xFFFFFFFF, Paint.Align.CENTER, true);
        if (showBack) {
            rr(c, w * 0.69f, t, w * 0.94f, b, rad, 0x1FFFFFFF);
            rrStroke(c, w * 0.69f, t, w * 0.94f, b, rad, 1.5f, 0x33FFFFFF);
            txt(c, T_BACK, w * 0.815f, (t + b) / 2f + hh * 0.010f, hh * 0.027f, TEXT_SOFT, Paint.Align.CENTER, false);
        }
    }

    private void drawMiniSnake(Canvas c, int w, int hh) {
        int n = 7;
        float s = w * 0.05f;
        float gap = s * 0.2f;
        float total = n * s + (n - 1) * gap;
        float x0 = (w - total) / 2f;
        float cy = hh * 0.06f;
        for (int i = 0; i < n; i++) {
            float t = i / (float) (n - 1);
            float x = x0 + i * (s + gap);
            float y = cy + (float) Math.sin(i * 0.95d) * s * 0.55f;
            float rad = s * 0.32f;
            rr(c, x, y - s / 2f, x + s, y + s / 2f, rad, lerp(TEAL, MINT, t));
            if (i == n - 1) {
                circle(c, x + s * 0.68f, y - s * 0.12f, s * 0.12f, 0xFFFFFFFF);
                circle(c, x + s * 0.7f, y - s * 0.12f, s * 0.06f, 0xFF0A0F24);
            }
        }
    }

    private String hintFor(int i) {
        switch (i) {
            case 1:
                return String.valueOf(this.speed);
            case 2:
                return TYPES[this.type];
            case 3:
                return this.best[0] > 0 ? String.valueOf(this.best[0]) : null;
            case 4:
                return ONOFF[this.sound ? 0 : 1];
            default:
                return null;
        }
    }

    private void drawList(Canvas c, int w, int hh, String title, String[] items, int selected, int current) {
        drawBg(c, w, hh);
        drawMiniSnake(c, w, hh);
        txt(c, title, w * 0.5f, hh * 0.135f, w * 0.085f, 0xFFFFFFFF, Paint.Align.CENTER, true);
        geom(items.length, w, hh);
        float f = this.listIh;
        float l = w * 0.06f;
        float r = w * 0.94f;
        for (int i = 0; i < items.length; i++) {
            float top = this.listY0 + i * f + f * 0.08f;
            float bot = this.listY0 + (i + 1) * f - f * 0.08f;
            float rad = (bot - top) * 0.3f;
            boolean on = i == selected;
            if (on) {
                rrGrad(c, l, top, r, bot, rad, ACCENT, ACCENT2);
            } else {
                rr(c, l, top, r, bot, rad, 0x14FFFFFF);
                rrStroke(c, l, top, r, bot, rad, 1.2f, 0x1FFFFFFF);
            }
            float mid = (top + bot) / 2f;
            float size = f * 0.34f;
            txt(c, items[i], w * 0.9f, mid + size * 0.34f, size, on ? 0xFFFFFFFF : TEXT_SOFT, Paint.Align.RIGHT, on);
            if (current >= 0) {
                if (i == current) {
                    circle(c, w * 0.12f, mid, f * 0.16f, 0x33FFFFFF);
                    circle(c, w * 0.12f, mid, f * 0.09f, on ? 0xFFFFFFFF : MINT);
                }
            } else {
                String hint = hintFor(i);
                if (hint != null) {
                    txt(c, hint, w * 0.1f, mid + f * 0.09f, f * 0.26f, on ? 0xFFE6E9FF : TEXT_DIM, Paint.Align.LEFT, false);
                }
            }
        }
    }

    private void drawScores(Canvas c, int w, int hh) {
        drawBg(c, w, hh);
        drawMiniSnake(c, w, hh);
        txt(c, ITEMS[3], w * 0.5f, hh * 0.135f, w * 0.085f, 0xFFFFFFFF, Paint.Align.CENTER, true);
        geom(TOP, w, hh);
        float f = this.listIh;
        float l = w * 0.06f;
        float r = w * 0.94f;
        int[] medal = {GOLD, 0xFFC8D0E0, 0xFFD9904F};
        for (int i = 0; i < TOP; i++) {
            float top = this.listY0 + i * f + f * 0.08f;
            float bot = this.listY0 + (i + 1) * f - f * 0.08f;
            float rad = (bot - top) * 0.3f;
            float mid = (top + bot) / 2f;
            boolean champ = i == 0 && this.best[0] > 0;
            if (champ) {
                rrGrad(c, l, top, r, bot, rad, ACCENT, ACCENT2);
            } else {
                rr(c, l, top, r, bot, rad, 0x14FFFFFF);
                rrStroke(c, l, top, r, bot, rad, 1.2f, 0x1FFFFFFF);
            }
            float br = f * 0.27f;
            float bxx = r - f * 0.5f;
            boolean has = this.best[i] > 0;
            int medalCol = (has && i < 3) ? medal[i] : 0x26FFFFFF;
            circle(c, bxx, mid, br, medalCol);
            txt(c, String.valueOf(i + 1), bxx, mid + f * 0.14f, f * 0.36f,
                    (has && i < 3) ? 0xFF1A1040 : TEXT_SOFT, Paint.Align.CENTER, true);
            String sc = has ? String.valueOf(this.best[i]) : "-";
            txt(c, sc, l + w * 0.06f, mid + f * 0.15f, f * 0.42f, has ? 0xFFFFFFFF : TEXT_DIM, Paint.Align.LEFT, true);
        }
        soft(c, w, hh, T_OK, false);
    }

    private void drawHud(Canvas c, int w) {
        float pad = w * 0.05f;
        txt(c, "ניקוד", w - pad, this.hud * 0.36f, this.hud * 0.2f, TEXT_DIM, Paint.Align.RIGHT, false);
        txt(c, String.valueOf(this.score), w - pad, this.hud * 0.86f, this.hud * 0.46f, 0xFFFFFFFF, Paint.Align.RIGHT, true);
        txt(c, "שיא", pad, this.hud * 0.36f, this.hud * 0.2f, TEXT_DIM, Paint.Align.LEFT, false);
        txt(c, String.valueOf(Math.max(this.best[0], this.score)), pad, this.hud * 0.86f, this.hud * 0.46f, GOLD, Paint.Align.LEFT, true);
        txt(c, "רמה " + this.speed, w * 0.5f, this.hud * 0.62f, this.hud * 0.22f, TEXT_DIM, Paint.Align.CENTER, false);
    }

    private void drawGame(Canvas c, int w, int hh) {
        drawBg(c, w, hh);
        drawHud(c, w);

        float cl = this.cell;
        float fl = this.ox;
        float ft = this.oy;
        float fr = this.ox + cl * COLS;
        float fb = this.oy + cl * this.rows;
        long now = SystemClock.uptimeMillis();

        // field panel
        rr(c, fl, ft, fr, fb, cl * 0.2f, 0x4D050818);

        // subtle checkerboard
        this.p.setShader(null);
        this.p.setStyle(Paint.Style.FILL);
        this.p.setColor(0x0DFFFFFF);
        for (int i = 0; i < COLS; i++) {
            for (int j = 0; j < this.rows; j++) {
                if (((i + j) & 1) == 0) {
                    c.drawRect(fl + i * cl, ft + j * cl, fl + (i + 1) * cl, ft + (j + 1) * cl, this.p);
                }
            }
        }

        // grid lines
        this.p.setStyle(Paint.Style.STROKE);
        this.p.setStrokeWidth(Math.max(1f, cl * 0.025f));
        this.p.setColor(0x30FFFFFF);
        for (int i = 0; i <= COLS; i++) {
            float x = fl + i * cl;
            c.drawLine(x, ft, x, fb, this.p);
        }
        for (int j = 0; j <= this.rows; j++) {
            float y = ft + j * cl;
            c.drawLine(fl, y, fr, y, this.p);
        }
        this.p.setStyle(Paint.Style.FILL);

        // border: bright when walls are solid
        if (this.type == 0) {
            rrStroke(c, fl, ft, fr, fb, cl * 0.2f, Math.max(2f, cl * 0.08f), ACCENT2);
        } else {
            rrStroke(c, fl, ft, fr, fb, cl * 0.2f, Math.max(1.5f, cl * 0.04f), 0x55FFFFFF);
        }

        // food
        if (this.fx >= 0) {
            float cx = fl + this.fx * cl + cl / 2f;
            float cy = ft + this.fy * cl + cl / 2f;
            float pulse = 1f + 0.06f * (float) Math.sin(now / 220.0d);
            glow(c, cx, cy, cl * 0.85f, 0x66FFA62B);
            circle(c, cx, cy, cl * 0.30f * pulse, FOOD_COL);
            circle(c, cx - cl * 0.09f, cy - cl * 0.10f, cl * 0.08f, 0x99FFFFFF);
        }

        // red bonus dot with countdown ring
        if (this.bonusOn && now < this.bonusEnd) {
            float cx = fl + this.bx * cl + cl / 2f;
            float cy = ft + this.by * cl + cl / 2f;
            int sec = bonusSeconds(now);
            glow(c, cx, cy, cl * 1.0f, 0x77FF2D3B);
            circle(c, cx, cy, cl * 0.40f, BONUS_COL);
            float frac = (this.bonusEnd - now) / (float) BONUS_MS;
            float rad = cl * 0.46f;
            this.rf.set(cx - rad, cy - rad, cx + rad, cy + rad);
            this.p.setShader(null);
            this.p.setStyle(Paint.Style.STROKE);
            this.p.setStrokeWidth(Math.max(2f, cl * 0.07f));
            this.p.setColor(0xFFFFFFFF);
            c.drawArc(this.rf, -90f, 360f * Math.max(0f, Math.min(1f, frac)), false, this.p);
            this.p.setStyle(Paint.Style.FILL);
            txt(c, String.valueOf(sec), cx, cy + cl * 0.18f, cl * 0.5f, 0xFFFFFFFF, Paint.Align.CENTER, true);
            float ly = this.by == 0 ? cy + cl * 0.95f : cy - cl * 0.62f;
            txt(c, "+" + pointsForSecond(sec), cx, ly, cl * 0.36f, GOLD, Paint.Align.CENTER, true);
            postInvalidateDelayed(60);
        }

        // snake
        int n = this.snake.size();
        float body = cl * 0.07f;
        for (int i = n - 1; i >= 0; i--) {
            int[] s = this.snake.get(i);
            float t = n > 1 ? i / (float) (n - 1) : 0f;
            int col = lerp(MINT, TEAL, t);
            float inset = i == 0 ? cl * 0.02f : body;
            float l = fl + s[0] * cl + inset;
            float tp = ft + s[1] * cl + inset;
            float r = fl + (s[0] + 1) * cl - inset;
            float b = ft + (s[1] + 1) * cl - inset;
            if (i + 1 < n) {
                int[] nx = this.snake.get(i + 1);
                int ddx = nx[0] - s[0];
                int ddy = nx[1] - s[1];
                if (Math.abs(ddx) + Math.abs(ddy) == 1) {
                    float ccx = fl + s[0] * cl + cl / 2f;
                    float ccy = ft + s[1] * cl + cl / 2f;
                    float ncx = fl + nx[0] * cl + cl / 2f;
                    float ncy = ft + nx[1] * cl + cl / 2f;
                    float hb = cl / 2f - body;
                    float bl, bt, br, bb;
                    if (ddy == 0) {
                        bl = Math.min(ccx, ncx);
                        br = Math.max(ccx, ncx);
                        bt = ccy - hb;
                        bb = ccy + hb;
                    } else {
                        bl = ccx - hb;
                        br = ccx + hb;
                        bt = Math.min(ccy, ncy);
                        bb = Math.max(ccy, ncy);
                    }
                    this.p.setShader(null);
                    this.p.setStyle(Paint.Style.FILL);
                    this.p.setColor(lerp(MINT, TEAL, Math.min(1f, (i + 0.5f) / Math.max(1, n - 1))));
                    c.drawRect(bl, bt, br, bb, this.p);
                }
            }
            if (i == 0) {
                glow(c, (l + r) / 2f, (tp + b) / 2f, cl * 0.95f, 0x4434F5C5);
            }
            rr(c, l, tp, r, b, cl * 0.3f, col);
        }

        // eyes
        if (n > 0) {
            int[] hd = this.snake.get(0);
            float hx = fl + hd[0] * cl + cl / 2f;
            float hy = ft + hd[1] * cl + cl / 2f;
            float dfx = DX[this.dir];
            float dfy = DY[this.dir];
            float pxx = -dfy;
            float pyy = dfx;
            for (int sgn = -1; sgn <= 1; sgn += 2) {
                float ex = hx + dfx * cl * 0.14f + pxx * sgn * cl * 0.2f;
                float ey = hy + dfy * cl * 0.14f + pyy * sgn * cl * 0.2f;
                circle(c, ex, ey, cl * 0.13f, 0xFFFFFFFF);
                circle(c, ex + dfx * cl * 0.04f, ey + dfy * cl * 0.04f, cl * 0.07f, 0xFF0A0F24);
            }
        }
    }

    private void drawOver(Canvas c, int w, int hh) {
        this.p.setShader(null);
        this.p.setStyle(Paint.Style.FILL);
        this.p.setColor(0xCC050816);
        c.drawRect(0, 0, w, hh, this.p);

        float l = w * 0.1f;
        float r = w * 0.9f;
        float t = hh * 0.22f;
        float b = hh * 0.62f;
        float rad = w * 0.06f;
        rr(c, l, t, r, b, rad, 0xFF161C46);
        rrStroke(c, l, t, r, b, rad, 2f, 0x55FFFFFF);
        rrGrad(c, l + w * 0.2f, t - 3f, r - w * 0.2f, t + 3f, 3f, ACCENT, ACCENT2);

        txt(c, "המשחק נגמר", w * 0.5f, t + (b - t) * 0.2f, hh * 0.042f, 0xFFFFFFFF, Paint.Align.CENTER, true);
        txt(c, "ניקוד", w * 0.5f, t + (b - t) * 0.40f, hh * 0.024f, TEXT_DIM, Paint.Align.CENTER, false);
        txt(c, String.valueOf(this.score), w * 0.5f, t + (b - t) * 0.70f, hh * 0.095f, MINT, Paint.Align.CENTER, true);
        if (this.rank == 0) {
            txt(c, "שיא חדש!", w * 0.5f, t + (b - t) * 0.90f, hh * 0.032f, GOLD, Paint.Align.CENTER, true);
        } else if (this.rank > 0) {
            txt(c, "מקום " + (this.rank + 1) + " מתוך " + TOP, w * 0.5f, t + (b - t) * 0.90f, hh * 0.028f, TEXT_SOFT, Paint.Align.CENTER, false);
        }
        soft(c, w, hh, T_OK, true);
    }
}
