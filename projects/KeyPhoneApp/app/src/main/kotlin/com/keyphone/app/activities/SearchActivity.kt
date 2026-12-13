package com.keyphone.app.activities

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.widget.ListView
import android.widget.TextView
import com.keyphone.app.R
import com.keyphone.app.adapters.ContactsAdapter
import com.keyphone.app.data.ContactsRepository
import com.keyphone.app.utils.KeyNavigation
import com.keyphone.app.utils.KeyNavigationListener
import com.keyphone.app.utils.T9Engine

/**
 * מסך חיפוש עם תמיכה ב-T9 - סעיפים 17,18 במפרט
 */
class SearchActivity : Activity(), KeyNavigationListener {

    private lateinit var repository: ContactsRepository
    private lateinit var adapter: ContactsAdapter
    private lateinit var queryView: TextView
    private val digitsQuery = StringBuilder()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_search)

        repository = ContactsRepository(this)
        queryView = findViewById(R.id.search_query)

        val list = findViewById<ListView>(R.id.search_results)
        adapter = ContactsAdapter(this, emptyList())
        list.adapter = adapter
        list.isFocusable = true
        list.isFocusableInTouchMode = true
        list.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                adapter.selectedPosition = position
            }
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (KeyNavigation.handle(keyCode, this)) return true
        return super.onKeyDown(keyCode, event)
    }

    override fun onDigit(digit: Char) {
        digitsQuery.append(digit)
        runSearch()
    }

    private fun runSearch() {
        queryView.text = digitsQuery.toString()
        val all = repository.getAllContacts()
        // תמיכה גם בחיפוש T9 לפי שם וגם בהתאמת מספר ישירה - סעיפים 17,18
        val results = all.filter {
            T9Engine.matches(it.name, digitsQuery.toString()) ||
                it.phoneNumber.contains(digitsQuery.toString())
        }
        adapter.updateItems(results)
    }

    override fun onNavigateUp() {
        if (adapter.selectedPosition > 0) {
            adapter.selectedPosition--
            adapter.notifyDataSetChanged()
        }
    }

    override fun onNavigateDown() {
        adapter.selectedPosition++
        adapter.notifyDataSetChanged()
    }

    override fun onConfirm() { onGreenKey() }

    override fun onGreenKey() {
        if (adapter.count == 0) return
        val contact = adapter.getItem(adapter.selectedPosition)
        val intent = Intent(Intent.ACTION_CALL)
        intent.data = Uri.parse("tel:${contact.phoneNumber}")
        startActivity(intent)
    }

    override fun onRedKey() {
        if (digitsQuery.isNotEmpty()) {
            digitsQuery.deleteCharAt(digitsQuery.length - 1)
            runSearch()
        } else {
            finish()
        }
    }

    override fun onNavigateBack() { finish() }
    override fun onOpenOptions() {}
    override fun onStar() {}
    override fun onHash() {}
}