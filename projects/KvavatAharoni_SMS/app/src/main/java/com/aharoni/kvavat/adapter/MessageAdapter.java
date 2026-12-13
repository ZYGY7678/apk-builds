package com.aharoni.kvavat.adapter;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.net.Uri;
import android.support.v7.widget.RecyclerView;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import com.aharoni.kvavat.R;
import com.aharoni.kvavat.db.DatabaseHelper;
import com.aharoni.kvavat.model.Contact;
import com.aharoni.kvavat.model.Message;
import com.aharoni.kvavat.util.AppPreferences;
import com.aharoni.kvavat.util.AvatarUtil;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MessageAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int VIEW_SENT = 0;
    private static final int VIEW_RECEIVED = 1;

    private Context context;
    private List<Message> messages;
    private AppPreferences prefs;

    public MessageAdapter(Context context, List<Message> messages, AppPreferences prefs) {
        this.context = context;
        this.messages = messages;
        this.prefs = prefs;
    }

    @Override
    public int getItemViewType(int position) {
        return messages.get(position).getType() == Message.TYPE_SENT ? VIEW_SENT : VIEW_RECEIVED;
    }

    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        if (viewType == VIEW_SENT) {
            View v = LayoutInflater.from(context).inflate(R.layout.item_message_sent, parent, false);
            return new SentVH(v);
        } else {
            View v = LayoutInflater.from(context).inflate(R.layout.item_message_received, parent, false);
            return new ReceivedVH(v);
        }
    }

    @Override
    public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
        Message msg = messages.get(position);
        float fontSize = prefs.getFontSize();
        int fontColor = prefs.getFontColor();
        Typeface typeface = getTypeface();

        if (holder instanceof SentVH) {
            SentVH h = (SentVH) holder;
            h.tvContent.setText(msg.getContent());
            h.tvTime.setText(formatTime(msg.getTimestamp()));
            h.tvContent.setTextSize(fontSize);
            h.tvContent.setTextColor(fontColor);
            h.tvContent.setTypeface(typeface);
        } else if (holder instanceof ReceivedVH) {
            ReceivedVH h = (ReceivedVH) holder;
            h.tvSenderName.setText("\u201C" + msg.getSenderName() + "\u201D");
            h.tvContent.setText(msg.getContent());
            h.tvTime.setText(formatTime(msg.getTimestamp()));
            h.tvContent.setTextSize(fontSize);
            h.tvContent.setTextColor(fontColor);
            h.tvContent.setTypeface(typeface);
            h.tvSenderName.setTypeface(typeface, Typeface.BOLD);

            // Load contact avatar
            Contact contact = DatabaseHelper.getInstance(context).getContactByPhone(msg.getSenderPhone());
            if (contact != null && contact.getImagePath() != null) {
                try {
                    Bitmap bmp = BitmapFactory.decodeStream(
                            context.getContentResolver().openInputStream(Uri.parse(contact.getImagePath())));
                    h.ivAvatar.setImageBitmap(bmp);
                } catch (Exception e) {
                    h.ivAvatar.setImageBitmap(AvatarUtil.createAvatar(msg.getSenderName(), 80));
                }
            } else {
                h.ivAvatar.setImageBitmap(AvatarUtil.createAvatar(msg.getSenderName(), 80));
            }
        }
    }

    private Typeface getTypeface() {
        String type = prefs.getFontType();
        switch (type) {
            case "mono": return Typeface.MONOSPACE;
            case "serif": return Typeface.SERIF;
            case "sans": return Typeface.SANS_SERIF;
            default: return Typeface.DEFAULT;
        }
    }

    @Override
    public int getItemCount() { return messages.size(); }

    private String formatTime(long timestamp) {
        SimpleDateFormat sdf = new SimpleDateFormat("HH:mm", Locale.getDefault());
        return sdf.format(new Date(timestamp));
    }

    static class SentVH extends RecyclerView.ViewHolder {
        TextView tvContent, tvTime;
        SentVH(View v) {
            super(v);
            tvContent = v.findViewById(R.id.tvContent);
            tvTime = v.findViewById(R.id.tvTime);
        }
    }

    static class ReceivedVH extends RecyclerView.ViewHolder {
        ImageView ivAvatar;
        TextView tvSenderName, tvContent, tvTime;
        ReceivedVH(View v) {
            super(v);
            ivAvatar = v.findViewById(R.id.ivAvatar);
            tvSenderName = v.findViewById(R.id.tvSenderName);
            tvContent = v.findViewById(R.id.tvContent);
            tvTime = v.findViewById(R.id.tvTime);
        }
    }
}
