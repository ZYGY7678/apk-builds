package com.chiya.groupsms.adapters;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.chiya.groupsms.R;
import com.chiya.groupsms.models.Message;
import com.chiya.groupsms.utils.DataManager;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MessagesAdapter extends RecyclerView.Adapter<MessagesAdapter.ViewHolder> {

    private static final int VIEW_TYPE_OUTGOING = 1;
    private static final int VIEW_TYPE_INCOMING = 2;

    private List<Message> messages;
    private Context context;
    private int[] avatarColors = {
            Color.parseColor("#1565C0"),
            Color.parseColor("#2E7D32"),
            Color.parseColor("#C62828"),
            Color.parseColor("#6A1B9A"),
            Color.parseColor("#E65100"),
    };

    public MessagesAdapter(Context context, List<Message> messages) {
        this.context = context;
        this.messages = messages;
    }

    @Override
    public int getItemViewType(int position) {
        return messages.get(position).isOutgoing() ? VIEW_TYPE_OUTGOING : VIEW_TYPE_INCOMING;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        int layout = viewType == VIEW_TYPE_OUTGOING
                ? R.layout.item_message_outgoing
                : R.layout.item_message_incoming;
        View view = LayoutInflater.from(context).inflate(layout, parent, false);
        return new ViewHolder(view, viewType);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Message message = messages.get(position);

        holder.tvContent.setText(message.getContent());

        SimpleDateFormat sdf = new SimpleDateFormat("HH:mm", Locale.getDefault());
        holder.tvTime.setText(sdf.format(new Date(message.getTimestamp())));

        if (holder.tvSenderName != null) {
            holder.tvSenderName.setText(message.getSenderName());
        }

        // Avatar for incoming messages
        if (holder.viewType == VIEW_TYPE_INCOMING && holder.ivAvatar != null) {
            String phone = message.getSenderPhone();
            String imagePath = phone != null ? DataManager.getContactImage(context, phone) : null;

            if (imagePath != null && !imagePath.isEmpty()) {
                Bitmap bmp = BitmapFactory.decodeFile(imagePath);
                if (bmp != null) {
                    holder.ivAvatar.setImageBitmap(bmp);
                    holder.ivAvatar.setVisibility(View.VISIBLE);
                    if (holder.tvAvatarInitial != null)
                        holder.tvAvatarInitial.setVisibility(View.GONE);
                } else {
                    setInitialAvatar(holder, message, position);
                }
            } else {
                setInitialAvatar(holder, message, position);
            }
        }

        // Apply font settings
        int textColor = DataManager.getTextColor(context);
        int fontSize = DataManager.getFontSize(context);
        holder.tvContent.setTextColor(textColor);
        holder.tvContent.setTextSize(fontSize);
    }

    private void setInitialAvatar(ViewHolder holder, Message message, int position) {
        if (holder.ivAvatar != null) holder.ivAvatar.setVisibility(View.GONE);
        if (holder.tvAvatarInitial != null) {
            holder.tvAvatarInitial.setVisibility(View.VISIBLE);
            // Get first letter from sender name (strip quotes)
            String name = message.getSenderName();
            if (name.startsWith("\"")) name = name.substring(1);
            if (name.endsWith("\"")) name = name.substring(0, name.length() - 1);
            String initial = name.isEmpty() ? "?" : String.valueOf(name.charAt(0)).toUpperCase();
            holder.tvAvatarInitial.setText(initial);
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.OVAL);
            bg.setColor(avatarColors[Math.abs(name.hashCode()) % avatarColors.length]);
            holder.tvAvatarInitial.setBackground(bg);
        }
    }

    @Override
    public int getItemCount() { return messages.size(); }

    public void addMessage(Message message) {
        messages.add(message);
        notifyItemInserted(messages.size() - 1);
    }

    public void updateMessages(List<Message> newMessages) {
        this.messages = newMessages;
        notifyDataSetChanged();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvSenderName, tvContent, tvTime, tvAvatarInitial;
        ImageView ivAvatar;
        int viewType;

        ViewHolder(View itemView, int viewType) {
            super(itemView);
            this.viewType = viewType;
            tvSenderName = itemView.findViewById(R.id.tvSenderName);
            tvContent = itemView.findViewById(R.id.tvContent);
            tvTime = itemView.findViewById(R.id.tvTime);
            tvAvatarInitial = itemView.findViewById(R.id.tvAvatarInitial);
            ivAvatar = itemView.findViewById(R.id.ivAvatar);
        }
    }
}
