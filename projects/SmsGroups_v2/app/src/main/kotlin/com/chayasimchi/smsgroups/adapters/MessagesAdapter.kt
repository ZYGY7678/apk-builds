package com.chayasimchi.smsgroups.adapters

import android.graphics.Typeface
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.chayasimchi.smsgroups.R
import com.chayasimchi.smsgroups.models.Message
import com.chayasimchi.smsgroups.utils.AppPreferences
import com.chayasimchi.smsgroups.utils.GroupRepository

class MessagesAdapter(
    private val messages: MutableList<Message>,
    private val repo: GroupRepository,
    private val prefs: AppPreferences
) : RecyclerView.Adapter<MessagesAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvSender: TextView = view.findViewById(R.id.tv_sender)
        val tvContent: TextView = view.findViewById(R.id.tv_content)
        val tvTime: TextView = view.findViewById(R.id.tv_time)
        val ivAvatar: ImageView = view.findViewById(R.id.iv_avatar)
        val tvAvatarLetter: TextView = view.findViewById(R.id.tv_avatar_letter)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val layout = if (viewType == 1) R.layout.item_message_outgoing else R.layout.item_message_incoming
        return ViewHolder(LayoutInflater.from(parent.context).inflate(layout, parent, false))
    }

    override fun getItemViewType(position: Int) = if (messages[position].isOutgoing) 1 else 0

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val msg = messages[position]
        holder.tvSender.text = msg.senderName
        holder.tvContent.text = msg.content
        holder.tvTime.text = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
            .format(java.util.Date(msg.timestamp))

        // Apply font settings
        holder.tvContent.textSize = prefs.fontSize.toFloat()
        if (prefs.fontFamily != "default") {
            holder.tvContent.typeface = Typeface.create(prefs.fontFamily, Typeface.NORMAL)
        }

        // Avatar
        val imagePath = if (msg.senderPhone.isNotEmpty()) repo.getContactImage(msg.senderPhone) else null
        if (imagePath != null) {
            holder.ivAvatar.setImageURI(Uri.parse(imagePath))
            holder.ivAvatar.visibility = View.VISIBLE
            holder.tvAvatarLetter.visibility = View.GONE
        } else {
            holder.ivAvatar.visibility = View.GONE
            holder.tvAvatarLetter.visibility = View.VISIBLE
            // Strip quotes for letter
            val cleanName = msg.senderName.replace("\"", "")
            holder.tvAvatarLetter.text = cleanName.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
        }
    }

    override fun getItemCount() = messages.size

    fun updateMessages(newMessages: MutableList<Message>) {
        messages.clear()
        messages.addAll(newMessages)
        notifyDataSetChanged()
    }
}