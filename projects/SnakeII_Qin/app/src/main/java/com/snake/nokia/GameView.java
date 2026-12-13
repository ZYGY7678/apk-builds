package com.snake.nokia;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Handler;
import android.view.KeyEvent;
import android.view.View;

import java.util.Random;

/**
 * Snake II as on the Nokia 3310. The rules (board 20x9, speeds, scoring, the
 * bonus creature's counter) follow the 3310's firmware as documented by the
 * Nokia DCT3 reverse-engineering project. Everything is drawn on an 84x48
 * "LCD" and scaled up.
 */
public class GameView extends View {

    // ---- Board and screen --------------------------------------------------
    static final int W = 20, H = 9;
    static final int LW = 84, LH = 48;
    static final int RING = 400;

    // ---- Rules taken from the 3310 firmware --------------------------------
    /** Tick period in ms for levels 1..9. */
    static final int[] SPEEDS = {660, 480, 380, 300, 230, 180, 140, 110, 90};
    /** A bonus creature comes when the counter reaches this; it also lasts this many steps. */
    static final int CREATURE_AT = 20;
    /** Each food adds this to the counter while no creature is out. */
    static final int COUNTER_STEP = 4;
    /** Snake start cell by maze (0 = no maze, 1..5). */
    static final int[][] START = {{4, 4}, {4, 4}, {0, 4}, {0, 5}, {4, 7}, {4, 4}};

    static final int LEFT = 0, UP = 1, RIGHT = 2, DOWN = 3;
    static final int[] DX = {-1, 0, 1, 0};
    static final int[] DY = {0, -1, 0, 1};

    /**
     * Wall runs {x1, y1, x2, y2}. Maze 1 is the border (as in the firmware).
     * Mazes 2..5 follow the firmware's written description only; their exact
     * coordinates were not published, so these are close approximations.
     */
    static final int[][][] MAZES = {
            {},
            {{0, 0, 19, 0}, {0, 8, 19, 8}, {0, 0, 0, 8}, {19, 0, 19, 8}},
            {{0, 0, 3, 0}, {0, 0, 0, 2}, {16, 0, 19, 0}, {19, 0, 19, 2},
                    {0, 8, 3, 8}, {0, 6, 0, 8}, {16, 8, 19, 8}, {19, 6, 19, 8},
                    {7, 2, 12, 2}, {7, 6, 12, 6}},
            {{3, 2, 8, 2}, {16, 1, 16, 4}, {11, 6, 16, 6}, {3, 6, 3, 8}},
            {{0, 0, 19, 0}, {0, 8, 19, 8}, {0, 0, 0, 2}, {0, 6, 0, 8},
                    {19, 0, 19, 2}, {19, 6, 19, 8}, {7, 2, 7, 5}, {12, 3, 12, 6}},
            {{1, 2, 8, 2}, {11, 2, 18, 2}, {1, 6, 8, 6}, {11, 6, 18, 6},
                    {8, 3, 8, 3}, {11, 5, 11, 5}}
    };

    // ---- Screens -----------------------------------------------------------
    static final int S_MENU = 0, S_LEVEL = 1, S_MAZES = 2, S_TOP = 3, S_HELP = 4, S_GAME = 5, S_OVER = 6;
    static final int I_CONT = 0, I_NEW = 1, I_LEVEL = 2, I_MAZES = 3, I_TOP = 4, I_SOUND = 5, I_HELP = 6;

    static final int INK = 0xFF1D2A04;
    static final int LCD_BG = 0xFF9FB515;
    static final int OUTER = 0xFF869A12;

    static final String[][] HELP = {
            {"Steer: 2 4 6 8", "or arrows.", "* turns left,", "# turns right.", "OK = menu"},
            {"Every 5 foods", "a bonus bug", "appears for", "20 steps.", "Eat it fast!"},
            {"Food = Level", "points. Bug =", "5xLevel+5+2x", "steps left.", "Walls kill."}
    };

    static final String[] DIGITS = {
            "XXXX.XX.XX.XXXX", ".X.XX..X..X.XXX", "XXX..XXXXX..XXX", "XXX..XXXX..XXXX",
            "X.XX.XXXX..X..X", "XXXX..XXX..XXXX", "XXXX..XXXX.XXXX", "XXX..X..X..X..X",
            "XXXX.XXXXX.XXXX", "XXXX.XXXX..XXXX"
    };

