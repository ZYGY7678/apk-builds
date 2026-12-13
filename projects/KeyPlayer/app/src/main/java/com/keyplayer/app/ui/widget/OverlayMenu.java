package com.keyplayer.app.ui.widget;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.keyplayer.app.ui.Theme;
import com.keyplayer.app.util.Dp;
import com.keyplayer.app.util.KeyAction;

/**
 * תפריט/בורר צף. כל המקשים מגיעים אליו מ-KeyDispatcher (↑↓ בוחרים, OK מאשר, Back/אפשרויות סוגרים),
 * ולכן אין תלות בפוקוס של המסך שמאחוריו. הבסיס לכל התפריטים והדיאלוגים בהמשך.
 *
 * שלב 9: יותר מ-MAX_VISIBLE פריטים (בורר רשימות, תפריט רשימה) = חלון נגלל של MAX_VISIBLE שורות,
 * ובכותרת המיקום "3/9". עד MAX_VISIBLE פריטים ההתנהגות זהה לקודם.
 */
public class OverlayMenu extends FrameLayout {
    public interface Listener {
        void onPick(int index);
        void onDismiss();
    }

    private static final int MAX_VISIBLE = 5;

    private final TextView[] rows;
    private final TextView titleView;
    private final String titleText;
    private final Listener listener;
    private int sel = 0;
    private int top = 0;
    private boolean dismissed = false;

    public static OverlayMenu show(ViewGroup host, String title, String[] labels, Listener l) {
        OverlayMenu m = new OverlayMenu(host.getContext(), title, labels, l);
        host.addView(m, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return m;
    }

    private OverlayMenu(Context c, String title, String[] labels, Listener l) {
        super(c);
        this.listener = l;
        this.titleText = title;
        setBackgroundColor(Theme.scrim);
        setClickable(true);

        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Theme.round(Theme.bg, 16));
        card.setPadding(Dp.px(8), Dp.px(8), Dp.px(8), Dp.px(8));

        titleView = new TextView(c);
        titleView.setText(title);
        titleView.setTextColor(Theme.accent);
        titleView.setTextSize(15);
        titleView.setSingleLine(true);
        titleView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        titleView.setPadding(Dp.px(8), Dp.px(4), Dp.px(8), Dp.px(8));
        card.addView(titleView);

        rows = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            TextView r = new TextView(c);
            r.setText(labels[i]);
            Theme.styleRow(r);
            r.setSingleLine(true);
            r.setEllipsize(android.text.TextUtils.TruncateAt.END);
            r.setFocusable(false); // הבחירה נשלטת ידנית (selected), לא בפוקוס
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(Dp.px(2), Dp.px(2), Dp.px(2), Dp.px(2));
            card.addView(r, lp);
            rows[i] = r;
        }

        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM);
        clp.setMargins(Dp.px(8), Dp.px(8), Dp.px(8), Dp.px(8));
        addView(card, clp);
        select(0);
    }

    private void select(int i) {
        sel = i;
        if (sel < top) top = sel;
        else if (sel >= top + MAX_VISIBLE) top = sel - MAX_VISIBLE + 1;
        for (int k = 0; k < rows.length; k++) {
            rows[k].setSelected(k == sel);
            rows[k].setVisibility(k >= top && k < top + MAX_VISIBLE ? View.VISIBLE : View.GONE);
        }
        if (rows.length > MAX_VISIBLE) {
            titleView.setText(titleText + "  " + (sel + 1) + "/" + rows.length);
        }
    }

    /** כל מקש שמגיע בזמן שהתפריט פתוח. */
    public void onAction(KeyAction a) {
        int n = rows.length;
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