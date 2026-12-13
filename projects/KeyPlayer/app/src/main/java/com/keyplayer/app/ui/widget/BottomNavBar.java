package com.keyplayer.app.ui.widget;

import android.content.Context;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import com.keyplayer.app.ui.Theme;
import com.keyplayer.app.ui.Tab;
import com.keyplayer.app.util.Dp;

/**
 * הפס התחתון עם 9 האייקונים. אינו ניתן לפוקוס בכוונה:
 * המעבר בין הכרטיסיות נעשה ב-←→ דרך KeyDispatcher, כך שאין מלכודת פוקוס.
 */
public class BottomNavBar extends LinearLayout {
    private final FrameLayout[] cells;
    private final IconView[] icons;

    public BottomNavBar(Context c) {
        super(c);
        setOrientation(HORIZONTAL);
        setBackgroundColor(Theme.surface);
        Tab[] tabs = Tab.values();
        cells = new FrameLayout[tabs.length];
        icons = new IconView[tabs.length];
        for (int i = 0; i < tabs.length; i++) {
            FrameLayout cell = new FrameLayout(c);
            IconView icon = new IconView(c, tabs[i].icon);
            cell.addView(icon, new FrameLayout.LayoutParams(Dp.px(20), Dp.px(20), Gravity.CENTER));
            LayoutParams lp = new LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            lp.setMargins(Dp.px(1), Dp.px(4), Dp.px(1), Dp.px(4));
            addView(cell, lp);
            cells[i] = cell;
            icons[i] = icon;
        }
    }

    public void select(int index) {
        for (int i = 0; i < cells.length; i++) {
            boolean sel = (i == index);
            cells[i].setBackground(sel ? Theme.round(Theme.focusFill, 10) : null);
            icons[i].setColor(sel ? Theme.accent : Theme.dim);
        }
    }
}