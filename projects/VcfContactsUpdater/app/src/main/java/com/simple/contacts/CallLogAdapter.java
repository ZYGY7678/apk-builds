package com.simple.contacts;

import android.content.Context;
import android.database.Cursor;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.text.format.DateUtils;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CursorAdapter;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Date;
import java.util.Locale;

/** Recent calls list: one card per call (avatar, name, call type + duration, time + day). */
public class CallLogAdapter extends CursorAdapter {
    private static final int BLUE = 0xFF1E88E5;
    private static final int GRAY = 0xFF8A94A0;
    private static final int GREEN = 0xFF2E7D32;
    private static final int ORANGE = 0xFFEF6C00;
    private static final int PURPLE = 0xFF6A1B9A;
    private static final int RED = 0xFFC62828;
    private static final int TEXT = 0xFF1B2733;
    private static final int TEXT2 = 0xFF6B7785;
    private static final int PRIMARY = 0xFF1F4E79;

    static final int NUMBER = 1;
    static final int TYPE = 2;
    static final int DATE = 3;
    static final int DURATION = 4;
    static final int CACHED_NAME = 5;
    static final String[] PROJECTION = {"_id", "number", "type", "date", "duration", "name"};
    static final int TYPE_REJECTED = 5;
    static final int TYPE_BLOCKED = 6;

    private int lastAnimated = -1;

    private static final class Row {
        TextView avatar, name, detail, time, day;
    }

    CallLogAdapter(Context context) {
        super(context, (Cursor) null, 0);
    }

    static boolean isHidden(String number) {
        return number == null || number.length() == 0 || number.startsWith("-");
    }

    private static int dp(Context c, float v) {
        return (int) (c.getResources().getDisplayMetrics().density * v + 0.5f);
    }

