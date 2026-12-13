package com.keyplayer.app.ui.widget;

import android.content.Context;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.keyplayer.app.ui.Theme;
import com.keyplayer.app.util.Dp;

/**
 * שלב 7: שורה כללית של שני טקסטים עם אייקון קו ו-⋯ (אמנים, מלחינים). רקע שקוף: מסגרת הפוקוס נצבעת
 * מאחורי השורה על ידי ה-selector של ה-ListView, כמו ב-SongRow.
 */
public class InfoRow extends LinearLayout {
    private final TextView title, sub;

    public InfoRow(Context c, int iconType) {
        super(c);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setMinimumHeight(Dp.px(50));
        setPadding(Dp.px(8), Dp.px(5), Dp.px(8), Dp.px(5));

        IconView icon = new IconView(c, iconType);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(Dp.px(24), Dp.px(24));
        ip.setMarginEnd(Dp.px(10));
        addView(icon, ip);

        LinearLayout texts = new LinearLayout(c);
        texts.setOrientation(VERTICAL);
        title = line(c, Theme.text, 14);
        sub = line(c, Theme.dim, 11);
        texts.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        texts.addView(sub, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView more = new TextView(c);
        more.setText("\u22EF");
        more.setTextColor(Theme.dim);
        more.setTextSize(16);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mp.setMarginStart(Dp.px(6));
        addView(more, mp);
    }

    private TextView line(Context c, int color, float sp) {
        TextView t = new TextView(c);
        t.setTextColor(color);
        t.setTextSize(sp);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setGravity(Gravity.START);
        return t;
    }

    public void bind(String titleText, String subText) {
        title.setText(titleText);
        sub.setText(subText);
    }
}
