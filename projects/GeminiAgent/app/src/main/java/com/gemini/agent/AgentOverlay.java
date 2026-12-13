package com.gemini.agent;

import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Small floating card at the side of the screen that says what the agent is doing right now
 * ("found Chrome, opening it"). Tap the card to collapse it to a dot; the red square stops the agent.
 * It moves to the other side of the screen by itself when the agent needs to tap where it sits.
 */
public class AgentOverlay {

    private static final Handler main = new Handler(Looper.getMainLooper());

    private static volatile LinearLayout card;
    private static WindowManager wm;
    private static WindowManager.LayoutParams lp;
    private static TextView textV, stepV;
    private static View dot, body, stopBtn;
    private static boolean collapsed = false;
    private static boolean onRight = true;
    private static Context app;
    private static int screenW, screenH;
    /** left, top, right, bottom of the card in screen pixels (read from the agent thread). */
    private static volatile int[] bounds = new int[]{0, 0, 0, 0};

    public static void show(final Context ctx) {
        final Context c = ctx.getApplicationContext();
        main.post(new Runnable() {
            @Override
            public void run() { doShow(c); }
        });
    }

    private static void doShow(Context c) {
        if (card != null) return;
        if (!KeyPool.prefs(c).getBoolean("overlay", true)) return;
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(c)) {
            AgentLog.add("ℹ אין הרשאת ״הצגה מעל אפליקציות״ – החלונית הצפה לא תוצג");
            return;
        }
        app = c;
        wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE);
        DisplayMetrics dm = c.getResources().getDisplayMetrics();
        screenW = dm.widthPixels;
        screenH = dm.heightPixels;
        collapsed = false;
        onRight = true;

        final LinearLayout cd = new LinearLayout(c);
        cd.setOrientation(LinearLayout.HORIZONTAL);
        cd.setGravity(Gravity.CENTER_VERTICAL);
        cd.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        cd.setBackground(Ui.stroke(c, 0xF2141922, 0x55FFFFFF, 18));
        cd.setPadding(Ui.dp(c, 12), Ui.dp(c, 10), Ui.dp(c, 10), Ui.dp(c, 10));

        dot = Ui.dot(c, Ui.BLUE, 10);
        cd.addView(dot);
        Ui.pulse(dot);

        LinearLayout bd = new LinearLayout(c);
        bd.setOrientation(LinearLayout.VERTICAL);
        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.HORIZONTAL);
        TextView title = Ui.text(c, "✦ הסוכן עובד", 11, Ui.TEXT2, true);
        stepV = Ui.text(c, "", 11, Ui.TEXT2, false);
        stepV.setPadding(Ui.dp(c, 6), 0, 0, 0);
        head.addView(title);
        head.addView(stepV);
        textV = Ui.text(c, "מתחיל…", 13, Ui.TEXT, false);
        textV.setMaxLines(3);
        textV.setEllipsize(TextUtils.TruncateAt.END);
        textV.setMaxWidth(Ui.dp(c, 150));
        textV.setPadding(0, Ui.dp(c, 3), 0, 0);
        textV.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        bd.addView(head);
        bd.addView(textV);
        body = bd;
        cd.addView(bd, Ui.lp(c, LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT, 10, 0, 0, 0));

        TextView stop = Ui.text(c, "■", 12, Ui.RED, true);
        stop.setGravity(Gravity.CENTER);
        stop.setBackground(Ui.shape(c, 0x33EB5757, 20));
        stop.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    app.startService(new Intent(app, AgentService.class).setAction(AgentService.ACTION_STOP));
                } catch (Throwable ignored) { }
            }
        });
        stopBtn = stop;
        cd.addView(stop, Ui.lp(c, Ui.dp(c, 28), Ui.dp(c, 28), 10, 0, 0, 0));

        cd.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { setCollapsed(!collapsed); }
        });
        cd.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or2, int ob) {
                updateBounds();
            }
        });

        lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.RIGHT;
        lp.x = Ui.dp(c, 6);
        lp.y = (int) (screenH * 0.30f);

        try {
            wm.addView(cd, lp);
            card = cd;
        } catch (Throwable t) {
            card = null;
            AgentLog.add("⚠ לא ניתן להציג חלונית צפה: " + t.getMessage());
        }
    }

    private static void setCollapsed(boolean c) {
        if (card == null) return;
        collapsed = c;
        int vis = c ? View.GONE : View.VISIBLE;
        body.setVisibility(vis);
        stopBtn.setVisibility(vis);
        int p = Ui.dp(app, c ? 12 : 10);
        card.setPadding(Ui.dp(app, 12), p, c ? Ui.dp(app, 12) : Ui.dp(app, 10), p);
    }

    private static void updateBounds() {
        LinearLayout cd = card;
        if (cd == null || lp == null) return;
        int w = cd.getWidth(), h = cd.getHeight();
        int left = onRight ? screenW - w - lp.x : lp.x;
        bounds = new int[]{left, lp.y, left + w, lp.y + h};
    }

    public static void update(final int step, final String text) {
        main.post(new Runnable() {
            @Override
            public void run() {
                if (card == null) return;
                if (text != null && !text.equals(textV.getText().toString())) {
                    textV.setAlpha(0f);
                    textV.setText(text);
                    textV.animate().alpha(1f).setDuration(200).start();
                }
                if (step > 0) stepV.setText("· צעד " + step);
            }
        });
    }

    public static void hide() {
        main.post(new Runnable() {
            @Override
            public void run() {
                LinearLayout cd = card;
                if (cd != null) {
                    try {
                        if (dot != null) dot.clearAnimation();
                        wm.removeView(cd);
                    } catch (Throwable ignored) { }
                }
                card = null;
                bounds = new int[]{0, 0, 0, 0};
            }
        });
    }

    /** Hides the card while a screenshot is taken so the model does not see it. */
    public static void setHiddenForShot(final boolean hidden) {
        main.post(new Runnable() {
            @Override
            public void run() {
                LinearLayout cd = card;
                if (cd != null) cd.setVisibility(hidden ? View.INVISIBLE : View.VISIBLE);
            }
        });
    }

    public static boolean isShown() { return card != null; }

    /**
     * Called from the agent thread before a tap/swipe at (x,y). If the card sits there it jumps to the other
     * side of the screen. Returns true if it moved (the caller should give it a moment to settle).
     */
    public static boolean dodge(final float x, final float y) {
        final int[] b = bounds;
        if (card == null || b[2] <= b[0]) return false;
        int m = Ui.dp(app, 12);
        if (x < b[0] - m || x > b[2] + m || y < b[1] - m || y > b[3] + m) return false;
        main.post(new Runnable() {
            @Override
            public void run() { flip(x, y); }
        });
        return true;
    }

    private static void flip(float x, float y) {
        LinearLayout cd = card;
        if (cd == null) return;
        onRight = !onRight;
        lp.gravity = Gravity.TOP | (onRight ? Gravity.RIGHT : Gravity.LEFT);
        int m = Ui.dp(app, 12);
        int w = cd.getWidth(), h = cd.getHeight();
        int left = onRight ? screenW - w - lp.x : lp.x;
        if (x >= left - m && x <= left + w + m && y >= lp.y - m && y <= lp.y + h + m) {
            lp.y = lp.y < screenH / 2 ? (int) (screenH * 0.62f) : (int) (screenH * 0.18f);
        }
        try { wm.updateViewLayout(cd, lp); } catch (Throwable ignored) { }
        updateBounds();
    }
}
