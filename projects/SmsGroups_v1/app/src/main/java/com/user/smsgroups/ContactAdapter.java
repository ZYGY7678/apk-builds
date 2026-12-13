package com.user.smsgroups;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.TextView;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ContactAdapter extends ArrayAdapter<Member> {

    private final Set<String> selectedPhones = new HashSet<>();

    public ContactAdapter(Context context, List<Member> contacts) {
        super(context, 0, contacts);
    }

    public void toggle(Member m) {
        String key = DBHelper.normalizePhone(m.phone);
        if (selectedPhones.contains(key)) selectedPhones.remove(key);
        else selectedPhones.add(key);
        notifyDataSetChanged();
    }

    public boolean isSelected(Member m) {
        return selectedPhones.contains(DBHelper.normalizePhone(m.phone));
    }

    public List<Member> getSelected() {
        List<Member> result = new java.util.ArrayList<>();
        for (int i = 0; i < getCount(); i++) {
            Member m = getItem(i);
            if (isSelected(m)) result.add(m);
        }
        return result;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        if (convertView == null) {
            convertView = LayoutInflater.from(getContext()).inflate(R.layout.item_contact, parent, false);
        }
        final Member m = getItem(position);

        TextView name = convertView.findViewById(R.id.txtContactName);
        TextView phone = convertView.findViewById(R.id.txtContactNumber);
        CheckBox check = convertView.findViewById(R.id.checkContact);

        name.setText(m.name);
        phone.setText(m.phone);
        check.setChecked(isSelected(m));

        return convertView;
    }
}
