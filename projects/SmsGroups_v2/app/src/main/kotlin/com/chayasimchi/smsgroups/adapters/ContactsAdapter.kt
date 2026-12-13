package com.chayasimchi.smsgroups.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.chayasimchi.smsgroups.R
import com.chayasimchi.smsgroups.models.Contact

class ContactsAdapter(
    private val contacts: MutableList<Contact>,
    private val onClick: (Contact) -> Unit
) : RecyclerView.Adapter<ContactsAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvName: TextView = view.findViewById(R.id.tv_contact_name)
        val tvPhone: TextView = view.findViewById(R.id.tv_contact_phone)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_contact, parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val c = contacts[position]
        holder.tvName.text = c.name
        holder.tvPhone.text = c.phoneNumber
        holder.itemView.setOnClickListener { onClick(c) }
        holder.itemView.isFocusable = true
    }

    override fun getItemCount() = contacts.size
}