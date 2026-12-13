package com.securelock.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import android.view.animation.*;
import android.widget.*;
import android.graphics.drawable.GradientDrawable;

public class SplashActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Ui.BG);

        FrameLayout stage = new FrameLayout(this);
        int s = Ui.dp(this, 200);
        root.addView(stage, new LinearLayout.LayoutParams(s, s));

        for (int i = 0; i < 3; i++) {
            View ring = new View(this);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setStroke(Ui.dp(this, 2), Ui.ACCENT);
            ring.setBackgroundDrawable(g);
            int r = Ui.dp(this, 110);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(r, r, Gravity.CENTER);
            stage.addView(ring, lp);
            AnimationSet set = new AnimationSet(true);
            ScaleAnimation sc = new ScaleAnimation(.5f, 1.8f, .5f, 1.8f,
                Animation.RELATIVE_TO_SELF, .5f, Animation.RELATIVE_TO_SELF, .5f);
            AlphaAnimation al = new AlphaAnimation(.9f, 0f);
            set.addAnimation(sc); set.addAnimation(al);
            set.setDuration(1800);
            set.setStartOffset(i * 500);
            sc.setRepeatCount(Animation.INFINITE); al.setRepeatCount(Animation.INFINITE);
            ring.startAnimation(set);
        }

        TextView icon = Ui.text(this, "\uD83D\uDD12", 64, 0xFFFFFFFF);
        stage.addView(icon, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        AnimationSet pop = new AnimationSet(true);
        RotateAnimation rot = new RotateAnimation(-90, 0, Animation.RELATIVE_TO_SELF, .5f, Animation.RELATIVE_TO_SELF, .5f);
        ScaleAnimation sc = new ScaleAnimation(0f, 1f, 0f, 1f, Animation.RELATIVE_TO_SELF, .5f, Animation.RELATIVE_TO_SELF, .5f);
        pop.addAnimation(rot); pop.addAnimation(sc);
        pop.setInterpolator(new OvershootInterpolator(1.8f));
        pop.setDuration(900);
        icon.startAnimation(pop);

        TextView name = Ui.text(this, "SecureLock", 32, 0xFFFFFFFF);
        TextView sub = Ui.text(this, "הגנה מלאה על המכשיר שלך", 15, 0xFF9AA3C7);
        View bar = new View(this);
        bar.setBackgroundDrawable(Ui.round(Ui.ACCENT, 10));
        root.addView(name);
        root.addView(sub);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(Ui.dp(this, 160), Ui.dp(this, 4));
        bl.topMargin = Ui.dp(this, 32);
        root.addView(bar, bl);

        slideIn(name, 500);
        slideIn(sub, 800);
        ScaleAnimation grow = new ScaleAnimation(0f, 1f, 1f, 1f, Animation.RELATIVE_TO_SELF, 0f, Animation.RELATIVE_TO_SELF, .5f);
        grow.setDuration(1600); grow.setStartOffset(700); grow.setFillBefore(true);
        grow.setInterpolator(new AccelerateDecelerateInterpolator());
        bar.startAnimation(grow);
        setContentView(root);

        new Handler().postDelayed(new Runnable() {
            public void run() {
                startActivity(new Intent(SplashActivity.this, MainActivity.class));
                overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
                finish();
            }
        }, 2600);
    }

    void slideIn(View v, long delay) {
        AnimationSet s = new AnimationSet(true);
        s.addAnimation(new TranslateAnimation(0, 0, 60, 0));
        s.addAnimation(new AlphaAnimation(0, 1));
        s.setDuration(700); s.setStartOffset(delay); s.setFillBefore(true);
        s.setInterpolator(new DecelerateInterpolator());
        v.startAnimation(s);
    }
}