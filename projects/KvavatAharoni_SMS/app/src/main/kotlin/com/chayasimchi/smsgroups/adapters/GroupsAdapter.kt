package com.chayasimchi.smsgroups.adapters

import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.chayasimchi.smsgroups.R
import com.chayasimchi.smsgroups.models.Group

class GroupsAdapter(
    private val groups: MutableList<Group>,
    private val onClick: (Group) -> Unit,
    private val onLongClick: (Group) -> Unit
) : RecyclerView.Adapter<GroupsAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvName: TextView = view.findViewById(R.id.tv_group_name)
        val tvSymbol: TextView = view.findViewById(R.id.tv_group_symbol)
        val tvMembers: TextView = view.findViewById(R.id.tv_members_count)
        val ivImage: ImageView = view.findViewById(R.id.iv_group_image)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_group, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val group = groups[position]
        holder.tvName.text = group.name
        holder.tvSymbol.text = "סימן: ${group.symbol}"
        holder.tvMembers.text = "${group.members.size} חברים"
        if (group.imagePath != null) {
            holder.ivImage.setImageURI(Uri.parse(group.imagePath))
        } else {
            holder.ivImage.setImageResource(R.drawable.ic_group_default)
        }
        holder.itemView.setOnClickListener { onClick(group) }
        holder.itemView.setOnLongClickListener {
            onLongClick(group)
            true
        }
        holder.itemView.isFocusable = true
        holder.itemView.isFocusableInTouchMode = true
    }

    override fun getItemCount() = groups.size

    fun updateGroups(newGroups: MutableList<Group>) {
        groups.clear()
        groups.addAll(newGroups)
        notifyDataSetChanged()
    }
}