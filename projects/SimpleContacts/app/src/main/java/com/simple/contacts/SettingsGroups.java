package com.simple.contacts;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.viewpager.widget.PagerAdapter;
import androidx.viewpager.widget.ViewPager;
import java.util.ArrayList;
import java.util.List;

/**
 * Settings categories as swipeable pages (left / right), with a title bar,
 * arrows and a page indicator. Replaces the old "grid of tiles" screen.
 */
public class SettingsGroups {
    private static final int PRIMARY = 0xFF1F4E79;
    private static final int DOT_OFF = 0xFFC5D0DC;

    private static class Group {
        String title;
        final List<View> views = new ArrayList<View>();

        Group(String title) {
            this.title = title;
        }
    }

    private final Activity act;
    private final List<Group> groups = new ArrayList<Group>();
    private final List<View> pages = new ArrayList<View>();
    private final List<View> dots = new ArrayList<View>();
    private boolean rtl;
    private ViewPager pager;
    private TextView titleView;
    private TextView prevArrow;
    private TextView nextArrow;

    private SettingsGroups(Activity activity) {
        this.act = activity;
    }

    public static void apply(Activity activity) {
        try {
            new SettingsGroups(activity).install();
        } catch (Exception e) {
            // keep the plain (ungrouped) settings screen if anything goes wrong
        }
    }

    public static boolean onBack(Activity activity) {
        return false;
    }

    private int dp(float v) {
        return (int) ((act.getResources().getDisplayMetrics().density * v) + 0.5f);
    }

    private static String mapTitle(String s) {
        if (s == null) {
            return null;
        }
        if (s.startsWith("הצג (")) {
            return "הצג ספרות";
        }
        if (s.equals("מסך שיחה")) {
            return "עיצוב מסך שיחה";
        }
        if (s.equals("מקשים וצלילים") || s.equals("רשימת אנשי קשר") || s.equals("כללי")) {
            return s;
        }
        return null;
    }

