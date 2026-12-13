package com.smsgroups.app.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import com.smsgroups.app.R;
import com.smsgroups.app.model.AiMessage;
import com.smsgroups.app.util.TimeUtil;

import java.util.ArrayList;
import java.util.List;

/** Renders the AI conversation using the same bubble look as regular SMS threads. */
public class AiChatAdapter extends BaseAdapter {
    private static final int TYPE_IN = 0;
    private static final int TYPE_OUT = 1;

    private final Context ctx;
    private final LayoutInflater inflater;
    private final boolean dark;
    private final int maxBubbleWidth;
    private final String aiName;

    private List<AiMessage> items = new ArrayList<>();

    public AiChatAdapter(Context ctx, boolean dark, String aiName) {
        this.ctx = ctx;
        this.inflater = LayoutInflater.from(ctx);
        this.dark = dark;
        this.aiName = aiName;
        int screen = ctx.getResources().getDisplayMetrics().widthPixels;
        this.maxBubbleWidth = (int) (screen * 0.74f);
    }

    public void setData(List<AiMessage> msgs) {
        this.items = msgs != null ? msgs : new ArrayList<AiMessage>();
        notifyDataSetChanged();
    }

    @Override public int getCount() { return items.size(); }
    @Override public AiMessage getItem(int position) { return items.get(position); }
    @Override public long getItemId(int position) { return items.get(position).id; }

    @Override public int getViewTypeCount() { return 2; }
    @Override public int getItemViewType(int position) {
        return items.get(position).out ? TYPE_OUT : TYPE_IN;
    }

    @Override public View getView(int position, View convertView, ViewGroup parent) {
        AiMessage m = items.get(position);
        boolean out = m.out;
        View v = convertView;
        Holder h;
        if (v == null) {
            v = inflater.inflate(out ? R.layout.item_msg_out : R.layout.item_msg_in, parent, false);
            h = new Holder();
            h.dayHeader = v.findViewById(R.id.day_header);
            h.bubble = v.findViewById(R.id.bubble);
            h.body = v.findViewById(R.id.body);
            h.footer = v.findViewById(R.id.footer);
            if (!out) {
                h.avatar = v.findViewById(R.id.avatar);
                h.sender = v.findViewById(R.id.sender);
            }
            v.setTag(h);
        } else {
            h = (Holder) v.getTag();
        }

        if (h.dayHeader != null) h.dayHeader.setVisibility(View.GONE);
        if (h.avatar != null) h.avatar.setVisibility(View.GONE);

        int textColor = dark ? 0xFFF2F2F2 : 0xFF1A1A1A;
        int bubbleColor = out
                ? (dark ? 0xFF2B5278 : 0xFFDCF3FF)
                : (dark ? 0xFF182533 : 0xFFFFFFFF);
        h.bubble.setBackgroundDrawable(bubble(bubbleColor));

        h.body.setText(m.pending ? "…" : m.text);
        h.body.setTextColor(textColor);
        h.body.setMaxWidth(maxBubbleWidth);

        if (out) {
            String glyph = m.status == AiMessage.ST_DELIVERED ? "✓✓" : "✓";
            h.footer.setText(TimeUtil.time(m.ts) + "  " + glyph);
        } else {
            h.footer.setText(TimeUtil.time(m.ts));
        }
        h.footer.setTextColor(textColor);

        if (!out && h.sender != null) {
            h.sender.setText(aiName);
            h.sender.setTextColor(0xFF1E88E5);
        }
        return v;
    }

    private GradientDrawable bubble(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(ctx.getResources().getDisplayMetrics().density * 14f);
        if (!dark) d.setStroke(1, Color.parseColor("#22000000"));
        return d;
    }

    static final class Holder {
        TextView dayHeader, sender, body, footer;
        View bubble;
        ImageView avatar;
    }
}
