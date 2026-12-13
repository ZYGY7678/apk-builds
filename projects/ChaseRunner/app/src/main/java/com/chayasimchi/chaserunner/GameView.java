package com.chayasimchi.chaserunner;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * GameView - מנוע משחק בסגנון "Subway Surfers": מצלמה מאחורי הדמות,
 * רצים קדימה לתוך המסך על מסילת רכבת עם 3 נתיבים, והרודף עם הכובע
 * והחליפה רץ מאחור ומחקה כל תנועה (קפיצה, כפיפה, מעבר נתיב).
 * מכשולים: סלעים (קפיצה), מחסומים (כפיפה), רכבות (קפיצה), מכוניות (מעבר נתיב).
 */
public class GameView extends SurfaceView implements Runnable, SurfaceHolder.Callback {

    private Thread gameThread;
    private volatile boolean isRunning = false;
    private final SurfaceHolder holder;
    private final Random random = new Random();

    private int screenWidth;
    private int screenHeight;

    // --- גיאומטריית פרספקטיבה (מצלמה מאחורי הרץ) ---
    private float horizonY;      // קו האופק (רחוק)
    private float nearY;         // קו העמידה של השחקן (קרוב)
    private float centerX;
    private float laneOffsetFar; // מרחק בין נתיבים באופק (קטן - מתכנס)
    private float laneOffsetNear; // מרחק בין נתיבים קרוב (גדול)
    private static final float FAR_SCALE = 0.32f;
    private static final float NEAR_SCALE = 1.0f;

    // --- שחקן ---
    private int playerLane = 0;       // -1 שמאל, 0 מרכז, 1 ימין
    private float playerLaneFloat = 0f;
    private float playerY;            // גובה מסך (יורד כשקופצים)
    private float playerBaseY;
    private float playerVelocityY = 0f;
    private boolean playerJumping = false;
    private boolean playerDucking = false;
    private static final float LANE_LERP = 0.28f;

    // --- רודף (כובע + חליפה) - רץ מאחור, רחוק יותר מהמצלמה ---
    private static final float CHASER_T = 0.40f; // מרחק קבוע מאחור
    private boolean chaserDucking = false;

    // פיזיקה
    private static final float GRAVITY = 2.4f;
    private static final float JUMP_VELOCITY = -34f;

    // אנימציית ריצה
    private float runCycle = 0f;
    private static final float RUN_SPEED = 0.28f;

    // "מסילות" - קווי רוחב (ties) שזזים לעברנו
    private final float[] tieT = new float[]{1.0f, 0.8f, 0.6f, 0.4f, 0.2f, 0.0f};
    private static final float TIE_SPEED = 0.014f;

    // ניקוד / מרחק
    private long distance = 0;

    // --- מכשולים ---
    private enum ObstacleType { ROCK, BARRIER, TRAIN, CAR }

    private class Obstacle {
        ObstacleType type;
        int lane;
        float t; // 1 = רחוק (זה עתה הופיע), 0 = הגיע לשחקן
        boolean resolved;

        Obstacle(ObstacleType type, int lane) {
            this.type = type;
            this.lane = lane;
            this.t = 1.0f;
            this.resolved = false;
        }
    }

    private final List<Obstacle> obstacles = new ArrayList<>();
    private static final float OBSTACLE_T_SPEED = 0.013f;
    private static final float COLLISION_T = 0.06f;
    private int spawnTimer = 0;
    private int nextSpawnDelay = 70;

    private boolean gameOver = false;

    private final Paint paint = new Paint();

    public GameView(Context context) {
        super(context);
        holder = getHolder();
        holder.addCallback(this);
        setFocusable(true);
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        screenWidth = getWidth();
        screenHeight = getHeight();

        horizonY = screenHeight * 0.32f;
        nearY = screenHeight * 0.80f;
        centerX = screenWidth * 0.5f;
        laneOffsetFar = screenWidth * 0.03f;
        laneOffsetNear = screenWidth * 0.26f;

        resetGame();
        resume();
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
        screenWidth = width;
        screenHeight = height;
        horizonY = screenHeight * 0.32f;
        nearY = screenHeight * 0.80f;
        centerX = screenWidth * 0.5f;
        laneOffsetFar = screenWidth * 0.03f;
        laneOffsetNear = screenWidth * 0.26f;
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        pause();
    }

