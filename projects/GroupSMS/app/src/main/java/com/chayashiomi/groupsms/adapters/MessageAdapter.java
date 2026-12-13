package com.chayashiomi.groupsms.adapters;

import android.content.Context;
import android.support.v7.widget.RecyclerView;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import com.chayashiomi.groupsms.R;
import com.chayashiomi.groupsms.models.Contact;
import com.chayashiomi.groupsms.models.Group;
import com.chayashiomi.groupsms.models.Message;
import com.chayashiomi.groupsms.utils.ImageHelper;
import com.chayashiomi.groupsms.utils.PrefsManager;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MessageAdapter extends RecyclerView.Adapter<MessageAdapter.ViewHolder> {

    private static final int VIEW_SENT     = 0;
    private static final int VIEW_RECEIVED = 1;

    private Context context;
    private List<Message> messages;
    private Group group;

    public MessageAdapter(Context ctx, List<Message> msgs, Group group) {
        this.context  = ctx;
        this.messages = msgs;
        this.group    = group;
    }

    public void updateMessages(List<Message> msgs) {
        this.messages = msgs;
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        return messages.get(position).getType() == Message.TYPE_SENT
            ? VIEW_SENT : VIEW_RECEIVED;
    }

    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        int layout = viewType == VIEW_SENT
            ? R.layout.item_message_sent
            : R.layout.item_message_received;
        View v = LayoutInflater.from(context).inflate(layout, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(ViewHolder holder, int position) {
        Message msg = messages.get(position);
        PrefsManager prefs = PrefsManager.getInstance(context);

        // Sender name with quotes: "שם"
        String displayName = "\u201C" + msg.getSenderName() + "\u201D";
        if (holder.tvSender != null) {
            holder.tvSender.setText(displayName);
            holder.tvSender.setTextSize(prefs.getFontSize() - 2);
        }

        if (holder.tvContent != null) {
            holder.tvContent.setText(msg.getContent());
            holder.tvContent.setTextSize(prefs.getFontSize());
            holder.tvContent.setTextColor(prefs.getFontColor());
        }

        if (holder.tvTime != null) {
            SimpleDateFormat sdf = new SimpleDateFormat("HH:mm", Locale.getDefault());
            holder.tvTime.setText(sdf.format(new Date(msg.getTimestamp())));
        }

        // Avatar for received messages
        if (holder.ivAvatar != null && msg.getType() == Message.TYPE_RECEIVED) {
            String senderPhone = msg.getSenderPhone();
            String imagePath = null;
            // Check if contact has custom image
            for (Contact c : group.getMembers()) {
                if (c.getPhoneNumber() != null &&
                    c.getPhoneNumber().replaceAll("[^0-9]","").contains(
                        senderPhone != null ? senderPhone.replaceAll("[^0-9]","") : "")) {
                    imagePath = c.getImagePath();
                    break;
                }
            }
            int color = ImageHelper.getAvatarColor(msg.getSenderName());
            ImageHelper.loadAvatar(holder.ivAvatar, imagePath, msg.getSenderName(), color);
        }
    }

    @Override
    public int getItemCount() { return messages.size(); }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvSender, tvContent, tvTime;
        ImageView ivAvatar;

        ViewHolder(View v) {
            super(v);
            tvSender  = (TextView) v.findViewById(R.id.tvSender);
            tvContent = (TextView) v.findViewById(R.id.tvContent);
            tvTime    = (TextView) v.findViewById(R.id.tvTime);
            ivAvatar  = (ImageView) v.findViewById(R.id.ivAvatar);
        }
    }
}
