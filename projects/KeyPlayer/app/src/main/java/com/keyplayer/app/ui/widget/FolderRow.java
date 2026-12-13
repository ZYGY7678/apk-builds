package com.keyplayer.app.ui.widget;

import android.content.Context;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.keyplayer.app.data.FolderInfo;
import com.keyplayer.app.ui.Theme;
import com.keyplayer.app.util.Dp;
import com.keyplayer.app.util.Fmt;

/** שורת תיקייה (שלב 6): אייקון, שם, \"N תיקיות · M שירים · משך\", וכוכב לתיקייה מועדפת. רקע שקוף כמו SongRow. */
public class FolderRow extends LinearLayout {
    private final TextView name, info, star;

    public FolderRow(Context c) {
        super(c);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setMinimumHeight(Dp.px(50));
        setPadding(Dp.px(8), Dp.px(5), Dp.px(8), Dp.px(5));

        IconView icon = new IconView(c, IconView.FOLDER);
        icon.setColor(Theme.accent);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(Dp.px(26), Dp.px(26));
        ip.setMarginEnd(Dp.px(8));
        addView(icon, ip);

        LinearLayout texts = new LinearLayout(c);
        texts.setOrientation(VERTICAL);
        name = line(c, Theme.text, 14);
        info = line(c, Theme.dim, 11);
        texts.addView(name, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        texts.addView(info, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        star = new TextView(c);
        star.setText("\u2605");
        star.setTextColor(Theme.accent);
        star.setTextSize(16);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.setMarginStart(Dp.px(6));
        addView(star, sp);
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

    public static String describe(FolderInfo f) {
        return (f.subfolderCount > 0 ? Fmt.count(f.subfolderCount) + " תיקיות \u00B7 " : "")
                + Fmt.count(f.totalSongs) + " שירים \u00B7 " + Fmt.duration(f.totalDurationMs);
    }

    public void bind(FolderInfo f, String displayName) {
        name.setText(displayName);
        info.setText(describe(f));
        star.setVisibility(f.starred ? VISIBLE : GONE);
    }
}