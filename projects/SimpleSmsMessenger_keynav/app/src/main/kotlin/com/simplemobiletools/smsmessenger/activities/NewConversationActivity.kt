package com.simplemobiletools.smsmessenger.activities

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.KeyEvent
import android.view.MenuItem
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.simplemobiletools.smsmessenger.adapters.ContactsAdapter
import com.simplemobiletools.smsmessenger.databinding.ActivityNewConversationBinding
import com.simplemobiletools.smsmessenger.helpers.KeyboardNavigationHelper
import com.simplemobiletools.smsmessenger.helpers.SmsHelper

class NewConversationActivity : AppCompatActivity() {

    private lateinit var binding: ActivityNewConversationBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityNewConversationBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = getString(com.simplemobiletools.smsmessenger.R.string.new_conversation)

        setupSearch()
        setupKeyboardNavigation()
    }

    private fun setupSearch() {
        binding.newConversationSearch.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { filterContacts(s.toString()) }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        // Start conversation with raw number if no contact chosen
        binding.startConversationButton.setOnClickListener {
            val number = binding.newConversationSearch.text.toString().trim()
            if (number.isNotEmpty()) openThread(number, number)
        }

        filterContacts("")
    }

    private fun filterContacts(query: String) {
        val contacts = getContacts().filter {
            query.isEmpty() || it.first.contains(query, true) || it.second.contains(query, true)
        }
        val adapter = ContactsAdapter(contacts) { name, number -> openThread(name, number) }
        binding.contactsList.layoutManager = LinearLayoutManager(this)
        binding.contactsList.adapter = adapter
        KeyboardNavigationHelper.setupRecyclerViewKeyNav(binding.contactsList)
    }

    private fun getContacts(): List<Pair<String, String>> {
        val contacts = mutableListOf<Pair<String, String>>()
        val uri = android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI
        val projection = arrayOf(
            android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        try {
            val cursor = contentResolver.query(uri, projection, null, null,
                "${android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC")
            cursor?.use {
                while (it.moveToNext()) {
                    val name = it.getString(0) ?: ""
                    val number = it.getString(1) ?: ""
                    if (name.isNotEmpty() && number.isNotEmpty()) {
                        contacts.add(Pair(name, number))
                    }
                }
            }
        } catch (e: Exception) { e.printStackTrace() }
        return contacts
    }

    private fun openThread(title: String, number: String) {
        Intent(this, ThreadActivity::class.java).apply {
            putExtra("thread_id", 0L)
            putExtra("thread_title", title)
            putExtra("thread_number", number)
            startActivity(this)
        }
        finish()
    }

    private fun setupKeyboardNavigation() {
        KeyboardNavigationHelper.chainFocusViews(
            binding.newConversationSearch,
            binding.startConversationButton,
            binding.contactsList
        )
        binding.newConversationSearch.requestFocus()
    }

    // D-pad: DOWN from search → list
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                if (binding.newConversationSearch.hasFocus()) {
                    binding.contactsList.requestFocus()
                    true
                } else super.onKeyDown(keyCode, event)
            }
            KeyEvent.KEYCODE_DPAD_UP -> {
                if (binding.contactsList.hasFocus()) {
                    binding.newConversationSearch.requestFocus()
                    true
                } else super.onKeyDown(keyCode, event)
            }
            else -> super.onKeyDown(keyCode, event)
        }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            android.R.id.home -> { onBackPressed(); true }
            else -> super.onOptionsItemSelected(item)
        }
    }
}
