package com.simple.organizer;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

public class CircleProgressView extends View {
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint big = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint small = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private Shader gradient;
    private float shown = 0f;
    private boolean done = false;
    private String sub = "";
    private ValueAnimator anim;

    public CircleProgressView(Context c) {
        super(c);
        track.setStyle(Paint.Style.STROKE); track.setColor(0x22000000);
        arc.setStyle(Paint.Style.STROKE); arc.setStrokeCap(Paint.Cap.ROUND);
        big.setColor(0xFF263238); big.setTextAlign(Paint.Align.CENTER); big.setTypeface(Typeface.DEFAULT_BOLD);
        small.setColor(0xFF607D8B); small.setTextAlign(Paint.Align.CENTER);
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        float s = Math.min(w, h), sw = s * 0.09f;
        track.setStrokeWidth(sw); arc.setStrokeWidth(sw);
        float pad = sw;
        rect.set((w - s) / 2 + pad, (h - s) / 2 + pad, (w + s) / 2 - pad, (h + s) / 2 - pad);
        gradient = new SweepGradient(w / 2f, h / 2f,
            new int[]{0xFF26C6DA, 0xFF7E57C2, 0xFFFF7043, 0xFF26C6DA}, null);
        big.setTextSize(s * 0.22f); small.setTextSize(s * 0.08f);
        applyShader();
    }

    private void applyShader() {
        if (done) { arc.setShader(null); arc.setColor(0xFF26A69A); } else arc.setShader(gradient);
    }

    public void setProgress(float p) {
        final float to = Math.max(0f, Math.min(1f, p));
        if (anim != null) anim.cancel();
        anim = ValueAnimator.ofFloat(shown, to);
        anim.setDuration(300); anim.setInterpolator(new DecelerateInterpolator());
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator a) { shown = (Float) a.getAnimatedValue(); invalidate(); }
        });
        anim.start();
    }

    public void setSub(String s) { sub = s; invalidate(); }
    public void setDone(boolean d) { done = d; applyShader(); invalidate(); }

    @Override protected void onDraw(Canvas c) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f, s = Math.min(getWidth(), getHeight());
        c.drawArc(rect, 0, 360, false, track);
        c.save(); c.rotate(-90, cx, cy);
        if (shown > 0.002f) c.drawArc(rect, 0, 360f * shown, false, arc);
        c.restore();
        String t = done ? "✓" : ((int) (shown * 100 + 0.5f)) + "%";
        c.drawText(t, cx, cy - (big.descent() + big.ascent()) / 2f - s * 0.03f, big);
        c.drawText(sub, cx, cy + s * 0.2f, small);
    }
}