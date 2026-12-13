package com.chaim.groupsms.adapters;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.TextView;
import android.support.v7.widget.RecyclerView;

import com.chaim.groupsms.R;
import com.chaim.groupsms.models.Contact;

import java.util.ArrayList;
import java.util.List;

public class ContactsAdapter extends RecyclerView.Adapter<ContactsAdapter.ViewHolder> {

    public interface OnContactSelectedListener {
        void onContactSelected(Contact contact, boolean selected);
    }

    private Context context;
    private List<Contact> contacts;
    private List<Contact> selected;
    private OnContactSelectedListener listener;

    public ContactsAdapter(Context context, List<Contact> contacts, OnContactSelectedListener listener) {
        this.context = context;
        this.contacts = contacts;
        this.listener = listener;
        this.selected = new ArrayList<>();
    }

    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(context).inflate(R.layout.item_contact, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(final ViewHolder holder, int position) {
        final Contact contact = contacts.get(position);

        holder.tvName.setText(contact.getName());
        holder.tvPhone.setText(contact.getPhone());
        holder.checkBox.setChecked(selected.contains(contact));

        // Avatar
        if (contact.getImagePath() != null && !contact.getImagePath().isEmpty()) {
            try {
                Bitmap bmp = BitmapFactory.decodeFile(contact.getImagePath());
                if (bmp != null) {
                    holder.ivAvatar.setImageBitmap(bmp);
                    holder.ivAvatar.setVisibility(View.VISIBLE);
                    holder.tvInitial.setVisibility(View.GONE);
                } else {
                    showInitial(holder, contact);
                }
            } catch (Exception e) {
                showInitial(holder, contact);
            }
        } else {
            showInitial(holder, contact);
        }

        View.OnClickListener clickListener = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean nowSelected = !selected.contains(contact);
                if (nowSelected) selected.add(contact);
                else selected.remove(contact);
                holder.checkBox.setChecked(nowSelected);
                if (listener != null) listener.onContactSelected(contact, nowSelected);
            }
        };

        holder.itemView.setOnClickListener(clickListener);
        holder.checkBox.setOnClickListener(clickListener);

        holder.itemView.setOnKeyListener(new View.OnKeyListener() {
            @Override
            public boolean onKey(View v, int keyCode, KeyEvent event) {
                if (event.getAction() == KeyEvent.ACTION_DOWN &&
                        (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_CENTER)) {
                    holder.itemView.performClick();
                    return true;
                }
                return false;
            }
        });
    }

    private void showInitial(ViewHolder holder, Contact contact) {
        holder.ivAvatar.setVisibility(View.GONE);
        holder.tvInitial.setVisibility(View.VISIBLE);
        holder.tvInitial.setText(contact.getInitial());
    }

    public void updateList(List<Contact> newList) {
        this.contacts = newList;
        notifyDataSetChanged();
    }

    public List<Contact> getSelected() {
        return selected;
    }

    @Override
    public int getItemCount() {
        return contacts != null ? contacts.size() : 0;
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView ivAvatar;
        TextView tvInitial;
        TextView tvName;
        TextView tvPhone;
        CheckBox checkBox;

        ViewHolder(View itemView) {
            super(itemView);
            ivAvatar = itemView.findViewById(R.id.iv_avatar);
            tvInitial = itemView.findViewById(R.id.tv_initial);
            tvName = itemView.findViewById(R.id.tv_name);
            tvPhone = itemView.findViewById(R.id.tv_phone);
            checkBox = itemView.findViewById(R.id.checkbox);
        }
    }
}
