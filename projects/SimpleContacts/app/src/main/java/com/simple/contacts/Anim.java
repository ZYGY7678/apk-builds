package com.simple.contacts;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.view.animation.ScaleAnimation;
import android.widget.AbsListView;
import android.widget.EditText;

/** אנימציות קלות לכל האפליקציה. כולן כבות יחד דרך ההגדרה "אנימציות". */
final class Anim {
    private Anim() {}

    static boolean enabled(Context c) {
        return Prefs.on(c, Prefs.ANIM);
    }

    // ---------- לחיצה: הכפתור "שוקע" מעט ונשחרר חזרה ----------
    private static final View.OnTouchListener PRESS = new View.OnTouchListener() {
        @Override
        public boolean onTouch(View v, MotionEvent e) {
            if (!enabled(v.getContext())) return false;
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.animate().scaleX(0.93f).scaleY(0.93f).setDuration(90)
                            .setInterpolator(new DecelerateInterpolator()).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.animate().scaleX(1f).scaleY(1f).setDuration(240)
                            .setInterpolator(new OvershootInterpolator(3f)).start();
                    break;
                default:
                    break;
            }
            return false;   // לא בולעים את האירוע: הלחיצה עצמה ממשיכה כרגיל
        }
    };

    // ---------- מיקוד (מקשי ניווט בטלפון עם מקשים): הכפתור מתנפח מעט ----------
    private static final View.OnFocusChangeListener FOCUS = new View.OnFocusChangeListener() {
        @Override
        public void onFocusChange(View v, boolean has) {
            if (!enabled(v.getContext())) {
                v.setScaleX(1f);
                v.setScaleY(1f);
                return;
            }
            float s = has ? 1.05f : 1f;
            v.animate().scaleX(s).scaleY(s).setDuration(140)
                    .setInterpolator(new DecelerateInterpolator()).start();
        }
    };

    static void pressable(View v) {
        v.setOnTouchListener(PRESS);
        v.setOnFocusChangeListener(FOCUS);
    }

    /** מחבר אפקט לחיצה/מיקוד לכל כפתור לחיץ במסך (לא לרשימות ולא לשדות כתיבה). */
    static void pressAll(View root) {
        if (root == null) return;
        if (root instanceof AbsListView || root instanceof EditText) return;
        if (root instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) pressAll(g.getChildAt(i));
        } else if (root.isClickable() && root.isFocusable()) {
            pressable(root);
        }
    }

    // ---------- כניסה מדורגת של פריטים ברשימה (רק לראשונים: חוסך עבודה במכשירים איטיים) ----------
    static void listItem(View v, int position) {
        v.animate().cancel();
        v.setAlpha(1f);
        v.setTranslationY(0f);
        if (!enabled(v.getContext()) || position > 10) return;
        v.setAlpha(0f);
        v.setTranslationY(Prefs.dp(v.getContext(), 18));
        v.animate().alpha(1f).translationY(0f).setDuration(260)
                .setStartDelay(position * 35L)
                .setInterpolator(new DecelerateInterpolator(1.6f)).start();
    }

    // ---------- הופעה: דהייה + החלקה ממקום קרוב ----------
    static void riseIn(View v, long delay) {
        if (v == null) return;
        if (!enabled(v.getContext())) return;
        v.setAlpha(0f);
        v.setTranslationY(Prefs.dp(v.getContext(), 22));
        v.animate().alpha(1f).translationY(0f).setDuration(380).setStartDelay(delay)
                .setInterpolator(new DecelerateInterpolator(2f)).start();
    }

    static void dropIn(View v, long delay) {
        if (v == null) return;
        if (!enabled(v.getContext())) return;
        v.setAlpha(0f);
        v.setTranslationY(-Prefs.dp(v.getContext(), 16));
        v.animate().alpha(1f).translationY(0f).setDuration(340).setStartDelay(delay)
                .setInterpolator(new DecelerateInterpolator(2f)).start();
    }

    /** קפיצה: מתחיל קטן וחוזר לגודל מלא עם "קפיצה". */
    static void popIn(View v, long delay) {
        if (v == null) return;
        if (!enabled(v.getContext())) return;
        v.setAlpha(0f);
        v.setScaleX(0.55f);
        v.setScaleY(0.55f);
        v.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(520).setStartDelay(delay)
                .setInterpolator(new OvershootInterpolator(2.2f)).start();
    }

    /** "דפיקה" קצרה: להדגשת שינוי (ספרה חדשה, כפתור שהתחלף). */
    static void bump(View v) {
        if (v == null || !enabled(v.getContext())) return;
        v.animate().cancel();
        v.setScaleX(1f);
        v.setScaleY(1f);
        v.setScaleX(1.0f);
        ScaleAnimation s = new ScaleAnimation(0.9f, 1f, 0.9f, 1f,
                Animation.RELATIVE_TO_SELF, 0.5f, Animation.RELATIVE_TO_SELF, 0.5f);
        s.setDuration(220);
        s.setInterpolator(new OvershootInterpolator(3f));
        v.startAnimation(s);
    }

    /** ספרה חדשה בהצג: קופצת קלות מלמטה. */
    static void typeTick(View v) {
        if (v == null || !enabled(v.getContext())) return;
        v.animate().cancel();
        v.setTranslationY(Prefs.dp(v.getContext(), 7));
        v.setAlpha(0.55f);
        v.animate().translationY(0f).alpha(1f).setDuration(140)
                .setInterpolator(new DecelerateInterpolator()).start();
    }

    /** פעימה אינסופית עדינה (כפתור מענה בזמן צלצול). */
    static void breathe(View v) {
        if (v == null || !enabled(v.getContext())) return;
        ScaleAnimation s = new ScaleAnimation(1f, 1.07f, 1f, 1.07f,
                Animation.RELATIVE_TO_SELF, 0.5f, Animation.RELATIVE_TO_SELF, 0.5f);
        s.setDuration(650);
        s.setRepeatMode(Animation.REVERSE);
        s.setRepeatCount(Animation.INFINITE);
        v.startAnimation(s);
    }

    static void stop(View v) {
        if (v != null) v.clearAnimation();
    }

    /** דהייה החוצה ואז פעולה (סיום מסך שיחה). */
    static void fadeOut(final View v, long duration, final Runnable then) {
        if (v == null || !enabled(v.getContext())) {
            if (then != null) then.run();
            return;
        }
        AlphaAnimation a = new AlphaAnimation(1f, 0f);
        a.setDuration(duration);
        a.setInterpolator(new AccelerateInterpolator());
        a.setFillAfter(true);
        a.setAnimationListener(new Animation.AnimationListener() {
            @Override public void onAnimationStart(Animation animation) {}
            @Override public void onAnimationRepeat(Animation animation) {}
            @Override public void onAnimationEnd(Animation animation) { if (then != null) then.run(); }
        });
        v.startAnimation(a);
    }
}