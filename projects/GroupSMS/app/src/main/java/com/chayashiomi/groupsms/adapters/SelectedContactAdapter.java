package com.chayashiomi.groupsms.adapters;

import android.content.Context;
import android.support.v7.widget.RecyclerView;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import com.chayashiomi.groupsms.R;
import com.chayashiomi.groupsms.models.Contact;
import com.chayashiomi.groupsms.utils.ImageHelper;

import java.util.List;

public class SelectedContactAdapter extends RecyclerView.Adapter<SelectedContactAdapter.ViewHolder> {

    public interface RemoveListener {
        void onRemove(Contact contact);
    }

    private Context context;
    private List<Contact> contacts;
    private RemoveListener listener;

    public SelectedContactAdapter(Context ctx, List<Contact> contacts, RemoveListener listener) {
        this.context  = ctx;
        this.contacts = contacts;
        this.listener = listener;
    }

    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(context).inflate(R.layout.item_selected_contact, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(ViewHolder holder, int position) {
        final Contact contact = contacts.get(position);
        holder.tvName.setText(contact.getName());

        int color = ImageHelper.getAvatarColor(contact.getName());
        ImageHelper.loadAvatar(holder.ivAvatar, contact.getImagePath(), contact.getName(), color);

        holder.btnRemove.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { listener.onRemove(contact); }
        });
        holder.btnRemove.setFocusable(true);
    }

    @Override
    public int getItemCount() { return contacts.size(); }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView ivAvatar;
        TextView tvName;
        ImageButton btnRemove;

        ViewHolder(View v) {
            super(v);
            ivAvatar  = (ImageView) v.findViewById(R.id.ivSelectedAvatar);
            tvName    = (TextView) v.findViewById(R.id.tvSelectedName);
            btnRemove = (ImageButton) v.findViewById(R.id.btnRemoveContact);
        }
    }
}
