package com.chayashiomi.groupsms.adapters;

import android.content.Context;
import android.support.v7.widget.RecyclerView;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import com.chayashiomi.groupsms.R;
import com.chayashiomi.groupsms.models.Contact;
import com.chayashiomi.groupsms.utils.ImageHelper;

import java.util.List;

public class ContactPickerAdapter extends RecyclerView.Adapter<ContactPickerAdapter.ViewHolder> {

    public interface ContactPickListener {
        void onContactPick(Contact contact);
    }

    private Context context;
    private List<Contact> contacts;
    private ContactPickListener listener;

    public ContactPickerAdapter(Context ctx, List<Contact> contacts, ContactPickListener listener) {
        this.context  = ctx;
        this.contacts = contacts;
        this.listener = listener;
    }

    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(context).inflate(R.layout.item_contact_picker, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(ViewHolder holder, int position) {
        final Contact contact = contacts.get(position);
        holder.tvName.setText(contact.getName());
        holder.tvPhone.setText(contact.getPhoneNumber());

        int color = ImageHelper.getAvatarColor(contact.getName());
        ImageHelper.loadAvatar(holder.ivAvatar, contact.getImagePath(), contact.getName(), color);

        holder.itemView.setFocusable(true);
        holder.itemView.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { listener.onContactPick(contact); }
        });
    }

    @Override
    public int getItemCount() { return contacts.size(); }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView ivAvatar;
        TextView tvName, tvPhone;

        ViewHolder(View v) {
            super(v);
            ivAvatar = (ImageView) v.findViewById(R.id.ivContactAvatar);
            tvName   = (TextView) v.findViewById(R.id.tvContactName);
            tvPhone  = (TextView) v.findViewById(R.id.tvContactPhone);
        }
    }
}
