package com.securelock.app;

import android.animation.*;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.graphics.PixelFormat;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.view.animation.*;
import android.widget.*;
import java.util.*;

public class LockActivity extends Activity {
    static boolean locked = true;
    StringBuilder entry = new StringBuilder();
    LinearLayout dots, keypad;
    TextView msg, icon;
    FrameLayout root;
    View flash, blocker;
    Handler h = new Handler();
    int fails = 0;
    boolean blocked = false, dialogOpen = false;
    ValueAnimator bgAnim;
    HashMap<String, Button> keyViews = new HashMap<String, Button>();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        locked = true;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
            | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            | WindowManager.LayoutParams.FLAG_FULLSCREEN);
        immersive();
        SharedPreferences sp = Ui.prefs(this);

        root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);
        flash = new View(this);
        flash.setAlpha(0f);
        root.addView(flash, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        int p = Ui.dp(this, 16);
        col.setPadding(p, p, p, p);
        root.addView(col, new FrameLayout.LayoutParams(-1, -1));

        if (sp.getBoolean("clock", true)) {
            TextClock time = new TextClock(this);
            time.setFormat12Hour("h:mm");
            time.setFormat24Hour("HH:mm");
            time.setTextSize(46);
            time.setTextColor(0xFFFFFFFF);
            time.setGravity(Gravity.CENTER);
            col.addView(time);
            TextClock date = new TextClock(this);
            date.setFormat12Hour("EEEE, d MMMM");
            date.setFormat24Hour("EEEE, d MMMM");
            date.setTextSize(14);
            date.setTextColor(0xFF9AA3C7);
            date.setGravity(Gravity.CENTER);
            date.setPadding(0, 0, 0, p);
            col.addView(date);
        }

        icon = Ui.text(this, "\uD83D\uDD12", 40, 0xFFFFFFFF);
        col.addView(icon);
        ScaleAnimation pulse = new ScaleAnimation(1f, 1.15f, 1f, 1.15f, Animation.RELATIVE_TO_SELF, .5f, Animation.RELATIVE_TO_SELF, .5f);
        pulse.setDuration(1100); pulse.setRepeatMode(Animation.REVERSE); pulse.setRepeatCount(Animation.INFINITE);
        icon.startAnimation(pulse);
        icon.setOnLongClickListener(new View.OnLongClickListener() {
            public boolean onLongClick(View v) { recovery(); return true; }
        });

        String owner = sp.getString("ownermsg", "");
        if (owner.length() > 0) {
            TextView o = Ui.text(this, owner, 14, 0xFFB8C0E0);
            o.setPadding(0, p / 4, 0, 0);
            col.addView(o);
        }

        msg = Ui.text(this, "הזן קוד PIN", 18, 0xFFFFFFFF);
        msg.setPadding(0, p / 2, 0, 0);
        col.addView(msg);

        dots = new LinearLayout(this);
        dots.setGravity(Gravity.CENTER);
        col.addView(dots, new LinearLayout.LayoutParams(-2, Ui.dp(this, 44)));

        keypad = new LinearLayout(this);
        keypad.setOrientation(LinearLayout.VERTICAL);
        keypad.setGravity(Gravity.CENTER);
        col.addView(keypad);

        List<String> d = new ArrayList<String>(Arrays.asList("1","2","3","4","5","6","7","8","9","0"));
        if (sp.getBoolean("scramble", false)) Collections.shuffle(d);
        String[][] keys = {
            {d.get(0), d.get(1), d.get(2)},
            {d.get(3), d.get(4), d.get(5)},
            {d.get(6), d.get(7), d.get(8)},
            {"⌫", d.get(9), "✓"}};
        int idx = 0;
        for (String[] r : keys) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER);
            for (final String k : r) {
                Button bt = Ui.button(this, k, k.equals("✓") ? Ui.ACCENT : Ui.CARD);
                bt.setTextSize(24);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 78), Ui.dp(this, 60));
                lp.setMargins(p / 2, p / 4, p / 2, p / 4);
                bt.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { press(k); } });
                row.addView(bt, lp);
                keyViews.put(k, bt);
                AnimationSet s = new AnimationSet(true);
                s.addAnimation(new TranslateAnimation(0, 0, 120, 0));
                s.addAnimation(new AlphaAnimation(0, 1));
                s.setDuration(450); s.setStartOffset(idx * 40L); s.setFillBefore(true);
                s.setInterpolator(new DecelerateInterpolator());
                bt.startAnimation(s);
                idx++;
            }
            keypad.addView(row);
        }
        setContentView(root);

        bgAnim = ValueAnimator.ofObject(new ArgbEvaluator(), Ui.BG, Ui.BG2);
        bgAnim.setDuration(5000);
        bgAnim.setRepeatMode(ValueAnimator.REVERSE);
        bgAnim.setRepeatCount(ValueAnimator.INFINITE);
        bgAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator a) { root.setBackgroundColor((Integer) a.getAnimatedValue()); }
        });
        bgAnim.start();

        AlphaAnimation in = new AlphaAnimation(0, 1);
        in.setDuration(450);
        col.startAnimation(in);
        addBlocker();
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (!blocked) locked = true;
    }

    void addBlocker() {
        try {
            WindowManager wm = (WindowManager) getSystemService(WINDOW_SERVICE);
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, Ui.dp(this, 32),
                WindowManager.LayoutParams.TYPE_SYSTEM_ERROR,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                    | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                    | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSPARENT);
            lp.gravity = Gravity.TOP;
            blocker = new View(this);
            blocker.setOnTouchListener(new View.OnTouchListener() {
                public boolean onTouch(View v, MotionEvent e) { return true; }
            });
            wm.addView(blocker, lp);
        } catch (Exception e) { blocker = null; }
    }

    void removeBlocker() {
        if (blocker == null) return;
        try { ((WindowManager) getSystemService(WINDOW_SERVICE)).removeView(blocker); } catch (Exception e) {}
        blocker = null;
    }

    void press(String k) {
        if (blocked) return;
        Ui.tick(this);
        if (k.equals("⌫")) {
            if (entry.length() > 0) {
                entry.deleteCharAt(entry.length() - 1);
                final View d = dots.getChildAt(dots.getChildCount() - 1);
                d.animate().scaleX(0).scaleY(0).setDuration(120).start();
                h.postDelayed(new Runnable() { public void run() { dots.removeView(d); } }, 130);
            }
        } else if (k.equals("✓")) {
            check();
        } else if (entry.length() < 12) {
            entry.append(k);
            View d = new View(this);
            d.setBackgroundDrawable(Ui.round(Ui.ACCENT, Ui.dp(this, 10)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 14), Ui.dp(this, 14));
            lp.setMargins(Ui.dp(this, 5), 0, Ui.dp(this, 5), 0);
            d.setScaleX(0); d.setScaleY(0);
            dots.addView(d, lp);
            d.animate().scaleX(1).scaleY(1).setDuration(220).setInterpolator(new OvershootInterpolator(3f)).start();
            final int len = Ui.prefs(this).getInt("len", 0);
            if (len > 0 && entry.length() == len && Ui.prefs(this).getBoolean("autook", true)) {
                h.postDelayed(new Runnable() {
                    public void run() { if (!blocked && entry.length() == len) check(); }
                }, 180);
            }
        }
    }

    void bump(String k) {
        final Button b = keyViews.get(k);
        if (b == null) return;
        b.animate().scaleX(.86f).scaleY(.86f).setDuration(70).start();
        h.postDelayed(new Runnable() {
            public void run() {
                b.animate().scaleX(1f).scaleY(1f).setDuration(180)
                    .setInterpolator(new OvershootInterpolator(3f)).start();
            }
        }, 90);
    }

    void flash(int color) {
        flash.setBackgroundColor(color);
        flash.setAlpha(.55f);
        flash.animate().alpha(0f).setDuration(600).start();
    }

    void check() {
        String saved = Ui.prefs(this).getString("pin", null);
        if (saved == null || saved.equals(Ui.hash(entry.toString()))) success();
        else fail();
    }

    void recovery() {
        if (blocked) return;
        final EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        e.setHint("קוד שחזור");
        dialogOpen = true;
        new AlertDialog.Builder(this).setTitle("שחזור גישה").setView(e)
            .setPositiveButton("אישור", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int w) {
                    dialogOpen = false;
                    String rec = Ui.prefs(LockActivity.this).getString("rec", null);
                    if (rec != null && rec.equals(Ui.hash(e.getText().toString()))) success();
                    else fail();
                }
            })
            .setNegativeButton("ביטול", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int w) { dialogOpen = false; }
            })
            .setOnCancelListener(new DialogInterface.OnCancelListener() {
                public void onCancel(DialogInterface d) { dialogOpen = false; }
            }).show();
    }

    void success() {
        blocked = true;
        locked = false;
        removeBlocker();
        Ui.okBuzz(this);
        flash(Ui.GREEN);
        icon.clearAnimation();
        icon.setText("\uD83D\uDD13");
        msg.setTextColor(0xFFFFFFFF);
        msg.setText("נפתח ✓");
        icon.animate().scaleX(1.8f).scaleY(1.8f).setDuration(350).setInterpolator(new OvershootInterpolator(2f)).start();
        keypad.animate().alpha(0f).translationY(150).setDuration(350).start();
        h.postDelayed(new Runnable() {
            public void run() {
                root.animate().alpha(0f).scaleX(1.15f).scaleY(1.15f).setDuration(350).start();
                h.postDelayed(new Runnable() { public void run() { finish(); overridePendingTransition(0, 0); } }, 360);
            }
        }, 550);
    }

    void fail() {
        fails++;
        Ui.errorBuzz(this);
        flash(Ui.RED);
        entry.setLength(0);
        TranslateAnimation shake = new TranslateAnimation(-30, 30, 0, 0);
        shake.setDuration(60); shake.setRepeatCount(7); shake.setRepeatMode(Animation.REVERSE);
        dots.startAnimation(shake);
        icon.startAnimation(shake);
        msg.setTextColor(Ui.RED);
        msg.setText("קוד שגוי (" + fails + ")");
        h.postDelayed(new Runnable() { public void run() { dots.removeAllViews(); } }, 450);
        int max = Ui.prefs(this).getInt("maxfail", 5);
        if (max > 0 && fails % max == 0) {
            lockout(Ui.prefs(this).getInt("lockbase", 30) * (fails / max));
        }
    }

    void lockout(final int sec) {
        blocked = true;
        keypad.animate().alpha(.25f).setDuration(300).start();
        new CountDownTimer(sec * 1000L, 1000) {
            public void onTick(long ms) { msg.setText("נסה שוב בעוד " + (ms / 1000 + 1) + " שניות"); }
            public void onFinish() {
                blocked = false;
                msg.setTextColor(0xFFFFFFFF);
                msg.setText("הזן קוד PIN");
                keypad.animate().alpha(1f).setDuration(300).start();
            }
        }.start();
    }

    void immersive() {
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN
            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
    }

    @Override public void onWindowFocusChanged(boolean f) {
        super.onWindowFocusChanged(f);
        if (f) immersive();
        else if (locked && !dialogOpen) sendBroadcast(new Intent(Intent.ACTION_CLOSE_SYSTEM_DIALOGS));
    }

    @Override protected void onPause() {
        super.onPause();
        if (locked) {
            h.postDelayed(new Runnable() {
                public void run() {
                    if (locked) {
                        Intent i = new Intent(LockActivity.this, LockActivity.class);
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                        startActivity(i);
                    }
                }
            }, 150);
        }
    }

    @Override protected void onDestroy() {
        removeBlocker();
        if (bgAnim != null) bgAnim.cancel();
        super.onDestroy();
    }

    @Override public void onBackPressed() { }
    @Override protected void onUserLeaveHint() { }

    @Override public boolean onKeyDown(int c, KeyEvent e) {
        if (!locked) return super.onKeyDown(c, e);
        String k = null;
        if (c >= KeyEvent.KEYCODE_0 && c <= KeyEvent.KEYCODE_9)
            k = String.valueOf(c - KeyEvent.KEYCODE_0);
        else if (c >= KeyEvent.KEYCODE_NUMPAD_0 && c <= KeyEvent.KEYCODE_NUMPAD_9)
            k = String.valueOf(c - KeyEvent.KEYCODE_NUMPAD_0);
        else if (c == KeyEvent.KEYCODE_DEL || c == KeyEvent.KEYCODE_FORWARD_DEL)
            k = "⌫";
        else if (c == KeyEvent.KEYCODE_ENTER || c == KeyEvent.KEYCODE_NUMPAD_ENTER
                || c == KeyEvent.KEYCODE_DPAD_CENTER)
            k = "✓";
        if (k != null && e.getRepeatCount() == 0 && !blocked && !dialogOpen) {
            bump(k);
            press(k);
        }
        return true;
    }
}