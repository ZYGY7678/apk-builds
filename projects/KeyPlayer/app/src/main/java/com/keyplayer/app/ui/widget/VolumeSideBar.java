package com.keyplayer.app.ui.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import com.keyplayer.app.ui.Theme;
import com.keyplayer.app.util.Dp;

/** פס עוצמה אנכי ומודרני: פס עגול עם מילוי מלמטה למעלה, וידית קטנה בקצה המילוי. חיווי בלבד. */
public class VolumeSideBar extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private float ratio;

    public VolumeSideBar(Context c) {
        super(c);
        setFocusable(false);
    }

    /** 0..1 */
    public void setRatio(float r) {
        r = Math.max(0f, Math.min(1f, r));
        if (r == ratio) return;
        ratio = r;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas cv) {
        super.onDraw(cv);
        float w = getWidth();
        float h = getHeight();
        float tw = Dp.px(8);
        float cx = w / 2f;
        float top = Dp.px(6);
        float bottom = h - Dp.px(6);
        float rad = tw / 2f;

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Theme.night ? 0xFF3A3A3A : 0xFFCFCFCF);
        rect.set(cx - rad, top, cx + rad, bottom);
        cv.drawRoundRect(rect, rad, rad, paint);

        float y = bottom - (bottom - top) * ratio;
        if (ratio > 0f) {
            paint.setColor(Theme.accent);
            rect.set(cx - rad, Math.min(y, bottom - tw), cx + rad, bottom);
            cv.drawRoundRect(rect, rad, rad, paint);
        }
        float ty = Math.max(top + rad, Math.min(bottom - rad, y));
        paint.setColor(Theme.text);
        cv.drawCircle(cx, ty, rad * 1.7f, paint);
        paint.setColor(Theme.accent);
        cv.drawCircle(cx, ty, rad * 0.8f, paint);
    }
}