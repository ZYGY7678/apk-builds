package com.smsgroups.app;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.List;

public class MessageAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int VIEW_SENT = 0;
    private static final int VIEW_RECV = 1;

    public interface OnMessageLongClickListener {
        void onLongClick(Message msg, int position);
    }

    private List<Message> messages;
    private Context context;
    private boolean isGroup;
    private OnMessageLongClickListener longClickListener;

    public MessageAdapter(Context context, List<Message> messages, boolean isGroup) {
        this.context = context;
        this.messages = messages;
        this.isGroup = isGroup;
    }

    public void setOnMessageLongClickListener(OnMessageLongClickListener listener) {
        this.longClickListener = listener;
    }

    @Override
    public int getItemViewType(int position) {
        return messages.get(position).getType() == Message.TYPE_SENT ? VIEW_SENT : VIEW_RECV;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        if (viewType == VIEW_SENT) {
            View v = LayoutInflater.from(context).inflate(R.layout.item_message_sent, parent, false);
            return new SentHolder(v);
        } else {
            View v = LayoutInflater.from(context).inflate(R.layout.item_message_recv, parent, false);
            return new RecvHolder(v);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Message msg = messages.get(position);

        if (holder instanceof SentHolder) {
            SentHolder h = (SentHolder) holder;
            h.tvText.setText(msg.getText());

            // זמן + סטטוס משלוח אמיתי
            String statusIcon;
            switch (msg.getDeliveryStatus()) {
                case Message.STATUS_DELIVERED: statusIcon = " ✓✓"; break;
                case Message.STATUS_SENT:      statusIcon = " ✓";  break;
                default:                       statusIcon = " …";  break;
            }
            h.tvTime.setText(msg.getTime() + statusIcon);

            // כוכבית
            h.tvStar.setVisibility(msg.isStarred() ? View.VISIBLE : View.GONE);

            // לחיצה ארוכה
            int pos = position;
            h.itemView.setOnLongClickListener(v -> {
                if (longClickListener != null) longClickListener.onLongClick(msg, pos);
                return true;
            });

        } else {
            RecvHolder h = (RecvHolder) holder;
            h.tvText.setText(msg.getText());
            h.tvTime.setText(msg.getTime());

            h.tvStar.setVisibility(msg.isStarred() ? View.VISIBLE : View.GONE);

            if (isGroup && msg.getSenderName() != null) {
                h.tvSender.setVisibility(View.VISIBLE);
                h.tvSender.setText(msg.getSenderName());
            } else {
                h.tvSender.setVisibility(View.GONE);
            }

            int pos = position;
            h.itemView.setOnLongClickListener(v -> {
                if (longClickListener != null) longClickListener.onLongClick(msg, pos);
                return true;
            });
        }
    }

    @Override
    public int getItemCount() { return messages.size(); }

    static class SentHolder extends RecyclerView.ViewHolder {
        TextView tvText, tvTime, tvStar;
        SentHolder(View v) {
            super(v);
            tvText = v.findViewById(R.id.tvMessageText);
            tvTime = v.findViewById(R.id.tvTime);
            tvStar = v.findViewById(R.id.tvStar);
        }
    }

    static class RecvHolder extends RecyclerView.ViewHolder {
        TextView tvText, tvTime, tvSender, tvStar;
        RecvHolder(View v) {
            super(v);
            tvText = v.findViewById(R.id.tvMessageText);
            tvTime = v.findViewById(R.id.tvTime);
            tvSender = v.findViewById(R.id.tvSender);
            tvStar = v.findViewById(R.id.tvStar);
        }
    }
}