    public void resume() {
        if (!isRunning) {
            isRunning = true;
            gameThread = new Thread(this);
            gameThread.start();
        }
    }

    public void pause() {
        isRunning = false;
        if (gameThread != null) {
            try {
                gameThread.join();
            } catch (InterruptedException e) {
                // מתעלמים
            }
            gameThread = null;
        }
    }

    private void resetGame() {
        playerLane = 0;
        playerLaneFloat = 0f;
        playerBaseY = nearY;
        playerY = playerBaseY;
        playerJumping = false;
        playerDucking = false;
        playerVelocityY = 0f;
        chaserDucking = false;

        obstacles.clear();
        spawnTimer = 0;
        nextSpawnDelay = 70;

        distance = 0;
        gameOver = false;
    }

    public void jump() {
        if (gameOver) {
            resetGame();
            return;
        }
        if (!playerJumping && !playerDucking) {
            playerJumping = true;
            playerVelocityY = JUMP_VELOCITY;
        }
    }

    public void duck() {
        if (gameOver) {
            return;
        }
        if (!playerJumping) {
            playerDucking = true;
        }
    }

    public void standUp() {
        playerDucking = false;
    }

    public void moveLeft() {
        if (gameOver) {
            return;
        }
        if (playerLane > -1) {
            playerLane--;
        }
    }

    public void moveRight() {
        if (gameOver) {
            return;
        }
        if (playerLane < 1) {
            playerLane++;
        }
    }

    @Override
    public void run() {
        while (isRunning) {
            if (!holder.getSurface().isValid()) {
                continue;
            }
            update();

            Canvas canvas = holder.lockCanvas();
            if (canvas != null) {
                drawGame(canvas);
                holder.unlockCanvasAndPost(canvas);
            }

            try {
                Thread.sleep(16);
            } catch (InterruptedException e) {
                // מתעלמים
            }
        }
    }

    // --- פונקציות פרספקטיבה: הופכות "מרחק" (t) למיקום אמיתי על המסך ---
    private float perspectiveY(float t) {
        return horizonY + (nearY - horizonY) * (1f - t);
    }

    private float perspectiveX(float t, float lane) {
        float spread = laneOffsetFar + (laneOffsetNear - laneOffsetFar) * (1f - t);
        return centerX + lane * spread;
    }

    private float perspectiveScale(float t) {
        return FAR_SCALE + (NEAR_SCALE - FAR_SCALE) * (1f - t);
    }

    private void update() {
        if (gameOver) {
            return;
        }

        if (playerJumping) {
            playerY += playerVelocityY;
            playerVelocityY += GRAVITY;
            if (playerY >= playerBaseY) {
                playerY = playerBaseY;
                playerJumping = false;
                playerVelocityY = 0f;
            }
        }

        playerLaneFloat += (playerLane - playerLaneFloat) * LANE_LERP;
        chaserDucking = playerDucking;

        runCycle += RUN_SPEED;

        for (int i = 0; i < tieT.length; i++) {
            tieT[i] -= TIE_SPEED;
            if (tieT[i] < 0f) {
                tieT[i] += 1.0f;
            }
        }

        distance += 1;

        updateObstacles();
    }