    @Override
    public View newView(Context ctx, Cursor cursor, ViewGroup parent) {
        Row h = new Row();
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        row.setPadding(dp(ctx, 14f), dp(ctx, 10f), dp(ctx, 14f), dp(ctx, 10f));
        row.setMinimumHeight(dp(ctx, 76f));
        row.setLayoutParams(new android.widget.AbsListView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        h.avatar = new TextView(ctx);
        h.avatar.setGravity(Gravity.CENTER);
        h.avatar.setTextColor(0xFFFFFFFF);
        h.avatar.setTextSize(20f);
        h.avatar.setTypeface(null, 1);
        row.addView(h.avatar, new LinearLayout.LayoutParams(dp(ctx, 52f), dp(ctx, 52f)));

        LinearLayout mid = new LinearLayout(ctx);
        mid.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams midLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        midLp.setMargins(dp(ctx, 12f), 0, dp(ctx, 12f), 0);
        h.name = new TextView(ctx);
        h.name.setTextSize(18f);
        h.name.setTypeface(null, 1);
        h.name.setSingleLine(true);
        h.name.setEllipsize(TextUtils.TruncateAt.END);
        h.detail = new TextView(ctx);
        h.detail.setTextSize(14f);
        h.detail.setSingleLine(true);
        h.detail.setEllipsize(TextUtils.TruncateAt.END);
        mid.addView(h.name, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dLp.setMargins(0, dp(ctx, 2f), 0, 0);
        mid.addView(h.detail, dLp);
        row.addView(mid, midLp);

        LinearLayout side = new LinearLayout(ctx);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setGravity(Gravity.CENTER_HORIZONTAL);
        h.time = new TextView(ctx);
        h.time.setTextSize(15f);
        h.time.setTypeface(null, 1);
        h.time.setTextColor(TEXT);
        h.day = new TextView(ctx);
        h.day.setTextSize(12f);
        h.day.setTextColor(TEXT2);
        side.addView(h.time, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        side.addView(h.day, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(side, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        row.setTag(h);
        return row;
    }

    private static GradientDrawable card(Context c, int fill, int stroke, int strokeDp) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(c, 16f));
        g.setColor(fill);
        g.setStroke(dp(c, strokeDp), stroke);
        return g;
    }

    private static StateListDrawable background(Context c, boolean missed) {
        StateListDrawable s = new StateListDrawable();
        GradientDrawable hot = card(c, 0xFFDCE8F6, PRIMARY, 2);
        s.addState(new int[]{android.R.attr.state_pressed}, hot);
        s.addState(new int[]{android.R.attr.state_selected}, hot);
        s.addState(new int[]{android.R.attr.state_focused}, hot);
        s.addState(new int[]{}, missed ? card(c, 0xFFFFF4F4, 0xFFF3D0D0, 1) : card(c, 0xFFFFFFFF, 0xFFE3E8EE, 1));
        return s;
    }

    @Override
    public void bindView(View view, Context context, Cursor c) {
        String number = c.getString(NUMBER);
        int type = c.getInt(TYPE);
        long date = c.getLong(DATE);
        long duration = c.getLong(DURATION);
        String cached = c.getString(CACHED_NAME);
        boolean hidden = isHidden(number);
        ContactLookup.Info info = hidden ? ContactLookup.NONE : ContactLookup.find(context, number);
        String name;
        if (info.name != null) {
            name = info.name;
        } else if (cached != null && cached.length() > 0) {
            name = cached;
        } else {
            name = hidden ? context.getString(R.string.private_number) : number;
        }
        Row h = (Row) view.getTag();
        boolean missed = (type == 3);
        h.name.setText(name);
        h.name.setTextColor(missed ? RED : TEXT);
        Avatar.bind(h.avatar, name, info.thumb, 96);
        view.setBackground(background(context, missed));

        String label, glyph;
        int color;
        switch (type) {
            case 1:
                label = context.getString(R.string.t_incoming);
                color = GREEN;
                glyph = "↙";
                break;
            case 2:
                label = context.getString(R.string.t_outgoing);
                color = BLUE;
                glyph = "↗";
                break;
            case 3:
                label = context.getString(R.string.t_missed);
                color = RED;
                glyph = "✕";
                break;
            case 4:
                label = context.getString(R.string.t_voicemail);
                color = PURPLE;
                glyph = "●";
                break;
            case TYPE_REJECTED:
                label = context.getString(R.string.t_rejected);
                color = ORANGE;
                glyph = "×";
                break;
            case TYPE_BLOCKED:
                label = context.getString(R.string.t_blocked);
                color = GRAY;
                glyph = "⊘";
                break;
            default:
                label = "";
                color = GRAY;
                glyph = "•";
                break;
        }
        SpannableStringBuilder sb = new SpannableStringBuilder();
        sb.append(glyph).append("  ").append(label);
        if ((type == 1 || type == 2) && duration > 0) sb.append("  ·  ").append(formatDuration(duration));
        sb.setSpan(new ForegroundColorSpan(color), 0, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        h.detail.setText(sb);

        h.time.setText(DateFormat.getTimeFormat(context).format(new Date(date)));
        h.day.setText(dayLabel(context, date));

        int pos = c.getPosition();
        if (pos > lastAnimated) {
            lastAnimated = pos;
            Anim.listItem(view, pos);
        } else {
            Anim.listItem(view, 99);
        }
    }

    @Override
    public Cursor swapCursor(Cursor newCursor) {
        lastAnimated = -1;
        return super.swapCursor(newCursor);
    }

    private static String formatDuration(long s) {
        if (s >= 3600) {
            return String.format(Locale.US, "%d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60);
        }
        return String.format(Locale.US, "%d:%02d", s / 60, s % 60);
    }

    private static String dayLabel(Context c, long t) {
        if (DateUtils.isToday(t)) return "היום";
        if (DateUtils.isToday(86400000L + t)) return c.getString(R.string.yesterday);
        return DateFormat.format("dd/MM", t).toString();
    }
}