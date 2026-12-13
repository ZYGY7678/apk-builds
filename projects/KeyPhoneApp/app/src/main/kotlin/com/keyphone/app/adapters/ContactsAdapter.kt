package com.keyphone.app.adapters

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.TextView
import com.keyphone.app.R
import com.keyphone.app.models.Contact
import com.keyphone.app.utils.PhoneFormatter

/**
 * אדפטר משותף לאנשי קשר ומועדפים - סעיפים 15,25,26,30 במפרט
 */
class ContactsAdapter(
    private val context: Context,
    private var items: List<Contact>
) : BaseAdapter() {

    var selectedPosition: Int = 0

    fun updateItems(newItems: List<Contact>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun getCount(): Int = items.size
    override fun getItem(position: Int): Contact = items[position]
    override fun getItemId(position: Int): Long = items[position].id

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val view = convertView ?: LayoutInflater.from(context)
            .inflate(R.layout.item_contact_row, parent, false)

        val contact = items[position]
        view.findViewById<TextView>(R.id.contact_name).text =
            (if (contact.isFavorite) "★ " else "") + contact.name
        view.findViewById<TextView>(R.id.contact_number).text =
            PhoneFormatter.format(contact.phoneNumber)

        return view
    }
}