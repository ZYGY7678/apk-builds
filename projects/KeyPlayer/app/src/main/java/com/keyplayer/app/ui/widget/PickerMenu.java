package com.keyplayer.app.ui.widget;

import android.content.Context;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.keyplayer.app.ui.Theme;
import com.keyplayer.app.util.Dp;
import com.keyplayer.app.util.KeyAction;

/**
 * שלב 9: תפריט/בורר צף עם גלילה. נראה כמו OverlayMenu, אבל כשיש יותר שורות ממה שנכנס במסך
 * (עד כ-55% מגובה המסך) הרשימה גוללת: ↑↓ בוחרים (במעגל) והשורה הנבחרת תמיד נראית.
 * שורות ארוכות נחתכות עם "…". אותו ממשק Listener כמו OverlayMenu, ולכן MainActivity.showMenu משתמש בו לכל התפריטים.
 * הבחירה נשלטת ידנית (selected), בלי תלות בפוקוס של המסך שמאחור.
 */
public class PickerMenu extends FrameLayout implements Overlay {
    private final TextView[] rows;
    private final OverlayMenu.Listener listener;
    private final ScrollView scroll;
    private int sel = 0;
    private boolean dismissed = false;

    public static PickerMenu show(ViewGroup host, String title, String[] labels, OverlayMenu.Listener l) {
        PickerMenu m = new PickerMenu(host.getContext(), title, labels, l);
        host.addView(m, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return m;
    }

    /** ScrollView שגובהו לא עולה על max. */
    private static final class CappedScroll extends ScrollView {
        private final int max;

        CappedScroll(Context c, int max) {
            super(c);
            this.max = max;
            setFocusable(false);
            setVerticalScrollBarEnabled(false);
            setOverScrollMode(View.OVER_SCROLL_NEVER);
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            super.onMeasure(widthSpec, View.MeasureSpec.makeMeasureSpec(max, View.MeasureSpec.AT_MOST));
        }
    }

    private PickerMenu(Context c, String title, String[] labels, OverlayMenu.Listener l) {
        super(c);
        this.listener = l;
        setBackgroundColor(Theme.scrim);
        setClickable(true);

        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Theme.round(Theme.bg, 16));
        card.setPadding(Dp.px(8), Dp.px(8), Dp.px(8), Dp.px(8));

        TextView t = new TextView(c);
        t.setText(title);
        t.setTextColor(Theme.accent);
        t.setTextSize(15);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setPadding(Dp.px(8), Dp.px(4), Dp.px(8), Dp.px(8));
        card.addView(t);

        int maxPx = (int) (c.getResources().getDisplayMetrics().heightPixels * 0.55f);
        scroll = new CappedScroll(c, maxPx);
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);

        rows = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            TextView r = new TextView(c);
            r.setText(labels[i]);
            Theme.styleRow(r);
            r.setFocusable(false);   // הבחירה נשלטת ידנית (selected), לא בפוקוס
            r.setSingleLine(true);
            r.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(Dp.px(2), Dp.px(2), Dp.px(2), Dp.px(2));
            box.addView(r, lp);
            rows[i] = r;
        }
        scroll.addView(box, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM);
        clp.setMargins(Dp.px(8), Dp.px(8), Dp.px(8), Dp.px(8));
        addView(card, clp);
        select(0);
    }

    private void select(int i) {
        sel = i;
        for (int k = 0; k < rows.length; k++) rows[k].setSelected(k == sel);
        final View r = rows[i];
        scroll.post(new Runnable() {
            @Override public void run() {
                int pad = Dp.px(2);
                int top = r.getTop() - pad;
                int bottom = r.getBottom() + pad;
                int st = scroll.getScrollY();
                int h = scroll.getHeight();
                if (top < st) scroll.scrollTo(0, Math.max(0, top));
                else if (bottom > st + h) scroll.scrollTo(0, bottom - h);
            }
        });
    }

    /** כל מקש שמגיע בזמן שהחלון פתוח. */
    @Override
    public void onAction(KeyAction a) {
        int n = rows.length;
        if (n == 0) {
            if (a == KeyAction.BACK || a == KeyAction.OPTIONS || a == KeyAction.OK) dismiss();
            return;
        }
        switch (a) {
            case UP:
                select((sel - 1 + n) % n);
                break;
            case DOWN:
                select((sel + 1) % n);
                break;
            case OK:
                int picked = sel;
                dismiss();
                listener.onPick(picked);
                break;
            case BACK:
            case OPTIONS:
                dismiss();
                break;
            default:
                break;
        }
    }

    public void dismiss() {
        if (dismissed) return;
        dismissed = true;
        ViewParent p = getParent();
        if (p instanceof ViewGroup) ((ViewGroup) p).removeView(this);
        listener.onDismiss();
    }
}