    static final String[][] CREATURES = {
            {"X.X..X.X", ".XXXXXX.", "XXXXXXXX", ".X....X."},
            {"..XXXX..", ".XXXXXX.", "X.XXXX.X", "X......X"},
            {"XX....XX", "XXX..XXX", ".XXXXXX.", "..X..X.."},
            {".X....X.", "XXXXXXXX", ".XX..XX.", "X..XX..X"},
            {"X......X", ".XXXXXX.", "XXXXXXXX", "X.X..X.X"},
            {"..X..X..", ".XXXXXX.", "XXXXXXXX", "XX.XX.XX"}
    };

    // ---- Plumbing ----------------------------------------------------------
    private final Handler handler = new Handler();
    private final Random rnd = new Random();
    private final SharedPreferences prefs;
    private final Bitmap bmp = Bitmap.createBitmap(LW, LH, Bitmap.Config.ARGB_8888);
    private final int[] pix = new int[LW * LH];
    private final byte[] lcd = new byte[LW * LH];
    private final Paint bmpPaint = new Paint();
    private final Paint textPaint = new Paint();
    private final Paint fillPaint = new Paint();

    // ---- Settings ----------------------------------------------------------
    private int prefLevel = 1;
    private int prefMaze = 0;
    private int topScore = 0;
    private boolean sound = true;

    // ---- UI state ----------------------------------------------------------
    private int screen = S_MENU;
    private int menuSel = 0;
    private int mazeSel = 0;
    private int helpPage = 0;
    private boolean newTop = false;

