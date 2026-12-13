package com.aharoni.kvavat.adapter;

import android.content.Context;
import android.support.v7.widget.RecyclerView;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import com.aharoni.kvavat.R;
import com.aharoni.kvavat.model.Contact;
import com.aharoni.kvavat.util.AvatarUtil;

import java.util.List;

public class ContactSelectAdapter extends RecyclerView.Adapter<ContactSelectAdapter.VH> {

    public interface OnRemoveListener {
        void onRemove(Contact contact);
    }

    private Context context;
    private List<Contact> contacts;
    private OnRemoveListener listener;

    public ContactSelectAdapter(Context context, List<Contact> contacts, OnRemoveListener listener) {
        this.context = context;
        this.contacts = contacts;
        this.listener = listener;
    }

    @Override
    public VH onCreateViewHolder(ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(context).inflate(R.layout.item_contact_selected, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(VH holder, int position) {
        Contact contact = contacts.get(position);
        holder.tvName.setText(contact.getName());
        holder.tvPhone.setText(contact.getPhone());
        holder.ivAvatar.setImageBitmap(AvatarUtil.createAvatar(contact.getName(), 80));
        holder.btnRemove.setOnClickListener(v -> listener.onRemove(contact));
        holder.btnRemove.setFocusable(true);
    }

    @Override
    public int getItemCount() { return contacts.size(); }

    static class VH extends RecyclerView.ViewHolder {
        ImageView ivAvatar;
        TextView tvName, tvPhone;
        ImageButton btnRemove;

        VH(View v) {
            super(v);
            ivAvatar = v.findViewById(R.id.ivAvatar);
            tvName = v.findViewById(R.id.tvContactName);
            tvPhone = v.findViewById(R.id.tvContactPhone);
            btnRemove = v.findViewById(R.id.btnRemove);
        }
    }
}
