package com.simple.contacts;

import android.content.Context;
import android.database.Cursor;
import android.graphics.drawable.GradientDrawable;
import android.text.format.DateFormat;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CursorAdapter;
import android.widget.TextView;
import com.simple.contacts.ContactLookup;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/* JADX INFO: Access modifiers changed from: package-private */
/* loaded from: classes.dex */
public class CallLogAdapter extends CursorAdapter {
    private static final int BLUE = -14725511;
    static final int CACHED_NAME = 5;
    static final int DATE = 3;
    static final int DURATION = 4;
    private static final int GRAY = -9734267;
    private static final int GREEN = -13730510;
    static final int NUMBER = 1;
    private static final int ORANGE = -1086464;
    static final String[] PROJECTION = {"_id", "number", "type", "date", "duration", "name"};
    private static final int PURPLE = -9823334;
    private static final int RED = -3790808;
    private static final int TEXT = -14997709;
    static final int TYPE = 2;
    static final int TYPE_BLOCKED = 6;
    static final int TYPE_REJECTED = 5;
    private final LayoutInflater inflater;
    private int lastAnimated;
    private final int dayHeaderId;

    /* JADX INFO: Access modifiers changed from: package-private */
    public CallLogAdapter(Context context) {
        super(context, (Cursor) null, 0);
        this.lastAnimated = -1;
        this.inflater = LayoutInflater.from(context);
        this.dayHeaderId = context.getResources().getIdentifier("day_header", "id", context.getPackageName());
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static boolean isHidden(String number) {
        return number == null || number.length() == 0 || number.startsWith("-");
    }

    @Override // android.widget.CursorAdapter
    public View newView(Context context, Cursor cursor, ViewGroup parent) {
        return this.inflater.inflate(R.layout.item_call, parent, false);
    }

    private static long dayOf(long t) {
        return (t + TimeZone.getDefault().getOffset(t)) / 86400000L;
    }

    private static String dayLabel(Context context, long t) {
        if (DateUtils.isToday(t)) {
            return "היום";
        }
        if (DateUtils.isToday(86400000 + t)) {
            return context.getString(R.string.yesterday);
        }
        return new SimpleDateFormat("EEEE, d.M.yyyy", Locale.getDefault()).format(new Date(t));
    }

    @Override // android.widget.CursorAdapter
    public void bindView(View view, Context context, Cursor c) {
        String name;
        String label;
        int color;
        String glyph;
        String number = c.getString(1);
        int type = c.getInt(2);
        long date = c.getLong(3);
        long duration = c.getLong(4);
        String cached = c.getString(5);
        int pos = c.getPosition();

        // ---- day header: shown on the first call of every day
        boolean showHeader = true;
        if (pos > 0 && c.moveToPosition(pos - 1)) {
            long prev = c.getLong(3);
            c.moveToPosition(pos);
            showHeader = dayOf(prev) != dayOf(date);
        } else {
            c.moveToPosition(pos);
        }
        TextView header = this.dayHeaderId != 0 ? (TextView) view.findViewById(this.dayHeaderId) : null;
        if (header != null) {
            if (showHeader) {
                header.setText(dayLabel(context, date));
                header.setVisibility(View.VISIBLE);
            } else {
                header.setVisibility(View.GONE);
            }
        }

        boolean hidden = isHidden(number);
        ContactLookup.Info info = hidden ? ContactLookup.NONE : ContactLookup.find(context, number);
        if (info.name != null) {
            name = info.name;
        } else if (cached == null || cached.length() <= 0) {
            name = hidden ? context.getString(R.string.private_number) : number;
        } else {
            name = cached;
        }
        TextView nameView = (TextView) view.findViewById(R.id.name);
        nameView.setText(name);
        nameView.setTextColor(type == 3 ? RED : TEXT);
        Avatar.bind((TextView) view.findViewById(R.id.avatar), name, info.thumb, 96);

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
                glyph = "!";
                break;
            case 4:
                label = context.getString(R.string.t_voicemail);
                color = PURPLE;
                glyph = "●";
                break;
            case 5:
                label = context.getString(R.string.t_rejected);
                color = ORANGE;
                glyph = "×";
                break;
            case 6:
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
        boolean answered = type == 1 || type == 2;
        if (answered && duration > 0) {
            label = label + "  ·  " + formatDuration(duration);
        }

        // ---- call-type badge: colored circle with a soft tinted background
        TextView typeIcon = (TextView) view.findViewById(R.id.type_icon);
        GradientDrawable iconBg = new GradientDrawable();
        iconBg.setShape(GradientDrawable.OVAL);
        iconBg.setColor((color & 0x00FFFFFF) | 0x26000000);
        typeIcon.setBackgroundDrawable(iconBg);
        typeIcon.setText(glyph);
        typeIcon.setTextColor(color);

        TextView detail = (TextView) view.findViewById(R.id.detail);
        detail.setText(label);
        detail.setTextColor(color);

        ((TextView) view.findViewById(R.id.time)).setText(DateFormat.getTimeFormat(context).format(new Date(date)));

        if (pos > this.lastAnimated) {
            this.lastAnimated = pos;
            Anim.listItem(view, pos);
        } else {
            Anim.listItem(view, 99);
        }
    }

    @Override // android.widget.CursorAdapter
    public Cursor swapCursor(Cursor newCursor) {
        this.lastAnimated = -1;
        return super.swapCursor(newCursor);
    }

    private static String formatDuration(long s) {
        return s >= 3600 ? String.format(Locale.US, "%d:%02d:%02d", Long.valueOf(s / 3600), Long.valueOf((s % 3600) / 60), Long.valueOf(s % 60)) : String.format(Locale.US, "%d:%02d", Long.valueOf(s / 60), Long.valueOf(s % 60));
    }
}