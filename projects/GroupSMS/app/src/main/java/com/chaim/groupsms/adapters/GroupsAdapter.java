package com.chaim.groupsms.adapters;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.support.v7.widget.RecyclerView;
import android.text.format.DateFormat;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import com.chaim.groupsms.R;
import com.chaim.groupsms.models.Group;

import java.util.Date;
import java.util.List;

public class GroupsAdapter extends RecyclerView.Adapter<GroupsAdapter.ViewHolder> {

    public interface OnGroupClickListener {
        void onGroupClick(Group group);
        void onGroupLongClick(Group group);
    }

    private Context context;
    private List<Group> groups;
    private OnGroupClickListener listener;

    public GroupsAdapter(Context context, List<Group> groups, OnGroupClickListener listener) {
        this.context = context;
        this.groups = groups;
        this.listener = listener;
    }

    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(context).inflate(R.layout.item_group, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(ViewHolder holder, int position) {
        final Group group = groups.get(position);

        holder.tvName.setText(group.getName());
        holder.tvSymbol.setText(group.getSymbol());

        if (group.getLastMessage() != null && !group.getLastMessage().isEmpty()) {
            holder.tvLastMsg.setText(group.getLastMessage());
            if (group.getLastMessageTime() > 0) {
                holder.tvTime.setText(formatTime(group.getLastMessageTime()));
            }
        } else {
            holder.tvLastMsg.setText(context.getString(R.string.no_messages));
            holder.tvTime.setText("");
        }

        // Member count
        holder.tvMembers.setText(group.getMemberCount() + " " + context.getString(R.string.members));

        // Group image
        if (group.getImagePath() != null && !group.getImagePath().isEmpty()) {
            try {
                Bitmap bmp = BitmapFactory.decodeFile(group.getImagePath());
                if (bmp != null) {
                    holder.ivGroup.setImageBitmap(bmp);
                    holder.tvInitial.setVisibility(View.GONE);
                    holder.ivGroup.setVisibility(View.VISIBLE);
                    return;
                }
            } catch (Exception ignored) {}
        }
        // No image - show symbol as avatar
        holder.ivGroup.setVisibility(View.GONE);
        holder.tvInitial.setVisibility(View.VISIBLE);
        holder.tvInitial.setText(group.getSymbol());

        // Click
        holder.itemView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (listener != null) listener.onGroupClick(group);
            }
        });

        holder.itemView.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                if (listener != null) listener.onGroupLongClick(group);
                return true;
            }
        });

        // Keyboard navigation
        holder.itemView.setOnKeyListener(new View.OnKeyListener() {
            @Override
            public boolean onKey(View v, int keyCode, KeyEvent event) {
                if (event.getAction() == KeyEvent.ACTION_DOWN &&
                        (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_CENTER)) {
                    if (listener != null) listener.onGroupClick(group);
                    return true;
                }
                return false;
            }
        });
    }

    @Override
    public int getItemCount() {
        return groups != null ? groups.size() : 0;
    }

    public void updateData(List<Group> newGroups) {
        this.groups = newGroups;
        notifyDataSetChanged();
    }

    private String formatTime(long millis) {
        long now = System.currentTimeMillis();
        long diff = now - millis;
        if (diff < 86400000L) {
            return DateFormat.format("HH:mm", new Date(millis)).toString();
        } else {
            return DateFormat.format("dd/MM", new Date(millis)).toString();
        }
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView ivGroup;
        TextView tvInitial;
        TextView tvName;
        TextView tvSymbol;
        TextView tvLastMsg;
        TextView tvTime;
        TextView tvMembers;

        ViewHolder(View itemView) {
            super(itemView);
            ivGroup = itemView.findViewById(R.id.iv_group_image);
            tvInitial = itemView.findViewById(R.id.tv_group_initial);
            tvName = itemView.findViewById(R.id.tv_group_name);
            tvSymbol = itemView.findViewById(R.id.tv_group_symbol);
            tvLastMsg = itemView.findViewById(R.id.tv_last_message);
            tvTime = itemView.findViewById(R.id.tv_time);
            tvMembers = itemView.findViewById(R.id.tv_members);
        }
    }
}