    // ---- Game state --------------------------------------------------------
    private boolean active = false;   // a game exists (running or suspended)
    private boolean running = false;  // the tick is armed
    private int level = 1;
    private int mazeIdx = 0;
    private int period = 660;
    private long score = 0;
    private final boolean[][] occ = new boolean[W][H];
    private final int[] rx = new int[RING];
    private final int[] ry = new int[RING];
    private final boolean[] fat = new boolean[RING];
    private int tail = 0, head = 0, len = 0;
    private int hx = 0, hy = 0;
    private int dir = RIGHT, pending = RIGHT;
    private boolean grow = false, swallow = false;
    private int crash = 0;            // 0 none, 1 blocked (grace tick), 2 dead
    private int foodX = -1, foodY = -1;
    private int counter = 0;
    private boolean creatureOut = false;
    private int crX = -1, crY = -1, crKind = 0;
    private boolean hidden = false;
    private int blinkCount = 0;

    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            if (screen == S_GAME && running) {
                tick();
            }
        }
    };

    private final Runnable blinkRunnable = new Runnable() {
        @Override
        public void run() {
            hidden = !hidden;
            blinkCount++;
            invalidate();
            if (blinkCount >= 10) {
                hidden = false;
                endGame();
            } else {
                handler.postDelayed(this, 250);
            }
        }
    };

    public GameView(Context context) {
        super(context);
        setFocusable(true);
        bmpPaint.setFilterBitmap(false);
        bmpPaint.setAntiAlias(false);
        bmpPaint.setDither(false);
        textPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        textPaint.setAntiAlias(true);
        fillPaint.setAntiAlias(false);
        prefs = context.getSharedPreferences("snake2", Context.MODE_PRIVATE);
        prefLevel = clamp(prefs.getInt("level", 1), 1, 9);
        prefMaze = clamp(prefs.getInt("maze", 0), 0, 5);
        topScore = prefs.getInt("top", 0);
        sound = prefs.getBoolean("sound", true);
    }

    private static int clamp(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    private void save() {
        prefs.edit().putInt("level", prefLevel).putInt("maze", prefMaze)
                .putInt("top", topScore).putBoolean("sound", sound).apply();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        handler.removeCallbacks(tickRunnable);
        handler.removeCallbacks(blinkRunnable);
    }

    // =======================================================================
    // Keys
    // =======================================================================

    private static char mapKey(int kc) {
        if (kc >= KeyEvent.KEYCODE_0 && kc <= KeyEvent.KEYCODE_9) {
            return (char) ('0' + (kc - KeyEvent.KEYCODE_0));
        }
        switch (kc) {
            case KeyEvent.KEYCODE_STAR:
                return '*';
            case KeyEvent.KEYCODE_POUND:
                return '#';
            case KeyEvent.KEYCODE_DPAD_UP:
                return 'U';
            case KeyEvent.KEYCODE_DPAD_DOWN:
                return 'D';
            case KeyEvent.KEYCODE_DPAD_LEFT:
                return 'L';
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                return 'R';
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
                return 'O';
            case KeyEvent.KEYCODE_BACK:
            case KeyEvent.KEYCODE_DEL:
                return 'B';
            default:
                return 0;
        }
    }

    /** Returns true when the key was used. False lets the activity close on Back. */
    public boolean handleKey(int keyCode, KeyEvent event) {
        char k = mapKey(keyCode);
        if (k == 0) {
            return false;
        }
        boolean repeat = event != null && event.getRepeatCount() > 0;
        switch (screen) {
            case S_GAME:
                if (!repeat || (k != 'O' && k != 'B')) {
                    gameKey(k);
                }
                return true;
            case S_MENU:
                if (k == 'B') {
                    return false;
                }
                menuKey(k);
                break;
            case S_LEVEL:
                levelKey(k);
                break;
            case S_MAZES:
                mazeKey(k);
                break;
            case S_TOP:
            case S_OVER:
                screen = S_MENU;
                break;
            case S_HELP:
                helpKey(k);
                break;
            default:
                break;
        }
        invalidate();
        return true;
    }

    private boolean vertical() {
        return dir == UP || dir == DOWN;
    }

    private void gameKey(char k) {
        if (k == 'O' || k == 'B') {
            pauseToMenu();
            return;
        }
        if (crash == 2) {
            return;
        }
        switch (k) {
            case '2':
            case 'U':
                if (dir != DOWN) pending = UP;
                break;
            case '8':
            case 'D':
                if (dir != UP) pending = DOWN;
                break;
            case '4':
            case 'L':
                if (dir != RIGHT) pending = LEFT;
                break;
            case '6':
            case 'R':
                if (dir != LEFT) pending = RIGHT;
                break;
            case '1':
                pending = vertical() ? LEFT : UP;
                break;
            case '3':
                pending = vertical() ? RIGHT : UP;
                break;
            case '7':
                pending = vertical() ? LEFT : DOWN;
                break;
            case '9':
                pending = vertical() ? RIGHT : DOWN;
                break;
            case '#':
                pending = (dir + 1) % 4;
                break;
            case '*':
                pending = (dir + 3) % 4;
                break;
            default:
                break;
        }
    }

    private int[] menuIds() {
        if (active) {
            return new int[]{I_CONT, I_NEW, I_LEVEL, I_MAZES, I_TOP, I_SOUND, I_HELP};
        }
        return new int[]{I_NEW, I_LEVEL, I_MAZES, I_TOP, I_SOUND, I_HELP};
    }

    private String menuLabel(int id) {
        switch (id) {
            case I_CONT:
                return "Continue";
            case I_NEW:
                return "New game";
            case I_LEVEL:
                return "Level";
            case I_MAZES:
                return "Mazes";
            case I_TOP:
                return "Top score";
            case I_SOUND:
                return sound ? "Sounds: On" : "Sounds: Off";
            default:
                return "Instructions";
        }
    }

    private void menuKey(char k) {
        int[] ids = menuIds();
        if (menuSel >= ids.length) {
            menuSel = 0;
        }
        if (k == '2' || k == 'U') {
            menuSel = (menuSel + ids.length - 1) % ids.length;
        } else if (k == '8' || k == 'D') {
            menuSel = (menuSel + 1) % ids.length;
        } else if (k == 'O') {
            selectMenu(ids[menuSel]);
        }
    }

    private void selectMenu(int id) {
        switch (id) {
            case I_CONT:
                continueGame();
                break;
            case I_NEW:
                newGame();
                break;
            case I_LEVEL:
                screen = S_LEVEL;
                break;
            case I_MAZES:
                mazeSel = prefMaze;
                screen = S_MAZES;
                break;
            case I_TOP:
                screen = S_TOP;
                break;
            case I_SOUND:
                sound = !sound;
                save();
                break;
            default:
                helpPage = 0;
                screen = S_HELP;
                break;
        }
    }

    private void levelKey(char k) {
        if (k == 'U' || k == 'R' || k == '2' || k == '6') {
            prefLevel = clamp(prefLevel + 1, 1, 9);
        } else if (k == 'D' || k == 'L' || k == '8' || k == '4') {
            prefLevel = clamp(prefLevel - 1, 1, 9);
        } else if (k == 'O' || k == 'B') {
            save();
            screen = S_MENU;
        }
    }

    private void mazeKey(char k) {
        if (k == 'U' || k == '2') {
            mazeSel = (mazeSel + 5) % 6;
        } else if (k == 'D' || k == '8') {
            mazeSel = (mazeSel + 1) % 6;
        } else if (k == 'O') {
            prefMaze = mazeSel;
            save();
            screen = S_MENU;
        } else if (k == 'B') {
            screen = S_MENU;
        }
    }

    private void helpKey(char k) {
        if (k == 'B') {
            screen = S_MENU;
        } else if (k == 'O' || k == 'D' || k == '8' || k == 'R' || k == '6') {
            helpPage++;
            if (helpPage >= HELP.length) {
                screen = S_MENU;
            }
        } else if ((k == 'U' || k == '2' || k == 'L' || k == '4') && helpPage > 0) {
            helpPage--;
        }
    }

    // =======================================================================
    // Game flow
    // =======================================================================

    private void newGame() {
        handler.removeCallbacks(tickRunnable);
        handler.removeCallbacks(blinkRunnable);
        level = prefLevel;
        mazeIdx = prefMaze;
        period = SPEEDS[level - 1];
        score = 0;
        newTop = false;
        hidden = false;
        crash = 0;
        grow = false;
        swallow = false;
        counter = 0;
        creatureOut = false;
        crX = -1;
        crY = -1;
        for (int x = 0; x < W; x++) {
            for (int y = 0; y < H; y++) {
                occ[x][y] = false;
            }
        }
        int[][] walls = MAZES[mazeIdx];
        for (int i = 0; i < walls.length; i++) {
            for (int x = walls[i][0]; x <= walls[i][2]; x++) {
                for (int y = walls[i][1]; y <= walls[i][3]; y++) {
                    occ[x][y] = true;
                }
            }
        }
        int sx = START[mazeIdx][0];
        int sy = START[mazeIdx][1];
        tail = 0;
        head = 6;
        len = 7;
        for (int i = 0; i < 7; i++) {
            rx[i] = sx + 1 + i;
            ry[i] = sy;
            fat[i] = false;
            occ[rx[i]][ry[i]] = true;
        }
        hx = rx[6];
        hy = ry[6];
        dir = RIGHT;
        pending = RIGHT;
        foodX = -1;
        foodY = -1;
        placeFood();
        active = true;
        running = true;
        screen = S_GAME;
        schedule(period);
        invalidate();
    }

    private void continueGame() {
        screen = S_GAME;
        running = true;
        schedule(crash == 1 ? 100 : period);
    }

    private void pauseToMenu() {
        running = false;
        handler.removeCallbacks(tickRunnable);
        menuSel = 0;
        screen = S_MENU;
        invalidate();
    }

    /** Called by the activity when it goes to the background. */
    public void onAppPause() {
        if (screen == S_GAME && crash != 2) {
            pauseToMenu();
        }
    }

    private void schedule(int ms) {
        handler.removeCallbacks(tickRunnable);
        handler.postDelayed(tickRunnable, ms);
    }

    private boolean blocked() {
        int nx = (hx + DX[dir] + W) % W;
        int ny = (hy + DY[dir] + H) % H;
        if (nx == rx[tail] && ny == ry[tail]) {
            return grow; // the tail moves away unless the snake is growing
        }
        return occ[nx][ny];
    }

    private void tailRemove() {
        occ[rx[tail]][ry[tail]] = false;
        tail = (tail + 1) % RING;
        len--;
    }

    private void headStep() {
        if (swallow) {
            fat[head] = true; // the neck after a meal is drawn fat
            swallow = false;
        }
        hx = (hx + DX[dir] + W) % W;
        hy = (hy + DY[dir] + H) % H;
        head = (head + 1) % RING;
        rx[head] = hx;
        ry[head] = hy;
        fat[head] = false;
        occ[hx][hy] = true;
        len++;
    }

    private void tick() {
        dir = pending;
        if (blocked()) {
            if (crash == 0) {
                // The snake stands still for one short tick in which a turn can save it.
                crash = 1;
                schedule(100);
                invalidate();
                return;
            }
            die();
            return;
        }
        boolean recovered = crash != 0;
        crash = 0;
        if (!grow) {
            tailRemove();
        }
        headStep();

        boolean eaten = false;
        if (creatureOut) {
            if (onCreature(hx, hy)) {
                eaten = true;
            } else if (counter > 0 && crX >= 0) {
                counter--;
                if (counter == 0) {
                    clearCreature();
                    creatureOut = false;
                }
            }
        }
        boolean food = (hx == foodX && hy == foodY);
        grow = food;

        if (food || eaten) {
            if (eaten) {
                score += counter * 2 + level * 5 + 5;
                clearCreature();
                counter = 0;
                creatureOut = false;
            } else {
                score += level;
                placeFood();
                if (!creatureOut) {
                    counter += COUNTER_STEP;
                }
                if (counter >= CREATURE_AT && crX < 0) {
                    if (spawnCreature()) {
                        creatureOut = true;
                    } else {
                        counter = 0;
                    }
                }
            }
            swallow = true;
            playEat();
        }
        invalidate();
        schedule(period);
    }

    private void die() {
        crash = 2;
        running = false;
        handler.removeCallbacks(tickRunnable);
        playDeath();
        blinkCount = 0;
        hidden = false;
        handler.postDelayed(blinkRunnable, 250);
        invalidate();
    }

    private void endGame() {
        active = false;
        running = false;
        if (score > topScore) {
            topScore = (int) score;
            newTop = true;
            save();
        }
        screen = S_OVER;
        invalidate();
    }

    // ---- Food and the bonus creature --------------------------------------

    private boolean clearOfCreature(int x, int y) {
        if (crX < 0) {
            return true;
        }
        return !(x == crX || x == crX + 1 || y == crY);
    }

    private void placeFood() {
        for (int tries = 0; tries < 100; tries++) {
            int x = rnd.nextInt(W);
            int y = rnd.nextInt(H);
            if (!occ[x][y] && clearOfCreature(x, y)) {
                foodX = x;
                foodY = y;
                return;
            }
        }
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                if (!occ[x][y]) {
                    foodX = x;
                    foodY = y;
                    return;
                }
            }
        }
        foodX = -1;
        foodY = -1;
    }

    private boolean spawnCreature() {
        for (int tries = 0; tries < 100; tries++) {
            int x = rnd.nextInt(W - 1);
            int y = rnd.nextInt(H);
            if (!occ[x][y] && !occ[x + 1][y]
                    && x != foodX && x + 1 != foodX && y != foodY) {
                crX = x;
                crY = y;
                crKind = rnd.nextInt(6);
                return true;
            }
        }
        return false;
    }

    private void clearCreature() {
        crX = -1;
        crY = -1;
    }

    private boolean onCreature(int x, int y) {
        return crX >= 0 && y == crY && (x == crX || x == crX + 1);
    }

    // =======================================================================
    // Sound
    // =======================================================================

    private void playEat() {
        tone(new int[]{2637}, new int[]{30}, new int[]{0});
    }

    private void playDeath() {
        tone(new int[]{440, 440, 440}, new int[]{60, 60, 60}, new int[]{30, 30, 0});
    }

    private void tone(int[] freq, int[] ms, int[] gap) {
        if (!sound) {
            return;
        }
        try {
            final int rate = 22050;
            int total = 0;
            for (int i = 0; i < freq.length; i++) {
                total += (ms[i] + gap[i]) * rate / 1000;
            }
            short[] data = new short[total];
            int pos = 0;
            for (int i = 0; i < freq.length; i++) {
                int n = ms[i] * rate / 1000;
                int half = Math.max(1, rate / (freq[i] * 2));
                for (int j = 0; j < n; j++) {
                    data[pos + j] = (short) (((j / half) % 2 == 0) ? 9000 : -9000);
                }
                pos += n + gap[i] * rate / 1000;
            }
            final AudioTrack track = new AudioTrack(AudioManager.STREAM_MUSIC, rate,
                    AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT,
                    total * 2, AudioTrack.MODE_STATIC);
            track.write(data, 0, total);
            track.play();
            handler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    try {
                        track.release();
                    } catch (Throwable ignored) {
                    }
                }
            }, total * 1000L / rate + 150);
        } catch (Throwable ignored) {
            // sound is optional
        }
    }

    // =======================================================================
    // LCD drawing (84x48, one byte per pixel)
    // =======================================================================

    private void set(int x, int y) {
        if (x >= 0 && x < LW && y >= 0 && y < LH) {
            lcd[y * LW + x] = 1;
        }
    }

    private void clr(int x, int y) {
        if (x >= 0 && x < LW && y >= 0 && y < LH) {
            lcd[y * LW + x] = 0;
        }
    }

    private void rect(int x, int y, int w, int h) {
        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
                set(x + i, y + j);
            }
        }
    }

    private void digit(int x, int y, int d) {
        String g = DIGITS[d];
        for (int r = 0; r < 5; r++) {
            for (int c = 0; c < 3; c++) {
                if (g.charAt(r * 3 + c) == 'X') {
                    set(x + c, y + r);
                }
            }
        }
    }

    private void composeGame() {
        // frame
        rect(0, 8, 83, 1);
        rect(0, 8, 1, 39);
        rect(83, 8, 1, 40);
        rect(0, 47, 83, 1);
        // walls: 2-pixel lines through the cell centres
        int[][] walls = MAZES[mazeIdx];
        for (int i = 0; i < walls.length; i++) {
            int x1 = walls[i][0], y1 = walls[i][1], x2 = walls[i][2], y2 = walls[i][3];
            if (y1 == y2) {
                rect(3 + 4 * x1, 11 + 4 * y1, 4 * (x2 - x1) + 2, 2);
            } else {
                rect(3 + 4 * x1, 11 + 4 * y1, 2, 4 * (y2 - y1) + 2);
            }
        }
        // HUD: score as four digits, a line, and the bonus countdown
        int s = (int) (score % 10000);
        digit(0, 0, (s / 1000) % 10);
        digit(4, 0, (s / 100) % 10);
        digit(8, 0, (s / 10) % 10);
        digit(12, 0, s % 10);
        rect(0, 6, LW, 1);
        if (creatureOut && crX >= 0) {
            drawCreature(66, 1, crKind);
            digit(75, 0, (counter / 10) % 10);
            digit(79, 0, counter % 10);
        }
        // food: 3x3 diamond
        if (foodX >= 0) {
            int fx = 2 + 4 * foodX, fy = 10 + 4 * foodY;
            set(fx + 1, fy);
            set(fx, fy + 1);
            set(fx + 1, fy + 1);
            set(fx + 2, fy + 1);
            set(fx + 1, fy + 2);
        }
        // bonus creature on the board
        if (creatureOut && crX >= 0) {
            drawCreature(2 + 4 * crX, 10 + 4 * crY, crKind);
        }
        // snake
        if (!hidden) {
            drawSnake();
        }
    }

    private void drawCreature(int px, int py, int kind) {
        String[] g = CREATURES[kind];
        for (int r = 0; r < 4; r++) {
            for (int c = 0; c < 8; c++) {
                if (g[r].charAt(c) == 'X') {
                    set(px + c, py + r);
                }
            }
        }
    }

    private void drawSnake() {
        for (int k = 0; k < len; k++) {
            int i = (tail + k) % RING;
            int px = 2 + 4 * rx[i], py = 10 + 4 * ry[i];
            boolean isHead = (k == len - 1);
            rect(px, py, 3, 3);
            if (isHead) {
                int ax = (hx + DX[dir] + W) % W, ay = (hy + DY[dir] + H) % H;
                boolean open = (ax == foodX && ay == foodY) || onCreature(ax, ay);
                if (open) {
                    // open mouth: a notch at the front
                    if (dir == LEFT) clr(px, py + 1);
                    else if (dir == RIGHT) clr(px + 2, py + 1);
                    else if (dir == UP) clr(px + 1, py);
                    else clr(px + 1, py + 2);
                }
            } else if (!fat[i]) {
                clr(px + 1, py + 1); // hollow body, like the net pattern
            }
            if (k < len - 1) {
                int j = (i + 1) % RING;
                int dx = rx[j] - rx[i], dy = ry[j] - ry[i];
                if (dy == 0 && (dx == 1 || dx == -1)) {
                    set(2 + 4 * Math.min(rx[i], rx[j]) + 3, py + 1);
                } else if (dx == 0 && (dy == 1 || dy == -1)) {
                    set(px + 1, 10 + 4 * Math.min(ry[i], ry[j]) + 3);
                }
            }
        }
    }

    private void composeLevel() {
        for (int i = 0; i < 9; i++) {
            int x = 5 + 8 * i;
            int top = 29 - 2 * i;
            int h = 35 - top;
            if (i < prefLevel) {
                rect(x, top, 4, h);
            } else {
                rect(x, top, 4, 1);
                rect(x, top + h - 1, 4, 1);
                rect(x, top, 1, h);
                rect(x + 3, top, 1, h);
            }
        }
    }

    // =======================================================================
    // Android drawing
    // =======================================================================

    private void drawList(Canvas c, float left, float top, float s, String[] rows, int sel) {
        int n = rows.length;
        int first = Math.max(0, Math.min(sel - 2, n - 5));
        for (int i = 0; i < 5 && first + i < n; i++) {
            float y = top + i * 9 * s;
            boolean on = (first + i == sel);
            if (on) {
                fillPaint.setColor(INK);
                c.drawRect(left, y, left + LW * s, y + 9 * s, fillPaint);
            }
            textPaint.setColor(on ? LCD_BG : INK);
            c.drawText(rows[first + i], left + 3 * s, y + 7.5f * s, textPaint);
        }
    }

    private void drawLines(Canvas c, float left, float top, float s, String[] lines) {
        textPaint.setColor(INK);
        for (int i = 0; i < lines.length && i < 5; i++) {
            c.drawText(lines[i], left + 3 * s, top + (i * 9 + 7.5f) * s, textPaint);
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        c.drawColor(OUTER);
        float s = Math.min(getWidth() / (float) LW, getHeight() / (float) LH);
        float left = (getWidth() - LW * s) / 2f;
        float top = (getHeight() - LH * s) / 2f;
        RectF dst = new RectF(left, top, left + LW * s, top + LH * s);
        fillPaint.setColor(LCD_BG);
        c.drawRect(dst, fillPaint);
        textPaint.setTextSize(8f * s);

        java.util.Arrays.fill(lcd, (byte) 0);
        boolean useLcd = false;

        switch (screen) {
            case S_GAME:
                composeGame();
                useLcd = true;
                break;
            case S_LEVEL:
                composeLevel();
                useLcd = true;
                break;
            default:
                break;
        }

        if (useLcd) {
            for (int i = 0; i < pix.length; i++) {
                pix[i] = lcd[i] != 0 ? INK : 0;
            }
            bmp.setPixels(pix, 0, LW, 0, 0, LW, LH);
            c.drawBitmap(bmp, null, dst, bmpPaint);
        }

        switch (screen) {
            case S_MENU: {
                int[] ids = menuIds();
                String[] rows = new String[ids.length];
                for (int i = 0; i < ids.length; i++) {
                    rows[i] = menuLabel(ids[i]);
                }
                drawList(c, left, top, s, rows, Math.min(menuSel, rows.length - 1));
                break;
            }
            case S_LEVEL:
                textPaint.setColor(INK);
                c.drawText("Level: " + prefLevel, left + 3 * s, top + 7.5f * s, textPaint);
                break;
            case S_MAZES:
                drawList(c, left, top, s, new String[]{"No maze", "Maze 1", "Maze 2",
                        "Maze 3", "Maze 4", "Maze 5"}, mazeSel);
                break;
            case S_TOP:
                drawLines(c, left, top, s, new String[]{"Top score", "", String.valueOf(topScore)});
                break;
            case S_HELP:
                drawLines(c, left, top, s, HELP[Math.min(helpPage, HELP.length - 1)]);
                break;
            case S_OVER:
                drawLines(c, left, top, s, new String[]{"Game over", "Score: " + score,
                        newTop ? "New top score!" : "Top: " + topScore});
                break;
            default:
                break;
        }
    }
}
