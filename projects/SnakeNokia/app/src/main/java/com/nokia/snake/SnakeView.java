package com.nokia.snake;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Handler;
import android.util.AttributeSet;
import android.view.KeyEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Queue;
import java.util.Random;

public class SnakeView extends View {

    // Game states
    private static final int STATE_IDLE = 0;
    private static final int STATE_RUNNING = 1;
    private static final int STATE_PAUSED = 2;
    private static final int STATE_GAMEOVER = 3;

    // Directions
    private static final int DIR_UP = 0;
    private static final int DIR_DOWN = 1;
    private static final int DIR_LEFT = 2;
    private static final int DIR_RIGHT = 3;

    // Speed bonus: max extra points per food if eaten within this many ticks
    private static final int SPEED_BONUS_TICKS = 20;
    // Bonus food duration in ms
    private static final long BONUS_FOOD_DURATION_MS = 5000;
    // Show bonus food every N regular foods eaten
    private static final int BONUS_FOOD_EVERY = 5;

    private int gameState = STATE_IDLE;

    private List<int[]> snake = new ArrayList<>();
    private int[] food = new int[2];
    private int direction = DIR_RIGHT;
    private Queue<Integer> inputQueue = new LinkedList<>();

    private int cellSize;
    private int cols;
    private int rows;

    private int score = 0;
    private int bestScore = 0;

    // Speed-based scoring
    private int ticksSinceLastFood = 0;
    // Count of regular foods eaten (to trigger bonus food)
    private int foodEatenCount = 0;

    // Bonus (red) food
    private boolean bonusFoodActive = false;
    private int[] bonusFood = new int[2];
    private long bonusFoodStartTime = 0;
    private int bonusFoodPoints = 5; // fixed 5 points for bonus food

    // Flash effect for score popup
    private int lastPointsGained = 0;
    private long lastPointsTime = 0;
    private static final long POINTS_POPUP_DURATION = 800;

    private Handler handler = new Handler();
    private int tickMs = 180;

    private Paint paintSnake, paintFood, paintBonusFood, paintGrid, paintBorder, paintText, paintBg;
    private Paint paintScoreBox, paintPopup;

    private SoundManager soundManager;
    private GameOverListener gameOverListener;

    private Random random = new Random();

    public interface GameOverListener {
        void onGameOver(int score);
    }

    public SnakeView(Context context) {
        super(context);
        init();
    }

    public SnakeView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        soundManager = new SoundManager(getContext());
        tickMs = GameSettings.getTickMs(getContext());

        paintBg = new Paint();
        paintBg.setColor(0xFF000000);

        paintGrid = new Paint();
        paintGrid.setColor(0xFF1A1A1A);
        paintGrid.setStrokeWidth(1f);

        paintBorder = new Paint();
        paintBorder.setColor(0xFF00FF00);
        paintBorder.setStyle(Paint.Style.STROKE);
        paintBorder.setStrokeWidth(3f);

        paintSnake = new Paint();
        paintSnake.setColor(0xFF00FF00);

        paintFood = new Paint();
        paintFood.setColor(0xFFFF6600); // orange normal food

        paintBonusFood = new Paint();
        paintBonusFood.setColor(0xFFFF0000); // red bonus food

        paintText = new Paint();
        paintText.setColor(0xFF00FF00);
        paintText.setTypeface(Typeface.MONOSPACE);
        paintText.setAntiAlias(true);

        paintScoreBox = new Paint();
        paintScoreBox.setColor(0xDD001800);

