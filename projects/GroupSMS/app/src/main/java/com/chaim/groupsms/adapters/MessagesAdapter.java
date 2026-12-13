package com.chaim.groupsms.adapters;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.support.v7.widget.RecyclerView;
import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.chaim.groupsms.R;
import com.chaim.groupsms.models.Contact;
import com.chaim.groupsms.models.Group;
import com.chaim.groupsms.models.Message;
import com.chaim.groupsms.utils.DataManager;

import java.util.Date;
import java.util.List;

public class MessagesAdapter extends RecyclerView.Adapter<MessagesAdapter.ViewHolder> {

    private static final int VIEW_SENT = 0;
    private static final int VIEW_RECEIVED = 1;

    private Context context;
    private List<Message> messages;
    private Group group;
    private int fontSize;
    private int fontColor;
    private String fontFamily;

    public MessagesAdapter(Context context, List<Message> messages, Group group) {
        this.context = context;
        this.messages = messages;
        this.group = group;
        DataManager dm = DataManager.getInstance(context);
        this.fontSize = dm.getFontSize();
        this.fontColor = dm.getFontColor();
        this.fontFamily = dm.getFontFamily();
    }

    @Override
    public int getItemViewType(int position) {
        return messages.get(position).isSent() ? VIEW_SENT : VIEW_RECEIVED;
    }

    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        int layoutRes = viewType == VIEW_SENT ? R.layout.item_message_sent : R.layout.item_message_received;
        View v = LayoutInflater.from(context).inflate(layoutRes, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(ViewHolder holder, int position) {
        Message msg = messages.get(position);

        // Sender name (shown on received messages)
        if (holder.tvSender != null) {
            holder.tvSender.setText("\"" + msg.getSenderName() + "\"");
        }

        // Content
        holder.tvContent.setText(msg.getContent());
        holder.tvContent.setTextSize(fontSize);
        holder.tvContent.setTextColor(fontColor);

        // Apply font family
        applyFont(holder.tvContent);
        if (holder.tvSender != null) applyFont(holder.tvSender);

        // Time
        holder.tvTime.setText(DateFormat.format("HH:mm", new Date(msg.getTimestamp())).toString());

        // Avatar for received messages
        if (holder.ivAvatar != null && holder.tvAvatarInitial != null) {
            String senderPhone = msg.getSenderPhone();
            Contact matchedContact = findContact(senderPhone);

            if (matchedContact != null && matchedContact.getImagePath() != null) {
                try {
                    Bitmap bmp = BitmapFactory.decodeFile(matchedContact.getImagePath());
                    if (bmp != null) {
                        holder.ivAvatar.setImageBitmap(bmp);
                        holder.ivAvatar.setVisibility(View.VISIBLE);
                        holder.tvAvatarInitial.setVisibility(View.GONE);
                    } else {
                        showInitial(holder, msg.getSenderName());
                    }
                } catch (Exception e) {
                    showInitial(holder, msg.getSenderName());
                }
            } else {
                showInitial(holder, msg.getSenderName());
            }
        }
    }

    private void showInitial(ViewHolder holder, String name) {
        holder.ivAvatar.setVisibility(View.GONE);
        holder.tvAvatarInitial.setVisibility(View.VISIBLE);
        String initial = (name != null && !name.isEmpty()) ? String.valueOf(name.charAt(0)).toUpperCase() : "?";
        holder.tvAvatarInitial.setText(initial);
    }

    private Contact findContact(String phone) {
        if (phone == null || group == null || group.getMembers() == null) return null;
        for (Contact c : group.getMembers()) {
            if (phonesMatch(c.getPhone(), phone)) return c;
        }
        return null;
    }

    private boolean phonesMatch(String a, String b) {
        if (a == null || b == null) return false;
        String na = a.replaceAll("[^0-9]", "");
        String nb = b.replaceAll("[^0-9]", "");
        if (na.equals(nb)) return true;
        if (na.length() >= 9 && nb.length() >= 9)
            return na.substring(na.length() - 9).equals(nb.substring(nb.length() - 9));
        return false;
    }

    private void applyFont(TextView tv) {
        try {
            if ("MONOSPACE".equals(fontFamily)) tv.setTypeface(Typeface.MONOSPACE);
            else if ("SERIF".equals(fontFamily)) tv.setTypeface(Typeface.SERIF);
            else if ("SANS_SERIF".equals(fontFamily)) tv.setTypeface(Typeface.SANS_SERIF);
            else tv.setTypeface(Typeface.DEFAULT);
        } catch (Exception ignored) {}
    }

    @Override
    public int getItemCount() {
        return messages != null ? messages.size() : 0;
    }

    public void addMessage(Message msg) {
        if (messages == null) return;
        messages.add(msg);
        notifyItemInserted(messages.size() - 1);
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvSender;
        TextView tvContent;
        TextView tvTime;
        ImageView ivAvatar;
        TextView tvAvatarInitial;

        ViewHolder(View itemView) {
            super(itemView);
            tvSender = itemView.findViewById(R.id.tv_sender);
            tvContent = itemView.findViewById(R.id.tv_content);
            tvTime = itemView.findViewById(R.id.tv_time);
            ivAvatar = itemView.findViewById(R.id.iv_avatar);
            tvAvatarInitial = itemView.findViewById(R.id.tv_avatar_initial);
        }
    }
}
