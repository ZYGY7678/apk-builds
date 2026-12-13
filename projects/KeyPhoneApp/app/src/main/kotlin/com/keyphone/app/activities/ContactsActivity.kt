package com.keyphone.app.activities

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.widget.ListView
import com.keyphone.app.R
import com.keyphone.app.adapters.ContactsAdapter
import com.keyphone.app.data.ContactsRepository
import com.keyphone.app.models.Contact
import com.keyphone.app.utils.KeyNavigation
import com.keyphone.app.utils.KeyNavigationListener

/**
 * מסך אנשי קשר - סעיף 15,26 במפרט
 */
open class ContactsActivity : Activity(), KeyNavigationListener {

    protected lateinit var repository: ContactsRepository
    protected lateinit var adapter: ContactsAdapter
    protected lateinit var listView: ListView
    protected var contacts: List<Contact> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_contacts)

        repository = ContactsRepository(this)
        listView = findViewById(R.id.contacts_list)
        listView.isFocusable = true
        listView.isFocusableInTouchMode = true
        listView.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                adapter.selectedPosition = position
            }
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
        }

        loadContacts()
        listView.requestFocus()

        listView.setOnItemClickListener { _, _, position, _ ->
            adapter.selectedPosition = position
            adapter.notifyDataSetChanged()
        }
    }

    protected open fun loadContacts() {
        contacts = repository.getAllContacts()
        bindAdapter()
    }

    protected fun bindAdapter() {
        if (!::adapter.isInitialized) {
            adapter = ContactsAdapter(this, contacts)
            listView.adapter = adapter
        } else {
            adapter.updateItems(contacts)
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (KeyNavigation.handle(keyCode, this)) return true
        return super.onKeyDown(keyCode, event)
    }

    override fun onNavigateUp() {
        if (adapter.selectedPosition > 0) {
            adapter.selectedPosition--
            adapter.notifyDataSetChanged()
        }
    }

    override fun onNavigateDown() {
        if (adapter.selectedPosition < contacts.size - 1) {
            adapter.selectedPosition++
            adapter.notifyDataSetChanged()
        }
    }

    override fun onConfirm() {
        // OK פותח את פרטי איש הקשר (סעיף 7) - כאן פשוט מציג חיוג ישיר
        onGreenKey()
    }

    override fun onGreenKey() {
        if (contacts.isEmpty()) return
        dial(contacts[adapter.selectedPosition].phoneNumber)
    }

    override fun onRedKey() { finish() }
    override fun onNavigateBack() { finish() }
    override fun onOpenOptions() { }
    override fun onDigit(digit: Char) { }
    override fun onStar() { }
    override fun onHash() {
        startActivity(Intent(this, SearchActivity::class.java))
    }

    protected fun dial(number: String) {
        val intent = Intent(Intent.ACTION_CALL)
        intent.data = Uri.parse("tel:$number")
        startActivity(intent)
    }
}