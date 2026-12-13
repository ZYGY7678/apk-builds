package com.keyplayer.app.ui;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * מסך ריק זמני לכל כרטיסייה בשלב 1. מכיל 3 שורות בדיקה כדי לוודא שהפוקוס, OK, OK ארוך,
 * הגלילה וזכירת הפוקוס עובדים. כל שלב מחליף את המסך שלו ב-MainActivity.createScreen().
 */
public class PlaceholderScreen extends BaseScreen {

    public PlaceholderScreen(Context c, Tab tab, final MainActivity host) {
        super(c, tab);

        ScrollView sv = new ScrollView(c);
        sv.setFocusable(false);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);

        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(8), dp(6), dp(8), dp(6));

        TextView empty = new TextView(c);
        empty.setText("ריק · ייבנה בשלב " + tab.stage);
        empty.setTextColor(Theme.dim);
        empty.setTextSize(13);
        empty.setPadding(dp(6), dp(4), dp(6), dp(8));
        col.addView(empty);

        for (int i = 1; i <= 3; i++) {
            final String name = "פריט בדיקה " + i;
            TextView row = new TextView(c);
            row.setText(name);
            Theme.styleRow(row);
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { host.showHint("OK · " + name); }
            });
            row.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    host.showHint("OK ארוך · " + name);
                    return true;
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(dp(2), dp(3), dp(2), dp(3));
            col.addView(row, lp);
        }

        sv.addView(col, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    @Override
    public String softCenter() { return "בחר"; }

    private int dp(float v) { return com.keyplayer.app.util.Dp.px(v); }
}