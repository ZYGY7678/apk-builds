package com.user.smsgroups;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import java.util.List;

public class GroupAdapter extends ArrayAdapter<Group> {

    public GroupAdapter(Context context, List<Group> groups) {
        super(context, 0, groups);
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        if (convertView == null) {
            convertView = LayoutInflater.from(getContext()).inflate(R.layout.item_group, parent, false);
        }
        Group g = getItem(position);

        TextView name = convertView.findViewById(R.id.txtGroupName);
        TextView meta = convertView.findViewById(R.id.txtGroupMeta);

        name.setText(g.name);
        meta.setText(g.memberCount + " חברים");

        return convertView;
    }
}
