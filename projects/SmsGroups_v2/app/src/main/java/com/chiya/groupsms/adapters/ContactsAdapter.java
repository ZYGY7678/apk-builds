package com.chiya.groupsms.adapters;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.chiya.groupsms.R;
import com.chiya.groupsms.models.Contact;

import java.util.List;

public class ContactsAdapter extends RecyclerView.Adapter<ContactsAdapter.ViewHolder> {

    private List<Contact> contacts;
    private Context context;
    private OnContactClickListener listener;
    private boolean selectable;
    private int[] avatarColors = {
            Color.parseColor("#1565C0"),
            Color.parseColor("#2E7D32"),
            Color.parseColor("#C62828"),
            Color.parseColor("#6A1B9A"),
            Color.parseColor("#E65100"),
    };

    public interface OnContactClickListener {
        void onContactClick(Contact contact, int position);
    }

    public ContactsAdapter(Context context, List<Contact> contacts,
                           boolean selectable, OnContactClickListener listener) {
        this.context = context;
        this.contacts = contacts;
        this.selectable = selectable;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_contact, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Contact contact = contacts.get(position);
        holder.tvName.setText(contact.getName());
        holder.tvPhone.setText(contact.getPhone());

        // Avatar initial
        holder.tvInitial.setText(contact.getInitial());
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(avatarColors[position % avatarColors.length]);
        holder.tvInitial.setBackground(bg);

        if (selectable) {
            holder.checkBox.setVisibility(View.VISIBLE);
            holder.checkBox.setChecked(contact.isSelected());
        } else {
            holder.checkBox.setVisibility(View.GONE);
        }

        holder.itemView.setOnClickListener(v -> {
            if (selectable) {
                contact.setSelected(!contact.isSelected());
                holder.checkBox.setChecked(contact.isSelected());
            }
            listener.onContactClick(contact, position);
        });
    }

    @Override
    public int getItemCount() { return contacts.size(); }

    public void updateContacts(List<Contact> newContacts) {
        this.contacts = newContacts;
        notifyDataSetChanged();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvInitial, tvName, tvPhone;
        CheckBox checkBox;

        ViewHolder(View itemView) {
            super(itemView);
            tvInitial = itemView.findViewById(R.id.tvInitial);
            tvName = itemView.findViewById(R.id.tvName);
            tvPhone = itemView.findViewById(R.id.tvPhone);
            checkBox = itemView.findViewById(R.id.checkBox);
        }
    }
}
