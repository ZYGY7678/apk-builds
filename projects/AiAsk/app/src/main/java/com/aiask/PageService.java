package com.aiask;

import android.accessibilityservice.AccessibilityService;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;

public class PageService extends AccessibilityService implements ChatUi.Listener {
    public static volatile PageService instance;
    public static volatile String lastText = "";
    public static volatile String lastPkg = "";

    private static final int MAX = 200000;
    private static final String[] BROWSERS = {
            "com.android.chrome", "com.chrome.beta", "com.chrome.dev", "com.chrome.canary",
            "com.google.android.apps.chrome", "org.chromium.chrome", "org.mozilla.firefox",
            "com.brave.browser", "com.microsoft.emmx", "com.opera.browser",
            "com.sec.android.app.sbrowser", "com.kiwibrowser.browser"};

    private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable capture = new Runnable() {
        @Override public void run() { doCapture(); }
    };

    private WindowManager wm;
    private TextView fab;
    private WindowManager.LayoutParams fabLp;
    private ObjectAnimator[] fabAnims;
    private View panel;
    private ChatUi ui;
    private JSONArray history = new JSONArray();
    private String pageText = "";

    @Override protected void onServiceConnected() {
        instance = this;
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        h.removeCallbacks(capture);
        h.postDelayed(capture, 600);
    }

    @Override public void onInterrupt() {}

    @Override public boolean onUnbind(Intent i) {
        instance = null;
        closePanel(false);
        hideFab(false);
        return super.onUnbind(i);
    }

    @Override public void onDestroy() {
        instance = null;
        closePanel(false);
        hideFab(false);
        super.onDestroy();
    }

    // ---------- קריאת הדף ----------
    private boolean ignored(String pkg) {
        return pkg.equals(getPackageName()) || pkg.equals("android")
                || pkg.startsWith("com.android.systemui")
                || pkg.contains("inputmethod") || pkg.contains("keyboard");
    }

    private boolean isBrowser(String pkg) {
        for (String b : BROWSERS) if (b.equals(pkg)) return true;
        return false;
    }

    private String read(String[] pkgOut) {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return null;
        CharSequence p = root.getPackageName();
        String pkg = p == null ? "" : p.toString();
        if (ignored(pkg)) { root.recycle(); return null; }
        StringBuilder sb = new StringBuilder();
        walk(root, sb, 0);
        root.recycle();
        pkgOut[0] = pkg;
        return sb.toString().trim();
    }

    private void doCapture() {
        String[] pk = new String[1];
        String t = read(pk);
        if (t == null) return;
        if (t.length() >= 20) { lastText = t; lastPkg = pk[0]; }
        if (isBrowser(pk[0])) showFab(); else hideFab(true);
    }

    private void walk(AccessibilityNodeInfo n, StringBuilder sb, int depth) {
        if (n == null || depth > 80 || sb.length() > MAX) return;
        if (!n.isVisibleToUser()) return;
        CharSequence t = n.getText();
        if (t == null || t.length() == 0) t = n.getContentDescription();
        if (t != null && t.length() > 0) {
            String s = t.toString().trim();
            if (s.length() > 0) {
                int len = sb.length();
                int start = sb.lastIndexOf("\n", len - 2) + 1;
                if (!(len > 0 && sb.substring(start, len).trim().equals(s))) sb.append(s).append('\n');
            }
        }
        int c = n.getChildCount();
        for (int i = 0; i < c; i++) {
            AccessibilityNodeInfo ch = n.getChild(i);
            if (ch != null) {
                walk(ch, sb, depth + 1);
                ch.recycle();
            }
        }
    }

    // ---------- כפתור צף ----------
    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private int overlayType() {
        return Build.VERSION.SDK_INT >= 22
                ? WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
                : WindowManager.LayoutParams.TYPE_SYSTEM_ALERT;
    }

