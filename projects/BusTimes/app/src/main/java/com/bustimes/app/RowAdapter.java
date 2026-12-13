package com.bustimes.app;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;

/** Draws the rows of a screen. */
public final class RowAdapter extends BaseAdapter {
    public static final int BG = 0xFF0B0F14, TEXT = 0xFFFFFFFF, SUB = 0xFF9AA5B1, ACCENT = 0xFF3DDC97,
            SELECT = 0xFF16342B, NOTE = 0xFFFFC857, SECTION_BG = 0xFF1B232B, ON_BG = 0xFF123B52;

    private final Context ctx;
    private final float density;
    private ArrayList<Row> rows = new ArrayList<Row>();

    public RowAdapter(Context c) {
        ctx = c;
        density = c.getResources().getDisplayMetrics().density;
    }

    public void setRows(ArrayList<Row> r) {
        rows = r;
        notifyDataSetChanged();
    }

    int dp(int v) {
        return (int) (v * density + 0.5f);
    }

    @Override
    public int getCount() {
        return rows.size();
    }

    @Override
    public Object getItem(int i) {
        return rows.get(i);
    }

    @Override
    public long getItemId(int i) {
        return i;
    }

    @Override
    public boolean areAllItemsEnabled() {
        return false;
    }

    @Override
    public boolean isEnabled(int i) {
        return rows.get(i).kind != Row.SECTION;
    }

    private TextView tv(float sp, int color, boolean bold) {
        TextView t = new TextView(ctx);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        return t;
    }

    TextView badge(String text, int rgb, float sp) {
        TextView b = new TextView(ctx);
        b.setText(text);
        b.setTextSize(sp);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(Color.WHITE);
        b.setGravity(Gravity.CENTER);
        b.setSingleLine(true);
        b.setPadding(dp(5), dp(2), dp(5), dp(2));
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFF000000 | rgb);
        g.setCornerRadius(dp(4));
        b.setBackgroundDrawable(g);
        return b;
    }

    @Override
    public View getView(int position, View convert, ViewGroup parent) {
        Row r = rows.get(position);
        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.HORIZONTAL);
        root.setGravity(Gravity.CENTER_VERTICAL);
        root.setPadding(dp(8), dp(6), dp(8), dp(6));

        if (r.kind == Row.SECTION) {
            root.setBackgroundColor(SECTION_BG);
            TextView t = tv(13, ACCENT, true);
            t.setText(r.a == null ? "" : r.a);
            root.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (r.a == null || r.a.length() == 0) root.setPadding(dp(8), dp(2), dp(8), dp(2));
            return root;
        }
        if (r.on) root.setBackgroundColor(ON_BG);

        if (r.kind == Row.STOP || r.kind == Row.STOP_END) {
            TextView mark = tv(16, r.on ? ACCENT : SUB, true);
            mark.setText(r.pos == 1 ? "\u2022" : "\u25CF");
            mark.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(dp(20), ViewGroup.LayoutParams.WRAP_CONTENT);
            root.addView(mark, mp);
        }
        if (r.badge != null && r.badge.length() > 0) {
            TextView b = badge(r.badge, r.badgeCol, 15);
            b.setMinWidth(dp(42));
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            bp.setMargins(0, 0, dp(8), 0);
            root.addView(b, bp);
        }

        LinearLayout mid = new LinearLayout(ctx);
        mid.setOrientation(LinearLayout.VERTICAL);
        if (r.a != null) {
            TextView a = tv(r.kind == Row.FIELD || r.kind == Row.BUTTON ? 17 : 16, r.kind == Row.BUTTON ? ACCENT : TEXT,
                    r.kind != Row.NORMAL || r.badge != null);
            a.setText(r.a);
            mid.addView(a);
        }
        if (r.kind == Row.JOURNEY && r.names != null && r.names.length > 0) {
            LinearLayout chips = new LinearLayout(ctx);
            chips.setOrientation(LinearLayout.HORIZONTAL);
            for (int i = 0; i < r.names.length; i++) {
                TextView c = badge(r.names[i], r.badges[i], 13);
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                cp.setMargins(0, dp(3), dp(4), dp(1));
                chips.addView(c, cp);
            }
            mid.addView(chips);
        }
        if (r.b != null && r.b.length() > 0) {
            TextView b = tv(12, SUB, false);
            b.setText(r.b);
            mid.addView(b);
        }
        root.addView(mid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (r.end != null || r.endSub != null) {
            LinearLayout e = new LinearLayout(ctx);
            e.setOrientation(LinearLayout.VERTICAL);
            e.setGravity(Gravity.END);
            if (r.end != null) {
                TextView t = tv(15, ACCENT, true);
                t.setText(r.end);
                e.addView(t);
            }
            if (r.endSub != null) {
                TextView t = tv(11, SUB, false);
                t.setText(r.endSub);
                e.addView(t);
            }
            LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            ep.setMargins(dp(6), 0, 0, 0);
            root.addView(e, ep);
        }
        return root;
    }
}