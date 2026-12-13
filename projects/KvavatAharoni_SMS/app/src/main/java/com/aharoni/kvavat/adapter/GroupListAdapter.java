package com.aharoni.kvavat.adapter;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.support.v7.widget.RecyclerView;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import com.aharoni.kvavat.R;
import com.aharoni.kvavat.db.DatabaseHelper;
import com.aharoni.kvavat.model.Group;
import com.aharoni.kvavat.model.Message;
import com.aharoni.kvavat.util.AvatarUtil;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class GroupListAdapter extends RecyclerView.Adapter<GroupListAdapter.VH> {

    public interface OnGroupClickListener {
        void onGroupClick(Group group);
    }

    private Context context;
    private List<Group> groups;
    private OnGroupClickListener listener;
    private int selectedIndex = -1;

    public GroupListAdapter(Context context, List<Group> groups, OnGroupClickListener listener) {
        this.context = context;
        this.groups = groups;
        this.listener = listener;
    }

    public void setSelectedIndex(int index) {
        this.selectedIndex = index;
        notifyDataSetChanged();
    }

    @Override
    public VH onCreateViewHolder(ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(context).inflate(R.layout.item_group, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(VH holder, int position) {
        Group group = groups.get(position);
        holder.tvName.setText(group.getName());
        holder.tvSymbol.setText(group.getSymbol());

        // Last message
        Message last = DatabaseHelper.getInstance(context).getLastMessageForGroup(group.getId());
        if (last != null) {
            holder.tvLastMessage.setText(last.getSenderName() + ": " + last.getContent());
            holder.tvTime.setText(formatTime(last.getTimestamp()));
        } else {
            holder.tvLastMessage.setText(R.string.no_messages_yet);
            holder.tvTime.setText("");
        }

        // Avatar
        if (group.getImagePath() != null) {
            try {
                Bitmap bmp = BitmapFactory.decodeStream(
                        context.getContentResolver().openInputStream(Uri.parse(group.getImagePath())));
                holder.ivAvatar.setImageBitmap(bmp);
            } catch (Exception e) {
                holder.ivAvatar.setImageBitmap(AvatarUtil.createAvatar(group.getName(), 120));
            }
        } else {
            holder.ivAvatar.setImageBitmap(AvatarUtil.createAvatar(group.getName(), 120));
        }

        // Highlight if keyboard selected
        holder.itemView.setSelected(position == selectedIndex);
        holder.itemView.setBackgroundResource(position == selectedIndex ?
                R.drawable.bg_selected_item : android.R.color.transparent);

        holder.itemView.setOnClickListener(v -> listener.onGroupClick(group));
        holder.itemView.setFocusable(true);
    }

    @Override
    public int getItemCount() { return groups.size(); }

    private String formatTime(long timestamp) {
        SimpleDateFormat sdf = new SimpleDateFormat("HH:mm", Locale.getDefault());
        return sdf.format(new Date(timestamp));
    }

    static class VH extends RecyclerView.ViewHolder {
        ImageView ivAvatar;
        TextView tvName, tvSymbol, tvLastMessage, tvTime;

        VH(View v) {
            super(v);
            ivAvatar = v.findViewById(R.id.ivAvatar);
            tvName = v.findViewById(R.id.tvGroupName);
            tvSymbol = v.findViewById(R.id.tvSymbol);
            tvLastMessage = v.findViewById(R.id.tvLastMessage);
            tvTime = v.findViewById(R.id.tvTime);
        }
    }
}
