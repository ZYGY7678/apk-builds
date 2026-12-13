package com.keyplayer.app.ui.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import com.keyplayer.app.ui.Theme;

/**
 * שלב 9: סימון קטן בשורת שיר, מצויר בקוד (בלי תלות בגופנים): כוכב מלא = מועדף, וי = נבחר.
 * מוסתר (GONE) כשהוא כבוי.
 */
public class MarkView extends View {
    public static final int STAR = 0, CHECK = 1;

    private final int kind;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    public MarkView(Context c, int kind) {
        super(c);
        this.kind = kind;
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        setVisibility(GONE);
    }

    public void setOn(boolean on) {
        int v = on ? VISIBLE : GONE;
        if (getVisibility() != v) setVisibility(v);
    }

    @Override
    protected void onDraw(Canvas cv) {
        float s = Math.min(getWidth(), getHeight()) / 24f;
        cv.save();
        cv.translate((getWidth() - 24 * s) / 2f, (getHeight() - 24 * s) / 2f);
        cv.scale(s, s);
        p.setColor(Theme.accent);
        path.reset();
        if (kind == STAR) {
            p.setStyle(Paint.Style.FILL_AND_STROKE);
            p.setStrokeWidth(1.2f);
            float[] xy = {12, 2.5f, 14.8f, 8.8f, 21.5f, 9.4f, 16.4f, 13.9f, 18, 20.5f,
                    12, 17, 6, 20.5f, 7.6f, 13.9f, 2.5f, 9.4f, 9.2f, 8.8f};
            path.moveTo(xy[0], xy[1]);
            for (int i = 2; i < xy.length; i += 2) path.lineTo(xy[i], xy[i + 1]);
            path.close();
        } else {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3.2f);
            path.moveTo(4, 13);
            path.lineTo(9.5f, 18.5f);
            path.lineTo(20, 6.5f);
        }
        cv.drawPath(path, p);
        cv.restore();
    }
}