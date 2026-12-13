package com.simple.contacts;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** בניית רכיבי מסך בקוד (למסכי הגדרות ועריכה). */
final class Ui {
    private Ui() {}

    static int dp(Context c, float v) {
        return Prefs.dp(c, v);
    }

    static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    static LinearLayout.LayoutParams margins(LinearLayout.LayoutParams p, int l, int t, int r, int b) {
        p.setMargins(l, t, r, b);
        return p;
    }

    static LinearLayout vertical(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout horizontal(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    /** כותרת עליונה בצבע הראשי. */
    static TextView header(Context c, String text) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextColor(0xFFFFFFFF);
        t.setTextSize(22);
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        t.setBackgroundColor(c.getResources().getColor(R.color.primary));
        int p = dp(c, 14);
        t.setPadding(p, p, p, p);
        return t;
    }

    static TextView section(Context c, String text) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextColor(c.getResources().getColor(R.color.primary));
        t.setTextSize(16);
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        t.setPadding(dp(c, 4), dp(c, 18), dp(c, 4), dp(c, 6));
        return t;
    }

    static TextView label(Context c, String text) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextColor(c.getResources().getColor(R.color.text_secondary));
        t.setTextSize(14);
        t.setPadding(dp(c, 4), dp(c, 10), dp(c, 4), dp(c, 2));
        return t;
    }

    static TextView button(Context c, String text, int bgRes, int textColor) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextColor(textColor);
        t.setTextSize(18);
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        t.setGravity(Gravity.CENTER);
        t.setBackgroundResource(bgRes);
        t.setClickable(true);
        t.setFocusable(true);
        int p = dp(c, 14);
        t.setPadding(p, p, p, p);
        return t;
    }

    static EditText edit(Context c, String hint, int inputType, boolean multiline) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setInputType(inputType | (multiline ? android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE : 0));
        if (!multiline) e.setSingleLine(true);
        else e.setMinLines(3);
        e.setBackgroundResource(R.drawable.bg_search);
        e.setTextColor(c.getResources().getColor(R.color.text));
        e.setHintTextColor(c.getResources().getColor(R.color.text_secondary));
        e.setTextSize(18);
        int p = dp(c, 10);
        e.setPadding(p, p, p, p);
        if (multiline) e.setGravity(Gravity.TOP);
        return e;
    }

    /** שורת הגדרה: כותרת + ערך נוכחי. */
    static LinearLayout settingRow(Context c, String title, TextView[] valueOut) {
        LinearLayout row = vertical(c);
        row.setBackgroundResource(R.drawable.btn_neutral);
        row.setClickable(true);
        row.setFocusable(true);
        int p = dp(c, 12);
        row.setPadding(p, p, p, p);
        TextView t = new TextView(c);
        t.setText(title);
        t.setTextColor(c.getResources().getColor(R.color.text));
        t.setTextSize(18);
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        TextView v = new TextView(c);
        v.setTextColor(c.getResources().getColor(R.color.text_secondary));
        v.setTextSize(14);
        row.addView(t, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(v, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        valueOut[0] = v;
        return row;
    }

    static void gap(LinearLayout parent, int dpSize) {
        View v = new View(parent.getContext());
        parent.addView(v, lp(1, dp(parent.getContext(), dpSize)));
    }
}