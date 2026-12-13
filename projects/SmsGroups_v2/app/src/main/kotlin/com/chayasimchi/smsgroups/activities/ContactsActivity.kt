package com.chayasimchi.smsgroups.activities

import android.content.ContentResolver
import android.content.Intent
import android.os.Bundle
import android.provider.ContactsContract
import android.text.Editable
import android.text.TextWatcher
import android.view.KeyEvent
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.chayasimchi.smsgroups.adapters.ContactsAdapter
import com.chayasimchi.smsgroups.databinding.ActivityContactsBinding
import com.chayasimchi.smsgroups.models.GroupMember

class ContactsActivity : AppCompatActivity() {
    private lateinit var binding: ActivityContactsBinding
    private lateinit var adapter: ContactsAdapter
    private var allContacts = listOf<GroupMember>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityContactsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.title = "בחר איש קשר"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        adapter = ContactsAdapter { contact ->
            val intent = Intent()
            intent.putExtra("member", contact)
            setResult(RESULT_OK, intent)
            finish()
        }
        binding.recyclerContacts.layoutManager = LinearLayoutManager(this)
        binding.recyclerContacts.adapter = adapter

        loadContacts()

        binding.etSearch.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { filterContacts(s.toString()) }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })
    }

    private fun loadContacts() {
        val contacts = mutableListOf<GroupMember>()
        val cursor = contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER,
                ContactsContract.CommonDataKinds.Phone.PHOTO_URI
            ),
            null, null,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
        )
        cursor?.use {
            val nameIdx = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numIdx = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            val photoIdx = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_URI)
            while (it.moveToNext()) {
                val name = it.getString(nameIdx) ?: continue
                val number = it.getString(numIdx) ?: continue
                val photo = if (photoIdx >= 0) it.getString(photoIdx) else null
                contacts.add(GroupMember(groupId = 0, name = name, phoneNumber = number, imagePath = photo))
            }
        }
        allContacts = contacts
        adapter.submitList(contacts)
    }

    private fun filterContacts(query: String) {
        val filtered = if (query.isEmpty()) allContacts
        else allContacts.filter { it.name.contains(query, ignoreCase = true) || it.phoneNumber.contains(query) }
        adapter.submitList(filtered)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> { binding.recyclerContacts.focusSearch(View.FOCUS_UP)?.requestFocus(); return true }
            KeyEvent.KEYCODE_DPAD_DOWN -> { binding.recyclerContacts.focusSearch(View.FOCUS_DOWN)?.requestFocus(); return true }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onSupportNavigateUp(): Boolean { onBackPressedDispatcher.onBackPressed(); return true }
}