    private void updateObstacles() {
        spawnTimer++;
        if (spawnTimer >= nextSpawnDelay) {
            spawnTimer = 0;
            nextSpawnDelay = 60 + random.nextInt(45);
            ObstacleType[] types = ObstacleType.values();
            ObstacleType type = types[random.nextInt(types.length)];
            int lane = random.nextInt(3) - 1; // -1, 0, 1
            obstacles.add(new Obstacle(type, lane));
        }

        for (int i = obstacles.size() - 1; i >= 0; i--) {
            Obstacle o = obstacles.get(i);
            o.t -= OBSTACLE_T_SPEED;

            if (!o.resolved && o.t <= COLLISION_T) {
                o.resolved = true;
                checkCollision(o);
            }

            if (o.t < -0.2f) {
                obstacles.remove(i);
            }
        }
    }

    private void checkCollision(Obstacle o) {
        if (o.lane != playerLane) {
            return; // הוא בנתיב אחר - לא נפגעים ממנו בכלל
        }

        boolean caught;
        switch (o.type) {
            case ROCK:
            case TRAIN:
                caught = !playerJumping;
                break;
            case BARRIER:
                caught = !playerDucking;
                break;
            case CAR:
                caught = true; // באותו נתיב עם מכונית = תמיד פגיעה, רק מעבר נתיב מציל
                break;
            default:
                caught = false;
        }

        if (caught) {
            gameOver = true;
        }
    }

    private void drawGame(Canvas canvas) {
        // שמיים
        paint.setShader(null);
        canvas.drawColor(Color.rgb(120, 180, 230));

        // אופק / רקע הרים רחוק
        paint.setColor(Color.rgb(150, 200, 160));
        canvas.drawRect(0, horizonY - 40, screenWidth, horizonY + 10, paint);

        drawTrack(canvas);

        // מכשולים - מציירים מהרחוק לקרוב כדי שהקרובים יכסו את הרחוקים
        for (int i = obstacles.size() - 1; i >= 0; i--) {
            drawObstacle(canvas, obstacles.get(i));
        }

        float legPhase = (float) Math.sin(runCycle);

        // הרודף (רחוק יותר, קטן יותר) מצויר לפני השחקן
        drawChaserFigure(canvas, legPhase);
        drawPlayerFigure(canvas, legPhase);

        // ניקוד
        paint.setColor(Color.BLACK);
        paint.setTextSize(48);
        paint.setTextAlign(Paint.Align.LEFT);
        canvas.drawText("מרחק: " + (distance / 10), 30, 80, paint);

        if (gameOver) {
            paint.setColor(Color.argb(170, 0, 0, 0));
            canvas.drawRect(0, 0, screenWidth, screenHeight, paint);

            paint.setColor(Color.WHITE);
            paint.setTextSize(74);
            paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("נתפסת!", screenWidth / 2f, screenHeight / 2f - 30, paint);

            paint.setTextSize(38);
            canvas.drawText("לחץ קפיצה כדי להתחיל מחדש", screenWidth / 2f, screenHeight / 2f + 40, paint);
            paint.setTextAlign(Paint.Align.LEFT);
        }
    }

    /** מצייר את מסילת הרכבת - 2 פסים מתכנסים לאופק + פסי רוחב (ties) */
    private void drawTrack(Canvas canvas) {
        // רצפת המסילה (רחבה)
        paint.setColor(Color.rgb(200, 180, 140));
        android.graphics.Path floor = new android.graphics.Path();
        floor.moveTo(perspectiveX(1f, -1.6f), perspectiveY(1f));
        floor.lineTo(perspectiveX(1f, 1.6f), perspectiveY(1f));
        floor.lineTo(perspectiveX(0f, 1.6f), perspectiveY(0f));
        floor.lineTo(perspectiveX(0f, -1.6f), perspectiveY(0f));
        floor.close();
        canvas.drawPath(floor, paint);

        // פסי עץ (ties) שזזים לעברנו
        paint.setColor(Color.rgb(120, 90, 60));
        for (float t : tieT) {
            float y = perspectiveY(t);
            float xLeft = perspectiveX(t, -1.5f);
            float xRight = perspectiveX(t, 1.5f);
            float thickness = 4 + 10 * (1f - t);
            paint.setStrokeWidth(thickness);
            canvas.drawLine(xLeft, y, xRight, y, paint);
        }

        // 2 פסי ברזל לכל נתיב (3 נתיבים = 4 פסים, נצייר פשוט: גבולות + אמצע)
        paint.setColor(Color.rgb(90, 90, 100));
        paint.setStrokeWidth(6);
        for (float lane : new float[]{-1.5f, -0.5f, 0.5f, 1.5f}) {
            canvas.drawLine(perspectiveX(1f, lane), perspectiveY(1f),
                    perspectiveX(0f, lane), perspectiveY(0f), paint);
        }
    }

