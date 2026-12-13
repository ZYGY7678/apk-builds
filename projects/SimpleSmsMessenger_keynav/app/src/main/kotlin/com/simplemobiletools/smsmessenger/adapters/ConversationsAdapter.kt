package com.simplemobiletools.smsmessenger.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.simplemobiletools.smsmessenger.R
import com.simplemobiletools.smsmessenger.helpers.Conversation
import java.text.SimpleDateFormat
import java.util.*

class ConversationsAdapter(
    private val conversations: ArrayList<Conversation>,
    private val onItemClick: (Conversation) -> Unit
) : RecyclerView.Adapter<ConversationsAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val title: TextView = view.findViewById(R.id.conversation_title)
        val snippet: TextView = view.findViewById(R.id.conversation_snippet)
        val date: TextView = view.findViewById(R.id.conversation_date)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_conversation, parent, false)
        // Make items focusable for keyboard navigation
        view.isFocusable = true
        view.isFocusableInTouchMode = true
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val conversation = conversations[position]
        holder.title.text = conversation.title.ifEmpty { conversation.phoneNumber }
        holder.snippet.text = conversation.snippet
        holder.date.text = formatDate(conversation.date)

        // Bold unread
        val typeface = if (!conversation.read) android.graphics.Typeface.DEFAULT_BOLD
                       else android.graphics.Typeface.DEFAULT
        holder.title.typeface = typeface
        holder.snippet.typeface = typeface

        holder.itemView.setOnClickListener { onItemClick(conversation) }

        // Highlight on focus (D-pad)
        holder.itemView.setOnFocusChangeListener { v, hasFocus ->
            v.isSelected = hasFocus
        }
    }

    override fun getItemCount() = conversations.size

    private fun formatDate(timestamp: Int): String {
        val date = Date(timestamp.toLong() * 1000)
        val now = Calendar.getInstance()
        val cal = Calendar.getInstance().apply { time = date }
        return if (now.get(Calendar.DATE) == cal.get(Calendar.DATE)) {
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(date)
        } else {
            SimpleDateFormat("dd/MM", Locale.getDefault()).format(date)
        }
    }
}
