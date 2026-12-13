package com.keyplayer.app.ui.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import com.keyplayer.app.ui.Theme;
import com.keyplayer.app.util.Dp;

/**
 * פס התקדמות/רמה פשוט (שלב 4). תמיד מצויר משמאל לימין (כמו מקשי הנגן הפיזיים: 7 אחורה, 9 קדימה).
 * כשהוא ניתן לפוקוס (סרגל התקדמות) הוא מקבל את מסגרת הפוקוס האחידה. כשלא (חיווי עוצמה) הוא רק מציג.
 */
public class ProgressBarView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final int barHeightPx;
    private float ratio;

    public ProgressBarView(Context c, boolean focusable, float barHeightDp) {
        super(c);
        this.barHeightPx = Dp.px(barHeightDp);
        setFocusable(focusable);
        if (focusable) setBackground(Theme.focusBackground());
    }

    /** 0..1 */
    public void setRatio(float r) {
        r = Math.max(0f, Math.min(1f, r));
        if (r == ratio) return;
        ratio = r;
        invalidate();
    }

    @Override
    protected void drawableStateChanged() {
        super.drawableStateChanged();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas cv) {
        super.onDraw(cv);
        int pad = isFocusable() ? Dp.px(10) : 0;
        float left = pad;
        float right = getWidth() - pad;
        float cy = getHeight() / 2f;
        float r = barHeightPx / 2f;

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Theme.night ? 0xFF3A3A3A : 0xFFCFCFCF);
        rect.set(left, cy - r, right, cy + r);
        cv.drawRoundRect(rect, r, r, paint);

        float x = left + (right - left) * ratio;
        paint.setColor(Theme.accent);
        rect.set(left, cy - r, Math.max(left + barHeightPx, x), cy + r);
        cv.drawRoundRect(rect, r, r, paint);

        if (isFocusable()) {
            float cr = r * 1.9f;
            paint.setColor(isFocused() ? Theme.text : Theme.accent);
            cv.drawCircle(Math.max(left + r, Math.min(right - r, x)), cy, cr, paint);
        }
    }
}