    private static boolean hasText(View v, String prefix) {
        if (v instanceof TextView) {
            CharSequence t = ((TextView) v).getText();
            return t != null && t.toString().startsWith(prefix);
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                if (hasText(g.getChildAt(i), prefix)) {
                    return true;
                }
            }
        }
        return false;
    }

    private TextView tile(String text, View.OnClickListener l) {
        TextView t = new TextView(act);
        t.setText(text);
        t.setTextSize(17.0f);
        t.setTypeface(null, 1);
        t.setTextColor(Color.parseColor("#1B2733"));
        t.setGravity(Gravity.CENTER);
        int p = dp(10.0f);
        t.setPadding(p, p, p, p);
        t.setMinHeight(dp(64.0f));
        t.setFocusable(true);
        t.setClickable(true);
        t.setBackgroundResource(R.drawable.btn_neutral);
        t.setOnClickListener(l);
        return t;
    }

    private void install() {
        ViewGroup content = (ViewGroup) act.findViewById(android.R.id.content);
        ViewGroup root = (ViewGroup) content.getChildAt(0);
        ScrollView oldScroll = (ScrollView) root.getChildAt(1);
        LinearLayout box = (LinearLayout) oldScroll.getChildAt(0);

        // ---- split the flat list into categories (same rules as before)
        Group cur = new Group("הצג ספרות");
        groups.add(cur);
        boolean first = true;
        List<View> children = new ArrayList<View>();
        for (int i = 0; i < box.getChildCount(); i++) {
            children.add(box.getChildAt(i));
        }
        for (View v : children) {
            String mapped = (v instanceof TextView) ? mapTitle(((TextView) v).getText().toString()) : null;
            if (mapped != null) {
                if (first && cur.views.isEmpty()) {
                    cur.title = mapped;
                } else {
                    cur = new Group(mapped);
                    groups.add(cur);
                }
                first = false;
            } else {
                if (hasText(v, "אנימציות בממשק")) {
                    cur = new Group("אנימציות ותצוגה בשיחה");
                    groups.add(cur);
                }
                cur.views.add(v);
                first = false;
            }
        }

        // ---- export / import tiles go at the top of the last category
        Group last = groups.get(groups.size() - 1);
        final Activity a = act;
        LinearLayout tiles = new LinearLayout(act);
        tiles.setOrientation(LinearLayout.HORIZONTAL);
        TextView exp = tile("ייצוא הגדרות", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                SettingsBackup.exportSettings(a);
            }
        });
        TextView imp = tile("ייבוא הגדרות", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                SettingsBackup.importSettings(a);
            }
        });
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        tp.setMargins(dp(3.0f), 0, dp(3.0f), 0);
        tiles.addView(exp, tp);
        tiles.addView(imp, tp);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
        tlp.setMargins(0, dp(8.0f), 0, 0);
        tiles.setLayoutParams(tlp);
        last.views.add(0, tiles);

        for (int i = groups.size() - 1; i >= 0; i--) {
            if (groups.get(i).views.isEmpty()) {
                groups.remove(i);
            }
        }
        final int n = groups.size();
        if (n == 0) {
            return;
        }

        box.removeAllViews();
        rtl = act.getResources().getConfiguration().getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;

        // ---- one scrollable page per category
        for (int i = 0; i < n; i++) {
            ScrollView sv = new ScrollView(act);
            sv.setLayoutDirection(View.LAYOUT_DIRECTION_LOCALE);
            LinearLayout col = new LinearLayout(act);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(dp(12.0f), dp(4.0f), dp(12.0f), dp(24.0f));
            for (View v : groups.get(i).views) {
                ViewGroup.LayoutParams lp = v.getLayoutParams();
                if (lp == null) {
                    col.addView(v);
                } else {
                    col.addView(v, lp);
                }
            }
            sv.addView(col, new ViewGroup.LayoutParams(-1, -2));
            pages.add(sv);
        }

        // ---- title bar:  <  category  >
        LinearLayout bar = new LinearLayout(act);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        GradientDrawable barBg = new GradientDrawable();
        barBg.setColor(0xFFE8F0F8);
        barBg.setCornerRadius(dp(26.0f));
        bar.setBackgroundDrawable(barBg);
        prevArrow = arrow("‹", -1);
        nextArrow = arrow("›", 1);
        titleView = new TextView(act);
        titleView.setTextSize(18.0f);
        titleView.setTypeface(null, 1);
        titleView.setTextColor(PRIMARY);
        titleView.setGravity(Gravity.CENTER);
        titleView.setSingleLine(true);
        titleView.setLayoutDirection(View.LAYOUT_DIRECTION_LOCALE);
        titleView.setClickable(true);
        titleView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                chooseCategory();
            }
        });
        bar.addView(prevArrow, new LinearLayout.LayoutParams(dp(48.0f), dp(48.0f)));
        bar.addView(titleView, new LinearLayout.LayoutParams(0, dp(48.0f), 1.0f));
        bar.addView(nextArrow, new LinearLayout.LayoutParams(dp(48.0f), dp(48.0f)));

        // ---- page indicator
        LinearLayout dotRow = new LinearLayout(act);
        dotRow.setOrientation(LinearLayout.HORIZONTAL);
        dotRow.setGravity(Gravity.CENTER);
        dotRow.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        for (int p = 0; p < n; p++) {
            View d = new View(act);
            dots.add(d);
            LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(dp(8.0f), dp(8.0f));
            dl.setMargins(dp(3.0f), 0, dp(3.0f), 0);
            dotRow.addView(d, dl);
        }

        // ---- pager (always left-to-right internally; order is mirrored for RTL)
        pager = new ViewPager(act);
        pager.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        pager.setOffscreenPageLimit(n);
        pager.setAdapter(new PagerAdapter() {
            @Override
            public int getCount() {
                return pages.size();
            }

            @Override
            public boolean isViewFromObject(View view, Object object) {
                return view == object;
            }

            @Override
            public Object instantiateItem(ViewGroup container, int position) {
                View v = pages.get(position);
                if (v.getParent() == null) {
                    container.addView(v);
                }
                return v;
            }

            @Override
            public void destroyItem(ViewGroup container, int position, Object object) {
                container.removeView((View) object);
            }
        });
        pager.addOnPageChangeListener(new ViewPager.SimpleOnPageChangeListener() {
            @Override
            public void onPageSelected(int position) {
                onSelected(position);
                pages.get(position).requestFocus();
            }
        });

        LinearLayout wrap = new LinearLayout(act);
        wrap.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, -2);
        bl.setMargins(dp(12.0f), dp(10.0f), dp(12.0f), dp(4.0f));
        wrap.addView(bar, bl);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, -2);
        dlp.setMargins(0, dp(2.0f), 0, dp(4.0f));
        wrap.addView(dotRow, dlp);
        wrap.addView(pager, new LinearLayout.LayoutParams(-1, 0, 1.0f));

        root.removeViewAt(1);
        root.addView(wrap, 1, new LinearLayout.LayoutParams(-1, 0, 1.0f));

        int start = posOf(0);
        pager.setCurrentItem(start, false);
        onSelected(start);
        pages.get(start).requestFocus();
    }

    /** category index  <->  pager position (mirrored when the UI is right-to-left). */
    private int posOf(int index) {
        return rtl ? (groups.size() - 1 - index) : index;
    }

    private TextView arrow(String glyph, final int dir) {
        TextView t = new TextView(act);
        t.setText(glyph);
        t.setTextSize(30.0f);
        t.setTypeface(null, 1);
        t.setTextColor(PRIMARY);
        t.setGravity(Gravity.CENTER);
        t.setClickable(true);
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int target = pager.getCurrentItem() + dir;
                if (target >= 0 && target < groups.size()) {
                    pager.setCurrentItem(target, true);
                }
            }
        });
        return t;
    }

    private void onSelected(int position) {
        int index = posOf(position);
        titleView.setText(groups.get(index).title);
        prevArrow.setVisibility(position > 0 ? View.VISIBLE : View.INVISIBLE);
        nextArrow.setVisibility(position < groups.size() - 1 ? View.VISIBLE : View.INVISIBLE);
        for (int p = 0; p < dots.size(); p++) {
            View d = dots.get(p);
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(4.0f));
            g.setColor(p == position ? PRIMARY : DOT_OFF);
            d.setBackgroundDrawable(g);
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) d.getLayoutParams();
            lp.width = p == position ? dp(20.0f) : dp(8.0f);
            d.setLayoutParams(lp);
        }
    }

    private void chooseCategory() {
        String[] names = new String[groups.size()];
        for (int i = 0; i < names.length; i++) {
            names[i] = groups.get(i).title;
        }
        new AlertDialog.Builder(act).setItems(names, new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface d, int which) {
                pager.setCurrentItem(posOf(which), true);
            }
        }).show();
    }
}