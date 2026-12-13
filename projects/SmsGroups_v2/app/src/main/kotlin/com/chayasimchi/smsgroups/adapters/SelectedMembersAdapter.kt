package com.chayasimchi.smsgroups.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.chayasimchi.smsgroups.R
import com.chayasimchi.smsgroups.models.Contact

class SelectedMembersAdapter(
    private val members: MutableList<Contact>,
    private val onRemove: (Contact) -> Unit
) : RecyclerView.Adapter<SelectedMembersAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvName: TextView = view.findViewById(R.id.tv_member_name)
        val tvPhone: TextView = view.findViewById(R.id.tv_member_phone)
        val btnRemove: ImageButton = view.findViewById(R.id.btn_remove)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_selected_member, parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val m = members[position]
        holder.tvName.text = m.name
        holder.tvPhone.text = m.phoneNumber
        holder.btnRemove.setOnClickListener { onRemove(m) }
        holder.itemView.isFocusable = true
    }

    override fun getItemCount() = members.size
}