    private void showFab() {
        if (fab != null || wm == null) return;
        fab = new TextView(this);
        fab.setText("AI");
        fab.setGravity(Gravity.CENTER);
        fab.setTextColor(Color.WHITE);
        fab.setTextSize(17);
        fab.setTypeface(null, android.graphics.Typeface.BOLD);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{ChatUi.A1, ChatUi.A2});
        bg.setShape(GradientDrawable.OVAL);
        bg.setStroke(dp(2), 0x66FFFFFF);
        fab.setBackgroundDrawable(bg);
        fabLp = new WindowManager.LayoutParams(dp(52), dp(52), overlayType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        fabLp.gravity = Gravity.LEFT | Gravity.BOTTOM;
        fabLp.x = dp(8);
        fabLp.y = dp(90);
        fab.setOnTouchListener(new View.OnTouchListener() {
            int sx, sy;
            float tx, ty;
            boolean moved;
            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        sx = fabLp.x; sy = fabLp.y; tx = e.getRawX(); ty = e.getRawY(); moved = false;
                        v.setAlpha(0.7f);
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = e.getRawX() - tx, dy = e.getRawY() - ty;
                        if (Math.abs(dx) > dp(8) || Math.abs(dy) > dp(8)) moved = true;
                        if (moved) {
                            fabLp.x = sx + (int) dx;
                            fabLp.y = sy - (int) dy;
                            try { wm.updateViewLayout(fab, fabLp); } catch (Exception ex) { }
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        v.setAlpha(1f);
                        if (!moved) onFabClick();
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                        v.setAlpha(1f);
                        return true;
                }
                return false;
            }
        });
        final TextView f = fab;
        f.setScaleX(0f);
        f.setScaleY(0f);
        try { wm.addView(f, fabLp); } catch (Exception e) { fab = null; return; }
        f.animate().scaleX(1f).scaleY(1f).setDuration(380)
                .setInterpolator(new OvershootInterpolator()).withEndAction(new Runnable() {
            @Override public void run() {
                if (fab != f) return;
                ObjectAnimator px = ObjectAnimator.ofFloat(f, "scaleX", 1f, 1.1f);
                ObjectAnimator py = ObjectAnimator.ofFloat(f, "scaleY", 1f, 1.1f);
                px.setDuration(900); py.setDuration(900);
                px.setRepeatCount(ValueAnimator.INFINITE); py.setRepeatCount(ValueAnimator.INFINITE);
                px.setRepeatMode(ValueAnimator.REVERSE); py.setRepeatMode(ValueAnimator.REVERSE);
                px.start(); py.start();
                fabAnims = new ObjectAnimator[]{px, py};
            }
        }).start();
    }

    private void hideFab(boolean anim) {
        if (fab == null || wm == null) return;
        final View f = fab;
        fab = null;
        if (fabAnims != null) {
            for (ObjectAnimator a : fabAnims) a.cancel();
            fabAnims = null;
        }
        if (!anim) {
            try { wm.removeView(f); } catch (Exception e) { }
            return;
        }
        f.animate().scaleX(0f).scaleY(0f).alpha(0f).setDuration(160).withEndAction(new Runnable() {
            @Override public void run() { try { wm.removeView(f); } catch (Exception e) { } }
        }).start();
    }

    private void onFabClick() {
        String[] pk = new String[1];
        String t = read(pk);
        if (t != null && t.length() >= 20) { lastText = t; lastPkg = pk[0]; }
        pageText = lastText;
        openPanel();
    }

    // ---------- חלון קופץ ----------
    private void openPanel() {
        closePanel(false);
        history = new JSONArray();
        ui = new ChatUi(this, true, this);
        ui.setInfo(pageText.isEmpty() ? "לא נקרא טקסט מהדף"
                : "הועתקו " + pageText.length() + " תווים מהדף");
        DisplayMetrics dm = getResources().getDisplayMetrics();
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                (int) (dm.widthPixels * 0.94f), (int) (dm.heightPixels * 0.66f), overlayType(),
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        lp.y = dp(8);
        lp.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE;
        panel = ui.root;
        panel.setAlpha(0f);
        panel.setTranslationY(dp(50));
        try {
            wm.addView(panel, lp);
            panel.animate().alpha(1f).translationY(0f).setDuration(280)
                    .setInterpolator(new DecelerateInterpolator()).start();
        } catch (Exception e) { panel = null; ui = null; }
    }

    private void closePanel(boolean anim) {
        if (panel == null || wm == null) return;
        final View p = panel;
        panel = null;
        ui = null;
        if (!anim) {
            try { wm.removeView(p); } catch (Exception e) { }
            return;
        }
        p.animate().alpha(0f).translationY(dp(50)).setDuration(180).withEndAction(new Runnable() {
            @Override public void run() { try { wm.removeView(p); } catch (Exception e) { } }
        }).start();
    }

    @Override public void onAction(int id) {
        if (id == ChatUi.A_CLOSE) {
            closePanel(true);
        } else if (id == ChatUi.A_CLEAR) {
            history = new JSONArray();
            if (ui != null) ui.clear();
        }
    }

    private JSONObject turn(String role, String text) {
        try {
            return new JSONObject().put("role", role).put("parts",
                    new JSONArray().put(new JSONObject().put("text", text)));
        } catch (Exception e) { return new JSONObject(); }
    }

    @Override public void onSend(final String q) {
        final ChatUi u = ui;
        if (u == null) return;
        final String key = getSharedPreferences("p", 0).getString("key", "");
        if (key.isEmpty()) {
            u.finish("אין מפתח API. פתח את האפליקציה \"שאל את הבינה\" והגדר מפתח.", true);
            return;
        }
        history.put(turn("user", q));
        final String sys = "אתה עוזר שעונה למשתמש על סמך תוכן הדף שהוא צופה בו. ענה בשפה שבה המשתמש כותב (ברירת מחדל: עברית), בקצרה וישירות.\n"
                + "\n===== תוכן הדף =====\n" + pageText;
        final JSONArray hist = history;
        final int g = u.gen();
        new Thread(new Runnable() {
            public void run() {
                String r = null, err = null;
                try { r = Gemini.ask(key, sys, hist); } catch (Exception e) { err = e.getMessage(); }
                final String fr = r, fe = err;
                h.post(new Runnable() {
                    public void run() {
                        if (ui != u || g != u.gen()) return;
                        if (fr != null) {
                            history.put(turn("model", fr));
                            u.finish(fr, false);
                        } else {
                            history.remove(history.length() - 1);
                            u.finish("שגיאה: " + fe, true);
                        }
                    }
                });
            }
        }).start();
    }
}