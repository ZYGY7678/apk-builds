package com.chayashiomi.groupsms.adapters;

import android.content.Context;
import android.support.v7.widget.RecyclerView;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import com.chayashiomi.groupsms.R;
import com.chayashiomi.groupsms.models.Group;
import com.chayashiomi.groupsms.utils.ImageHelper;

import java.util.List;

public class GroupAdapter extends RecyclerView.Adapter<GroupAdapter.ViewHolder> {

    public interface GroupClickListener {
        void onGroupClick(Group group);
        void onGroupLongClick(Group group);
    }

    private Context context;
    private List<Group> groups;
    private GroupClickListener listener;

    public GroupAdapter(Context context, List<Group> groups, GroupClickListener listener) {
        this.context  = context;
        this.groups   = groups;
        this.listener = listener;
    }

    public void updateGroups(List<Group> newGroups) {
        this.groups = newGroups;
        notifyDataSetChanged();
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
        holder.tvMemberCount.setText(group.getMembers().size() + " חברים");

        int color = ImageHelper.getAvatarColor(group.getName());
        ImageHelper.loadAvatar(holder.ivGroup, group.getImagePath(), group.getName(), color);

        holder.itemView.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { listener.onGroupClick(group); }
        });
        holder.itemView.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                listener.onGroupLongClick(group);
                return true;
            }
        });
        holder.itemView.setFocusable(true);
        holder.itemView.setNextFocusDownId(R.id.recyclerGroups);
    }

    @Override
    public int getItemCount() { return groups.size(); }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView ivGroup;
        TextView tvName, tvSymbol, tvMemberCount;

        ViewHolder(View v) {
            super(v);
            ivGroup       = (ImageView) v.findViewById(R.id.ivGroup);
            tvName        = (TextView) v.findViewById(R.id.tvGroupName);
            tvSymbol      = (TextView) v.findViewById(R.id.tvGroupSymbol);
            tvMemberCount = (TextView) v.findViewById(R.id.tvMemberCount);
        }
    }
}
