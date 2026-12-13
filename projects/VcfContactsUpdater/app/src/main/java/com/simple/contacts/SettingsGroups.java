package com.simple.contacts;

import android.app.Activity;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.view.animation.AnimationSet;
import android.view.animation.TranslateAnimation;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Settings categories: a grid of category tiles, and inside a category a strip of category chips.
 * Swiping the screen left/right moves to the next/previous category.
 */
public class SettingsGroups {
    private static final String PKG = "com.simple.contacts";
    private static final int PRIMARY = 0xFF1F4E79;

    private static LinearLayout box;
    private static final List<Group> groups = new ArrayList<Group>();
    private static TextView header;
    private static CharSequence headerOrig;
    private static boolean inGroup;
    private static ScrollView scroll;
    private static int current = -1;
    private static HorizontalScrollView chipsScroll;

    // swipe tracking
    private static float downX, downY;
    private static long downT;
    private static boolean tracking, downInChips;

    private static class Group {
        String title;
        final List<View> views = new ArrayList<View>();

        Group(String title) {
            this.title = title;
        }
    }

    private static int dp(Activity a, float v) {
        return (int) (a.getResources().getDisplayMetrics().density * v + 0.5f);
    }

    private static String mapTitle(String s) {
        if (s == null) return null;
        if (s.startsWith("הצג (")) return "הצג ספרות";
        if (s.equals("מסך שיחה")) return "עיצוב מסך שיחה";
        if (s.equals("מקשים וצלילים") || s.equals("רשימת אנשי קשר") || s.equals("כללי")) return s;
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
                if (hasText(g.getChildAt(i), prefix)) return true;
            }
        }
        return false;
    }

    public static void apply(final Activity activity) {
        try {
            groups.clear();
            inGroup = false;
            current = -1;
            chipsScroll = null;
            ViewGroup root = (ViewGroup) ((ViewGroup) activity.findViewById(android.R.id.content)).getChildAt(0);
            header = (TextView) root.getChildAt(0);
            headerOrig = header.getText();
            scroll = (ScrollView) root.getChildAt(1);
            box = (LinearLayout) scroll.getChildAt(0);

            Group g = new Group("הצג ספרות");
            groups.add(g);
            List<View> children = new ArrayList<View>();
            for (int i = 0; i < box.getChildCount(); i++) children.add(box.getChildAt(i));
            boolean first = true;
            for (View v : children) {
                String mapped = (v instanceof TextView) ? mapTitle(((TextView) v).getText().toString()) : null;
                if (mapped != null) {
                    if (first && g.views.isEmpty()) {
                        g.title = mapped;
                    } else {
                        g = new Group(mapped);
                        groups.add(g);
                    }
                    first = false;
                } else {
                    if (hasText(v, "אנימציות בממשק")) {
                        g = new Group("אנימציות ותצוגה בשיחה");
                        groups.add(g);
                    }
                    g.views.add(v);
                    first = false;
                }
            }

            Group last = groups.get(groups.size() - 1);
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            TextView exp = tile(activity, "ייצוא הגדרות", new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    SettingsBackup.exportSettings(activity);
                }
            });
            TextView imp = tile(activity, "ייבוא הגדרות", new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    SettingsBackup.importSettings(activity);
                }
            });
            exp.setMinHeight(dp(activity, 64f));
            imp.setMinHeight(dp(activity, 64f));
            exp.setTextSize(17f);
            imp.setTextSize(17f);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(dp(activity, 3f), 0, dp(activity, 3f), 0);
            row.addView(exp, lp);
            row.addView(imp, lp);
            LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp2.setMargins(0, dp(activity, 8f), 0, 0);
            row.setLayoutParams(lp2);
            last.views.add(0, row);

            for (int i = groups.size() - 1; i >= 0; i--) {
                if (groups.get(i).views.isEmpty()) groups.remove(i);
            }
            showGrid(activity);
        } catch (Exception e) {
            // leave the plain settings screen untouched if anything is unexpected
        }
    }

    private static TextView tile(Activity a, String text, View.OnClickListener click) {
        TextView t = new TextView(a);
        t.setText(text);
        t.setTextSize(20f);
        t.setTypeface(null, 1);
        t.setTextColor(android.graphics.Color.parseColor("#1B2733"));
        t.setGravity(17);
        int p = dp(a, 10f);
        t.setPadding(p, p, p, p);
        t.setMinHeight(dp(a, 96f));
        t.setFocusable(true);
        t.setClickable(true);
        int id = a.getResources().getIdentifier("btn_neutral", "drawable", PKG);
        if (id != 0) t.setBackgroundResource(id);
        t.setOnClickListener(click);
        return t;
    }

    private static void showGrid(final Activity activity) {
        inGroup = false;
        current = -1;
        chipsScroll = null;
        header.setText(headerOrig);
        box.removeAllViews();
        int m = dp(activity, 6f);
        TextView firstTile = null;
        for (int i = 0; i < groups.size(); i += 2) {
            LinearLayout line = new LinearLayout(activity);
            line.setOrientation(LinearLayout.HORIZONTAL);
            for (int j = i; j < i + 2; j++) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                lp.setMargins(m, m, m, m);
                if (j < groups.size()) {
                    final Group g = groups.get(j);
                    TextView t = tile(activity, g.title, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            showGroup(activity, g, 0);
                        }
                    });
                    if (firstTile == null) firstTile = t;
                    line.addView(t, lp);
                } else {
                    View spacer = new View(activity);
                    spacer.setVisibility(View.INVISIBLE);
                    line.addView(spacer, lp);
                }
            }
            box.addView(line, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        scroll.scrollTo(0, 0);
        if (firstTile != null) firstTile.requestFocus();
    }

    /** dir: +1 = came from the next category, -1 = from the previous one, 0 = no animation. */
    private static void showGroup(final Activity activity, Group group, int dir) {
        inGroup = true;
        current = groups.indexOf(group);
        header.setText(group.title + "   " + (current + 1) + "/" + groups.size());
        box.removeAllViews();

        // category chips: tap to jump, swipe anywhere else to move between categories
        HorizontalScrollView hs = new HorizontalScrollView(activity);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        LinearLayout strip = new LinearLayout(activity);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        View selected = null;
        for (int i = 0; i < groups.size(); i++) {
            final Group g = groups.get(i);
            boolean on = (i == current);
            TextView chip = new TextView(activity);
            chip.setText(g.title);
            chip.setTextSize(15f);
            chip.setTypeface(null, 1);
            chip.setGravity(17);
            chip.setSingleLine(true);
            chip.setPadding(dp(activity, 14f), dp(activity, 8f), dp(activity, 14f), dp(activity, 8f));
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(activity, 20f));
            bg.setColor(on ? PRIMARY : 0xFFE3E8EE);
            chip.setBackground(bg);
            chip.setTextColor(on ? 0xFFFFFFFF : 0xFF3C4A5A);
            final int target = i;
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (target != current) showGroup(activity, g, target > current ? 1 : -1);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(dp(activity, 3f), 0, dp(activity, 3f), 0);
            strip.addView(chip, lp);
            if (on) selected = chip;
        }
        hs.addView(strip);
        chipsScroll = hs;
        LinearLayout.LayoutParams hsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hsLp.setMargins(0, dp(activity, 8f), 0, dp(activity, 8f));
        box.addView(hs, hsLp);
        final View sel = selected;
        if (sel != null) {
            hs.post(new Runnable() {
                @Override
                public void run() {
                    chipsScroll.scrollTo(Math.max(0, sel.getLeft() - dp(activity, 60f)), 0);
                }
            });
        }

        LinearLayout.LayoutParams back = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        back.setMargins(0, 0, 0, dp(activity, 8f));
        TextView backTile = tile(activity, "חזרה לקטגוריות", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showGrid(activity);
            }
        });
        backTile.setMinHeight(dp(activity, 52f));
        backTile.setTextSize(17f);
        box.addView(backTile, back);

        for (View v : group.views) {
            ViewGroup.LayoutParams lp = v.getLayoutParams();
            if (lp == null) box.addView(v);
            else box.addView(v, lp);
        }
        scroll.scrollTo(0, 0);

        if (dir != 0 && Anim.enabled(activity)) {
            float w = dp(activity, 70f) * dir;
            AnimationSet set = new AnimationSet(true);
            set.addAnimation(new TranslateAnimation(Animation.ABSOLUTE, w, Animation.ABSOLUTE, 0f,
                    Animation.ABSOLUTE, 0f, Animation.ABSOLUTE, 0f));
            set.addAnimation(new AlphaAnimation(0.2f, 1f));
            set.setDuration(180);
            scroll.startAnimation(set);
        }
    }

    public static boolean onBack(Activity activity) {
        if (!inGroup || box == null) return false;
        showGrid(activity);
        return true;
    }

    /**
     * Called for every touch event of the settings screen.
     * A mostly-horizontal swipe inside a category moves to the next / previous category.
     * Returns true when the event was consumed.
     */
    public static boolean swipe(Activity a, MotionEvent ev) {
        if (!inGroup || box == null || groups.isEmpty()) {
            tracking = false;
            return false;
        }
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = ev.getRawX();
                downY = ev.getRawY();
                downT = ev.getEventTime();
                tracking = true;
                downInChips = false;
                if (chipsScroll != null) {
                    Rect r = new Rect();
                    if (chipsScroll.getGlobalVisibleRect(r) && r.contains((int) downX, (int) downY)) {
                        downInChips = true;
                    }
                }
                return false;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_CANCEL:
                tracking = false;
                return false;
            case MotionEvent.ACTION_UP:
                if (!tracking || downInChips) {
                    tracking = false;
                    return false;
                }
                tracking = false;
                float dx = ev.getRawX() - downX;
                float dy = ev.getRawY() - downY;
                if (Math.abs(dx) < dp(a, 72f) || Math.abs(dx) < 2f * Math.abs(dy)) return false;
                if (ev.getEventTime() - downT > 800) return false;
                // cancel the touch in the rows so that the swipe never toggles a setting
                MotionEvent cancel = MotionEvent.obtain(ev);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                a.getWindow().superDispatchTouchEvent(cancel);
                cancel.recycle();
                int next = current + (dx < 0 ? 1 : -1);
                if (next >= 0 && next < groups.size()) {
                    showGroup(a, groups.get(next), dx < 0 ? 1 : -1);
                }
                return true;
            default:
                return false;
        }
    }
}