        paintPopup = new Paint();
        paintPopup.setAntiAlias(true);
        paintPopup.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));

        setFocusable(true);
        setFocusableInTouchMode(true);
    }

    public void setGameOverListener(GameOverListener listener) {
        this.gameOverListener = listener;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        setupGrid(w, h);
    }

    private void setupGrid(int w, int h) {
        cellSize = GameSettings.getCellSize(getContext(), w, h);
        if (cellSize < 10) cellSize = 10;
        cols = w / cellSize;
        rows = h / cellSize;
    }

    private void startGame() {
        snake.clear();
        inputQueue.clear();
        score = 0;
        direction = DIR_RIGHT;
        ticksSinceLastFood = 0;
        foodEatenCount = 0;
        bonusFoodActive = false;

        int startX = cols / 4;
        int startY = rows / 2;
        snake.add(new int[]{startX + 2, startY});
        snake.add(new int[]{startX + 1, startY});
        snake.add(new int[]{startX, startY});

        placeFood();
        gameState = STATE_RUNNING;
        scheduleNext();
        invalidate();
    }

    private void placeFood() {
        boolean valid;
        do {
            valid = true;
            food[0] = random.nextInt(cols);
            food[1] = random.nextInt(rows);
            for (int[] seg : snake) {
                if (seg[0] == food[0] && seg[1] == food[1]) {
                    valid = false;
                    break;
                }
            }
        } while (!valid);
    }

    private void placeBonusFood() {
        boolean valid;
        do {
            valid = true;
            bonusFood[0] = random.nextInt(cols);
            bonusFood[1] = random.nextInt(rows);
            // Not on snake
            for (int[] seg : snake) {
                if (seg[0] == bonusFood[0] && seg[1] == bonusFood[1]) {
                    valid = false;
                    break;
                }
            }
            // Not on regular food
            if (bonusFood[0] == food[0] && bonusFood[1] == food[1]) valid = false;
        } while (!valid);
        bonusFoodActive = true;
        bonusFoodStartTime = System.currentTimeMillis();
    }

    private void scheduleNext() {
        handler.removeCallbacksAndMessages(null);
        if (gameState == STATE_RUNNING) {
            handler.postDelayed(tickRunnable, tickMs);
        }
    }

    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            if (gameState == STATE_RUNNING) {
                tick();
                scheduleNext();
            }
        }
    };

    private void tick() {
        // Process next queued direction
        if (!inputQueue.isEmpty()) {
            int nextDir = inputQueue.poll();
            if (!isOpposite(nextDir, direction)) {
                direction = nextDir;
            }
        }

        ticksSinceLastFood++;

        // Check bonus food expiry
        if (bonusFoodActive) {
            long elapsed = System.currentTimeMillis() - bonusFoodStartTime;
            if (elapsed >= BONUS_FOOD_DURATION_MS) {
                bonusFoodActive = false;
            }
        }

        // Calculate new head
        int[] head = snake.get(0);
        int newX = head[0];
        int newY = head[1];

        switch (direction) {
            case DIR_UP:    newY--; break;
            case DIR_DOWN:  newY++; break;
            case DIR_LEFT:  newX--; break;
            case DIR_RIGHT: newX++; break;
        }

        // Wrap around
        newX = (newX + cols) % cols;
        newY = (newY + rows) % rows;

        // Check self collision
        for (int i = 0; i < snake.size() - 1; i++) {
            if (snake.get(i)[0] == newX && snake.get(i)[1] == newY) {
                endGame();
                return;
            }
        }

        // Move snake
        snake.add(0, new int[]{newX, newY});

        // Check regular food
        if (newX == food[0] && newY == food[1]) {
            int points = calcSpeedPoints();
            score += points;
            lastPointsGained = points;
            lastPointsTime = System.currentTimeMillis();
            ticksSinceLastFood = 0;
            foodEatenCount++;
            soundManager.playEat();
            placeFood();

            // Every BONUS_FOOD_EVERY foods, spawn bonus food
            if (foodEatenCount % BONUS_FOOD_EVERY == 0 && !bonusFoodActive) {
                placeBonusFood();
            }
        }
        // Check bonus food
        else if (bonusFoodActive && newX == bonusFood[0] && newY == bonusFood[1]) {
            long elapsed = System.currentTimeMillis() - bonusFoodStartTime;
            long secondsElapsed = elapsed / 1000;
            // 1st second → 5pts, 2nd → 4pts, ..., 5th → 1pt
            int bonusPoints = Math.max(1, 5 - (int) secondsElapsed);
            score += bonusPoints;
            lastPointsGained = bonusPoints;
            lastPointsTime = System.currentTimeMillis();
            bonusFoodActive = false;
            soundManager.playEat();
        } else {
            snake.remove(snake.size() - 1);
        }

        invalidate();
    }

    /**
     * Returns 1–5 points depending on how fast the food was eaten.
     * Eaten in 1-4 ticks → 5 pts, ..., 17+ ticks → 1 pt
     */
    private int calcSpeedPoints() {
        if (ticksSinceLastFood <= 4)  return 5;
        if (ticksSinceLastFood <= 7)  return 4;
        if (ticksSinceLastFood <= 11) return 3;
        if (ticksSinceLastFood <= 16) return 2;
        return 1;
    }

    private void endGame() {
        gameState = STATE_GAMEOVER;
        handler.removeCallbacksAndMessages(null);
        soundManager.playGameOver();
        if (score > bestScore) bestScore = score;
        invalidate();
        if (gameOverListener != null) {
            gameOverListener.onGameOver(score);
        }
    }

    private boolean isOpposite(int a, int b) {
        return (a == DIR_UP && b == DIR_DOWN)
                || (a == DIR_DOWN && b == DIR_UP)
                || (a == DIR_LEFT && b == DIR_RIGHT)
                || (a == DIR_RIGHT && b == DIR_LEFT);
    }

    private void queueDirection(int newDir) {
        if (gameState != STATE_RUNNING) return;
        int lastDir = direction;
        if (!inputQueue.isEmpty()) {
            Integer[] arr = inputQueue.toArray(new Integer[0]);
            lastDir = arr[arr.length - 1];
        }
        if (!isOpposite(newDir, lastDir) && newDir != lastDir) {
            if (inputQueue.size() < 3) {
                inputQueue.add(newDir);
            }
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_UP:
                if (gameState == STATE_IDLE || gameState == STATE_GAMEOVER) startGame();
                else if (gameState == STATE_PAUSED) resumeGame();
                else queueDirection(DIR_UP);
                return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (gameState == STATE_IDLE || gameState == STATE_GAMEOVER) startGame();
                else if (gameState == STATE_PAUSED) resumeGame();
                else queueDirection(DIR_DOWN);
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
                if (gameState == STATE_IDLE || gameState == STATE_GAMEOVER) startGame();
                else if (gameState == STATE_PAUSED) resumeGame();
                else queueDirection(DIR_LEFT);
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (gameState == STATE_IDLE || gameState == STATE_GAMEOVER) startGame();
                else if (gameState == STATE_PAUSED) resumeGame();
                else queueDirection(DIR_RIGHT);
                return true;
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_SPACE:
                handleStartPause();
                return true;
            case KeyEvent.KEYCODE_MENU:
            case KeyEvent.KEYCODE_BACK:
                return false;
        }
        return super.onKeyDown(keyCode, event);
    }

    private void handleStartPause() {
        if (gameState == STATE_IDLE || gameState == STATE_GAMEOVER) startGame();
        else if (gameState == STATE_RUNNING) pauseGame();
        else if (gameState == STATE_PAUSED) resumeGame();
    }

    private void pauseGame() {
        gameState = STATE_PAUSED;
        handler.removeCallbacksAndMessages(null);
        invalidate();
    }

    private void resumeGame() {
        gameState = STATE_RUNNING;
        scheduleNext();
        invalidate();
    }

    public void onResume() {
        if (gameState == STATE_RUNNING) scheduleNext();
    }

    public void onPause() {
        if (gameState == STATE_RUNNING) pauseGame();
        handler.removeCallbacksAndMessages(null);
    }

    public void cleanup() {
        handler.removeCallbacksAndMessages(null);
        soundManager.release();
    }

    // ─── Drawing ────────────────────────────────────────────────────────────────

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();

        canvas.drawRect(0, 0, w, h, paintBg);

        if (cols == 0 || rows == 0) return;

        int gridW = cols * cellSize;
        int gridH = rows * cellSize;
        int offsetX = (w - gridW) / 2;
        int offsetY = (h - gridH) / 2;

        // Grid lines
        for (int c = 0; c <= cols; c++) {
            float x = offsetX + c * cellSize;
            canvas.drawLine(x, offsetY, x, offsetY + gridH, paintGrid);
        }
        for (int r = 0; r <= rows; r++) {
            float y = offsetY + r * cellSize;
            canvas.drawLine(offsetX, y, offsetX + gridW, y, paintGrid);
        }

        // Border
        canvas.drawRect(offsetX, offsetY, offsetX + gridW, offsetY + gridH, paintBorder);

        // ── Score box ──
        float textSize = Math.max(14f, cellSize * 0.9f);
        paintText.setTextSize(textSize);
        float scoreBoxH = textSize + 12;
        canvas.drawRect(offsetX, offsetY - scoreBoxH - 4, offsetX + gridW, offsetY - 4, paintScoreBox);
        // Next bonus food in N foods
        int nextBonus = BONUS_FOOD_EVERY - (foodEatenCount % BONUS_FOOD_EVERY);
        if (bonusFoodActive) nextBonus = 0;
        String scoreStr = " ניקוד: " + score + "   שיא: " + bestScore;
        String bonusStr = bonusFoodActive ? " 🔴 בונוס!" : " בונוס עוד: " + nextBonus;
        paintText.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(scoreStr, offsetX + 4, offsetY - 8, paintText);
        Paint paintOrange = new Paint(paintText);
        paintOrange.setColor(bonusFoodActive ? 0xFFFF3333 : 0xFFFFAA00);
        paintOrange.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(bonusStr, offsetX + gridW - 4, offsetY - 8, paintOrange);

        if (gameState == STATE_IDLE) {
            drawCenteredText(canvas, "לחץ התחל", offsetX, offsetY, gridW, gridH, textSize * 1.5f);
            return;
        }

        int padding = 2;

        // Draw snake
        for (int[] seg : snake) {
            int sx = offsetX + seg[0] * cellSize + padding;
            int sy = offsetY + seg[1] * cellSize + padding;
            canvas.drawRect(sx, sy, sx + cellSize - padding * 2, sy + cellSize - padding * 2, paintSnake);
        }

        // Draw regular food (orange)
        int fx = offsetX + food[0] * cellSize + padding;
        int fy = offsetY + food[1] * cellSize + padding;
        canvas.drawRect(fx, fy, fx + cellSize - padding * 2, fy + cellSize - padding * 2, paintFood);

        // Draw bonus food (red, blinking last second)
        if (bonusFoodActive) {
            long elapsed = System.currentTimeMillis() - bonusFoodStartTime;
            boolean show = true;
            // Blink in last 1500ms
            if (elapsed > BONUS_FOOD_DURATION_MS - 1500) {
                show = ((elapsed / 200) % 2 == 0);
            }
            if (show) {
                int bx = offsetX + bonusFood[0] * cellSize + padding;
                int by = offsetY + bonusFood[1] * cellSize + padding;
                canvas.drawRect(bx, by, bx + cellSize - padding * 2, by + cellSize - padding * 2, paintBonusFood);
                // Draw live points countdown on bonus food
                long secondsGone = elapsed / 1000;
                int currentPoints = Math.max(1, 5 - (int) secondsGone);
                Paint pLabel = new Paint();
                pLabel.setColor(0xFFFFFFFF);
                pLabel.setTextSize(cellSize * 0.55f);
                pLabel.setTextAlign(Paint.Align.CENTER);
                pLabel.setTypeface(Typeface.DEFAULT_BOLD);
                pLabel.setAntiAlias(true);
                canvas.drawText("" + currentPoints, bx + (cellSize - padding * 2) / 2f, by + (cellSize - padding * 2) * 0.75f, pLabel);
            }
            invalidate(); // keep animating blink
        }

        // ── Points popup ──
        long now = System.currentTimeMillis();
        if (now - lastPointsTime < POINTS_POPUP_DURATION && lastPointsGained > 0) {
            float alpha = 1f - (float)(now - lastPointsTime) / POINTS_POPUP_DURATION;
            int headX = offsetX + snake.get(0)[0] * cellSize;
            int headY = offsetY + snake.get(0)[1] * cellSize;
            float popupY = headY - (1f - alpha) * cellSize * 2;
            paintPopup.setTextSize(textSize * 1.4f);
            paintPopup.setTextAlign(Paint.Align.CENTER);
            paintPopup.setColor((int)(alpha * 255) << 24 | 0x00FFFF00); // yellow fading
            canvas.drawText("+" + lastPointsGained, headX + cellSize / 2f, popupY, paintPopup);
            invalidate();
        }

        if (gameState == STATE_PAUSED) {
            drawCenteredText(canvas, "מושהה", offsetX, offsetY, gridW, gridH, textSize * 1.5f);
        } else if (gameState == STATE_GAMEOVER) {
            drawCenteredText(canvas, "המשחק נגמר  " + score + " נק׳", offsetX, offsetY, gridW, gridH, textSize * 1.5f);
        }
    }

    private void drawCenteredText(Canvas canvas, String text, int ox, int oy, int gw, int gh, float size) {
        Paint p = new Paint(paintText);
        p.setTextSize(size);
        p.setTextAlign(Paint.Align.CENTER);
        float cx = ox + gw / 2f;
        float cy = oy + gh / 2f;
        Paint bg = new Paint();
        bg.setColor(0xCC000000);
        float tw = p.measureText(text);
        canvas.drawRect(cx - tw / 2 - 10, cy - size - 4, cx + tw / 2 + 10, cy + 8, bg);
        canvas.drawText(text, cx, cy, p);
    }
}