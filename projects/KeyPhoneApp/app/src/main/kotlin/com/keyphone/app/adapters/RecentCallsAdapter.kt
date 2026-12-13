package com.keyphone.app.adapters

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.TextView
import com.keyphone.app.R
import com.keyphone.app.models.CallItem
import com.keyphone.app.models.CallType
import com.keyphone.app.utils.DateFormatter
import com.keyphone.app.utils.PhoneFormatter

/**
 * אדפטר לרשימת שיחות אחרונות - סעיפים 9,10,12,39 במפרט.
 * תומך ב-Focus ברור לניווט במקשים (סעיף 30).
 */
class RecentCallsAdapter(
    private val context: Context,
    private var items: List<CallItem>
) : BaseAdapter() {

    var selectedPosition: Int = 0

    fun updateItems(newItems: List<CallItem>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun getCount(): Int = items.size
    override fun getItem(position: Int): CallItem = items[position]
    override fun getItemId(position: Int): Long = items[position].id

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val view = convertView ?: LayoutInflater.from(context)
            .inflate(R.layout.item_call_row, parent, false)

        val item = items[position]
        val nameView = view.findViewById<TextView>(R.id.call_name)
        val numberView = view.findViewById<TextView>(R.id.call_number)
        val typeView = view.findViewById<TextView>(R.id.call_type)
        val timeView = view.findViewById<TextView>(R.id.call_time)
        val countView = view.findViewById<TextView>(R.id.call_count)

        nameView.text = item.contactName ?: context.getString(R.string.unsaved_number)
        numberView.text = PhoneFormatter.format(item.phoneNumber)
        timeView.text = DateFormatter.formatCallTime(item.timestamp)

        typeView.text = when (item.callType) {
            CallType.INCOMING -> "↑ " + context.getString(R.string.incoming_call)
            CallType.OUTGOING -> "↓ " + context.getString(R.string.outgoing_call)
            CallType.MISSED -> "● " + context.getString(R.string.missed_call)
        }
        // אין להסתמך רק על צבע לזיהוי סוג השיחה (סעיף 10) - הטקסט/אייקון תמיד מוצג
        if (item.callType == CallType.MISSED) {
            typeView.setTextColor(context.resources.getColor(R.color.missed_call_color))
        }

        countView.text = if (item.count > 1) "${item.count} שיחות" else ""

        return view
    }
}