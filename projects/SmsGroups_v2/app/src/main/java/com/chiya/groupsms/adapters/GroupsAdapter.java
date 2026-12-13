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
import com.chiya.groupsms.models.Group;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class GroupsAdapter extends RecyclerView.Adapter<GroupsAdapter.ViewHolder> {

    private List<Group> groups;
    private Context context;
    private OnGroupClickListener listener;
    private int[] avatarColors = {
            Color.parseColor("#1565C0"),
            Color.parseColor("#2E7D32"),
            Color.parseColor("#C62828"),
            Color.parseColor("#6A1B9A")
    };

    public interface OnGroupClickListener {
        void onGroupClick(Group group);
        void onGroupLongClick(Group group);
    }

    public GroupsAdapter(Context context, List<Group> groups, OnGroupClickListener listener) {
        this.context = context;
        this.groups = groups;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_group, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Group group = groups.get(position);

        holder.tvGroupName.setText(group.getName());
        holder.tvSymbol.setText(group.getSymbol());

        if (group.getLastMessage() != null && !group.getLastMessage().isEmpty()) {
            holder.tvLastMessage.setText(group.getLastMessage());
        } else {
            holder.tvLastMessage.setText("אין הודעות עדיין");
        }

        if (group.getLastMessageTime() > 0) {
            SimpleDateFormat sdf = new SimpleDateFormat("HH:mm", Locale.getDefault());
            holder.tvTime.setText(sdf.format(new Date(group.getLastMessageTime())));
        } else {
            holder.tvTime.setText("");
        }

        // Set group image or colored initial
        if (group.getImagePath() != null && !group.getImagePath().isEmpty()) {
            Bitmap bmp = BitmapFactory.decodeFile(group.getImagePath());
            if (bmp != null) {
                holder.ivGroupImage.setImageBitmap(bmp);
                holder.tvGroupInitial.setVisibility(View.GONE);
                holder.ivGroupImage.setVisibility(View.VISIBLE);
            } else {
                setInitialAvatar(holder, group, position);
            }
        } else {
            setInitialAvatar(holder, group, position);
        }

        holder.itemView.setOnClickListener(v -> listener.onGroupClick(group));
        holder.itemView.setOnLongClickListener(v -> {
            listener.onGroupLongClick(group);
            return true;
        });
    }

    private void setInitialAvatar(ViewHolder holder, Group group, int position) {
        holder.ivGroupImage.setVisibility(View.GONE);
        holder.tvGroupInitial.setVisibility(View.VISIBLE);
        holder.tvGroupInitial.setText(group.getName().substring(0, 1).toUpperCase());
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(avatarColors[position % avatarColors.length]);
        holder.tvGroupInitial.setBackground(bg);
    }

    @Override
    public int getItemCount() { return groups.size(); }

    public void updateGroups(List<Group> newGroups) {
        this.groups = newGroups;
        notifyDataSetChanged();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView ivGroupImage;
        TextView tvGroupInitial, tvGroupName, tvLastMessage, tvTime, tvSymbol;

        ViewHolder(View itemView) {
            super(itemView);
            ivGroupImage = itemView.findViewById(R.id.ivGroupImage);
            tvGroupInitial = itemView.findViewById(R.id.tvGroupInitial);
            tvGroupName = itemView.findViewById(R.id.tvGroupName);
            tvLastMessage = itemView.findViewById(R.id.tvLastMessage);
            tvTime = itemView.findViewById(R.id.tvTime);
            tvSymbol = itemView.findViewById(R.id.tvSymbol);
        }
    }
}
