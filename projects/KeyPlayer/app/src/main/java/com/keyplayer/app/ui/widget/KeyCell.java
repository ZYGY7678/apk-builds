package com.keyplayer.app.ui.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.View;

import com.keyplayer.app.ui.Theme;
import com.keyplayer.app.util.Dp;
import com.keyplayer.app.util.KeyAction;

/**
 * תא אחד ברשת המקשים של מסך הנגן: סמל, מספר המקש ושם הפעולה.
 * ניתן לפוקוס (OK מפעיל את הפעולה). activated = הבהוב קצר כשהמקש נלחץ.
 */
public class KeyCell extends View {
    private final KeyAction action;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int icon;
    private String label;

    public KeyCell(Context c, KeyAction action, int icon, String label) {
        super(c);
        this.action = action;
        this.icon = icon;
        this.label = label;
        setFocusable(true);
        setClickable(true);
        setBackground(background());
    }

    public KeyAction action() { return action; }

    public void set(int icon, String label) {
        if (this.icon == icon && this.label.equals(label)) return;
        this.icon = icon;
        this.label = label;
        invalidate();
    }

    private static StateListDrawable background() {
        StateListDrawable s = new StateListDrawable();
        // activated קודם: הבהוב לחיצה גובר על הפוקוס
        s.addState(new int[]{android.R.attr.state_activated}, Theme.round(Theme.accent, 10));
        s.addState(new int[]{android.R.attr.state_focused},
                Theme.roundStroke(Theme.focusFill, Theme.accent, 2, 10));
        s.addState(new int[]{}, Theme.round(Theme.surface, 10));
        return s;
    }

    @Override
    protected void drawableStateChanged() {
        super.drawableStateChanged();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas cv) {
        super.onDraw(cv);
        int w = getWidth();
        int h = getHeight();
        boolean hot = isActivated();
        int main = hot ? Theme.onAccent : Theme.text;
        int sub = hot ? Theme.onAccent : Theme.dim;

        // סמל באמצע למעלה
        float is = Dp.px(18);
        float top = Dp.px(4);
        paint.setColor(hot ? Theme.onAccent : (isFocused() ? Theme.accent : Theme.text));
        cv.save();
        cv.translate((w - is) / 2f, top);
        cv.scale(is / 24f, is / 24f);
        KeyIcons.draw(cv, icon, paint);
        cv.restore();

        // מספר המקש בפינה
        paint.setStyle(Paint.Style.FILL);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextSize(Dp.px(11));
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setColor(hot ? Theme.onAccent : Theme.accent);
        cv.drawText(action.key, Dp.px(6), Dp.px(14), paint);

        // שם הפעולה למטה (תמיד מוצג מימין לשמאל)
        paint.setTypeface(Typeface.DEFAULT);
        paint.setTextSize(Dp.px(10.5f));
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setColor(sub);
        String t = fit(label, w - Dp.px(6));
        cv.drawText(t, w / 2f, h - Dp.px(5), paint);
        paint.setColor(main);
    }

    /** מקצר טקסט שלא נכנס לרוחב התא. */
    private String fit(String s, int maxPx) {
        if (paint.measureText(s) <= maxPx) return s;
        int n = s.length();
        while (n > 1 && paint.measureText(s, 0, n) + paint.measureText("…") > maxPx) n--;
        return s.substring(0, n) + "…";
    }

    /** הבהוב קצר: מסמן שהמקש הפיזי נלחץ. */
    public void flash() {
        setActivated(true);
        removeCallbacks(clear);
        postDelayed(clear, 160);
    }

    private final Runnable clear = new Runnable() {
        @Override public void run() { setActivated(false); }
    };

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(clear);
        super.onDetachedFromWindow();
    }

    public static int gravityCenter() { return Gravity.CENTER; }
}