    private void drawObstacle(Canvas canvas, Obstacle o) {
        float t = Math.max(o.t, 0f);
        float x = perspectiveX(t, o.lane);
        float y = perspectiveY(t);
        float s = perspectiveScale(t);

        switch (o.type) {
            case ROCK: {
                paint.setColor(Color.rgb(120, 110, 100));
                RectF r = new RectF(x - 40 * s, y - 70 * s, x + 40 * s, y);
                canvas.drawRoundRect(r, 10 * s, 10 * s, paint);
                break;
            }
            case BARRIER: {
                paint.setColor(Color.rgb(220, 60, 50));
                canvas.drawRect(x - 55 * s, y - 170 * s, x + 55 * s, y - 120 * s, paint);
                paint.setColor(Color.rgb(90, 90, 90));
                canvas.drawRect(x - 8 * s, y - 120 * s, x + 8 * s, y, paint);
                break;
            }
            case TRAIN: {
                paint.setColor(Color.rgb(60, 90, 160));
                RectF body = new RectF(x - 90 * s, y - 220 * s, x + 90 * s, y);
                canvas.drawRoundRect(body, 14 * s, 14 * s, paint);
                paint.setColor(Color.rgb(180, 220, 255));
                canvas.drawRect(x - 60 * s, y - 175 * s, x - 10 * s, y - 120 * s, paint);
                canvas.drawRect(x + 10 * s, y - 175 * s, x + 60 * s, y - 120 * s, paint);
                break;
            }
            case CAR: {
                paint.setColor(Color.rgb(210, 40, 40));
                RectF body = new RectF(x - 65 * s, y - 90 * s, x + 65 * s, y - 15 * s);
                canvas.drawRoundRect(body, 16 * s, 16 * s, paint);
                paint.setColor(Color.rgb(180, 220, 255));
                canvas.drawRect(x - 35 * s, y - 125 * s, x + 35 * s, y - 90 * s, paint);
                paint.setColor(Color.rgb(20, 20, 20));
                canvas.drawCircle(x - 40 * s, y - 12 * s, 14 * s, paint);
                canvas.drawCircle(x + 40 * s, y - 12 * s, 14 * s, paint);
                break;
            }
        }
    }

