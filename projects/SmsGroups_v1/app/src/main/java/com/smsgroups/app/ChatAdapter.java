package com.smsgroups.app;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.List;

public class ChatAdapter extends RecyclerView.Adapter<ChatAdapter.ChatViewHolder> {

    public interface OnChatClickListener {
        void onChatClick(Chat chat);
    }

    public interface OnChatLongClickListener {
        boolean onChatLongClick(Chat chat);
    }

    private List<Chat> chats;
    private Context context;
    private OnChatClickListener listener;
    private OnChatLongClickListener longListener;

    public ChatAdapter(Context context, List<Chat> chats,
                       OnChatClickListener listener,
                       OnChatLongClickListener longListener) {
        this.context = context;
        this.chats = chats;
        this.listener = listener;
        this.longListener = longListener;
    }

    public void updateChats(List<Chat> newChats) {
        this.chats = newChats;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ChatViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(context).inflate(R.layout.item_chat, parent, false);
        return new ChatViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ChatViewHolder holder, int position) {
        Chat chat = chats.get(position);
        holder.tvName.setText(chat.getName());
        holder.tvPreview.setText(chat.getLastMessagePreview());
        holder.tvAvatar.setText(chat.getAvatarText());
        holder.tvBadge.setText(chat.getPrefix());

        if (chat.getType().equals(Chat.TYPE_PRIVATE)) {
            holder.tvAvatar.setBackgroundResource(R.drawable.avatar_bg);
            holder.tvBadge.setTextColor(context.getResources().getColor(R.color.colorPrivate));
        } else {
            holder.tvAvatar.setBackgroundResource(R.drawable.avatar_bg_group);
            holder.tvBadge.setTextColor(context.getResources().getColor(R.color.colorGroup));
        }

        // ✅ כמות חברים בקבוצה / מספר טלפון בפרטי
        if (chat.getType().equals(Chat.TYPE_GROUP)) {
            holder.tvSubInfo.setText(chat.getMembers().size() + " חברים");
            holder.tvSubInfo.setVisibility(View.VISIBLE);
        } else {
            holder.tvSubInfo.setText(chat.getPhone() != null ? chat.getPhone() : "");
            holder.tvSubInfo.setVisibility(chat.getPhone() != null ? View.VISIBLE : View.GONE);
        }

        holder.itemView.setOnClickListener(v -> listener.onChatClick(chat));
        // ✅ לחיצה ארוכה פותחת תפריט
        holder.itemView.setOnLongClickListener(v -> longListener.onChatLongClick(chat));
    }

    @Override
    public int getItemCount() { return chats.size(); }

    static class ChatViewHolder extends RecyclerView.ViewHolder {
        TextView tvName, tvPreview, tvAvatar, tvBadge, tvSubInfo;
        ChatViewHolder(View v) {
            super(v);
            tvName = v.findViewById(R.id.tvName);
            tvPreview = v.findViewById(R.id.tvPreview);
            tvAvatar = v.findViewById(R.id.tvAvatar);
            tvBadge = v.findViewById(R.id.tvBadge);
            tvSubInfo = v.findViewById(R.id.tvSubInfo);
        }
    }
}