    /** מצייר דמות אנושית מהגב - ראש עם שיער, כתפיים, גוף, ידיים ורגליים */
    private void drawHumanFromBehind(Canvas canvas, float x, float y, float scale, float legPhase,
                                      boolean ducking, int shirtColor, int hairColor, boolean wearsHat, boolean wearsSuit) {
        float s = scale;
        float headR = 24 * s;
        float neckH = 8 * s;
        float shoulderW = ducking ? 56 * s : 46 * s;
        float torsoH = ducking ? 46 * s : 78 * s;
        float hipY = y;
        float shoulderY = hipY - torsoH;
        float headCenterY = shoulderY - neckH - headR;

        // רגליים
        paint.setColor(Color.rgb(60, 60, 70));
        paint.setStrokeWidth(14 * s);
        paint.setStrokeCap(Paint.Cap.ROUND);
        canvas.drawLine(x - 12 * s, hipY, x - 12 * s + legPhase * 20 * s, hipY + 46 * s, paint);
        canvas.drawLine(x + 12 * s, hipY, x + 12 * s - legPhase * 20 * s, hipY + 46 * s, paint);

        // נעליים
        paint.setColor(Color.rgb(30, 30, 30));
        paint.setStrokeCap(Paint.Cap.BUTT);
        canvas.drawCircle(x - 12 * s + legPhase * 20 * s, hipY + 46 * s, 7 * s, paint);
        canvas.drawCircle(x + 12 * s - legPhase * 20 * s, hipY + 46 * s, 7 * s, paint);

        // גוף (חולצה/מעיל) - נראה רחב יותר בכתפיים, מצטמצם למותן
        paint.setColor(shirtColor);
        android.graphics.Path torso = new android.graphics.Path();
        torso.moveTo(x - shoulderW / 2, shoulderY);
        torso.lineTo(x + shoulderW / 2, shoulderY);
        torso.lineTo(x + shoulderW / 2 - 8 * s, hipY);
        torso.lineTo(x - shoulderW / 2 + 8 * s, hipY);
        torso.close();
        canvas.drawPath(torso, paint);

        // ידיים - מתנדנדות הפוך מהרגליים
        paint.setStrokeWidth(11 * s);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(shirtColor);
        canvas.drawLine(x - shoulderW / 2, shoulderY + 10 * s,
                x - shoulderW / 2 - 10 * s - legPhase * 16 * s, shoulderY + 55 * s, paint);
        canvas.drawLine(x + shoulderW / 2, shoulderY + 10 * s,
                x + shoulderW / 2 + 10 * s + legPhase * 16 * s, shoulderY + 55 * s, paint);

        // צוואר
        paint.setStrokeCap(Paint.Cap.BUTT);
        paint.setColor(Color.rgb(235, 190, 150));
        canvas.drawRect(x - 8 * s, shoulderY - neckH, x + 8 * s, shoulderY + 4 * s, paint);

        // ראש (מהגב - רואים בעיקר שיער)
        paint.setColor(Color.rgb(235, 190, 150));
        canvas.drawCircle(x, headCenterY, headR, paint);
        paint.setColor(hairColor);
        canvas.drawArc(x - headR, headCenterY - headR, x + headR, headCenterY + headR * 0.5f, 180, 180, true, paint);

        if (wearsHat) {
            paint.setColor(Color.rgb(25, 25, 30));
            RectF brim = new RectF(x - headR - 10 * s, headCenterY - headR * 0.55f, x + headR + 10 * s, headCenterY - headR * 0.25f);
            canvas.drawRoundRect(brim, 4 * s, 4 * s, paint);
            RectF top = new RectF(x - headR + 4 * s, headCenterY - headR - 20 * s, x + headR - 4 * s, headCenterY - headR * 0.4f);
            canvas.drawRoundRect(top, 4 * s, 4 * s, paint);
        }

        if (wearsSuit) {
            // עניבה/פס גב חליפה
            paint.setColor(Color.rgb(30, 30, 35));
            canvas.drawRect(x - 3 * s, shoulderY + 6 * s, x + 3 * s, hipY - 10 * s, paint);
        }
    }

    private void drawPlayerFigure(Canvas canvas, float legPhase) {
        float x = perspectiveX(0f, playerLaneFloat);
        float jumpOffset = playerBaseY - playerY;
        float y = perspectiveY(0f) - jumpOffset;
        drawHumanFromBehind(canvas, x, y, NEAR_SCALE, legPhase, playerDucking,
                Color.rgb(40, 110, 220), Color.rgb(70, 45, 30), false, false);
    }

    private void drawChaserFigure(Canvas canvas, float legPhase) {
        float x = perspectiveX(CHASER_T, playerLaneFloat);
        float baseY = perspectiveY(CHASER_T);
        float scale = perspectiveScale(CHASER_T);
        float jumpOffset = (playerBaseY - playerY) * scale;
        float y = baseY - jumpOffset;
        drawHumanFromBehind(canvas, x, y, scale, -legPhase, chaserDucking,
                Color.rgb(35, 35, 40), Color.rgb(20, 20, 20), true, true);
    }
}