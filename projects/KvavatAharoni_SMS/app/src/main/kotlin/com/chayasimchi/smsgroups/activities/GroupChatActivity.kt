package com.chayasimchi.smsgroups.activities

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.view.KeyEvent
import android.view.Menu
import android.view.MenuItem
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.chayasimchi.smsgroups.R
import com.chayasimchi.smsgroups.adapters.MessagesAdapter
import com.chayasimchi.smsgroups.models.Message
import com.chayasimchi.smsgroups.utils.AppPreferences
import com.chayasimchi.smsgroups.utils.GroupRepository
import com.chayasimchi.smsgroups.utils.SmsHelper

class GroupChatActivity : AppCompatActivity() {
    private lateinit var repo: GroupRepository
    private lateinit var prefs: AppPreferences
    private lateinit var adapter: MessagesAdapter
    private lateinit var rvMessages: RecyclerView
    private lateinit var etMessage: EditText
    private var groupId: Long = -1

    private val newMessageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val id = intent.getLongExtra("groupId", -1)
            if (id == groupId) loadMessages()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_group_chat)

        repo = GroupRepository.getInstance(this)
        prefs = AppPreferences.getInstance(this)
        groupId = intent.getLongExtra("groupId", -1)

        val group = repo.getGroups().firstOrNull { it.id == groupId } ?: run { finish(); return }

        setSupportActionBar(findViewById(R.id.toolbar))
        supportActionBar?.title = group.name
        supportActionBar?.subtitle = "סימן: ${group.symbol} | ${group.members.size} חברים"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        rvMessages = findViewById(R.id.rv_messages)
        etMessage = findViewById(R.id.et_message)
        val btnSend = findViewById<ImageButton>(R.id.btn_send)

        val layoutManager = LinearLayoutManager(this)
        layoutManager.stackFromEnd = true
        rvMessages.layoutManager = layoutManager

        adapter = MessagesAdapter(mutableListOf(), repo, prefs)
        rvMessages.adapter = adapter

        loadMessages()

        btnSend.setOnClickListener { sendMessage() }

        etMessage.setOnKeyListener { _, keyCode, event ->
            if (keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN) {
                sendMessage()
                true
            } else false
        }

        registerReceiver(newMessageReceiver, IntentFilter("com.chayasimchi.smsgroups.NEW_MESSAGE"),
            RECEIVER_NOT_EXPORTED)
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.group_chat_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_remove_member -> {
                showRemoveMemberDialog()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun showRemoveMemberDialog() {
        val group = repo.getGroups().firstOrNull { it.id == groupId } ?: return
        if (group.members.isEmpty()) {
            android.widget.Toast.makeText(this, "אין חברים בקבוצה", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        val names = group.members.map { "${it.name} (${it.phoneNumber})" }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("הסרת חבר מהקבוצה")
            .setItems(names) { _, index ->
                val memberToRemove = group.members[index]
                AlertDialog.Builder(this)
                    .setTitle("הסרת חבר")
                    .setMessage("האם להסיר את ${memberToRemove.name} מהקבוצה?")
                    .setPositiveButton("הסר") { _, _ ->
                        group.members.removeAt(index)
                        repo.saveGroup(group)
                        supportActionBar?.subtitle = "סימן: ${group.symbol} | ${group.members.size} חברים"
                        android.widget.Toast.makeText(this, "${memberToRemove.name} הוסר מהקבוצה", android.widget.Toast.LENGTH_SHORT).show()
                    }
                    .setNegativeButton("ביטול", null)
                    .show()
            }
            .setNegativeButton("ביטול", null)
            .show()
    }

    private fun sendMessage() {
        val text = etMessage.text.toString().trim()
        if (text.isEmpty()) return

        val group = repo.getGroups().firstOrNull { it.id == groupId } ?: return
        val phones = group.members.map { it.phoneNumber }

        SmsHelper.sendGroupMessage(this, group.symbol, prefs.myName, text, phones)

        val message = Message(
            id = System.currentTimeMillis(),
            groupId = groupId,
            senderName = "\"${prefs.myName}\"",
            content = text,
            isOutgoing = true
        )
        repo.saveMessage(message)
        etMessage.setText("")
        loadMessages()
    }

    private fun loadMessages() {
        val messages = repo.getMessages(groupId).toMutableList()
        adapter.updateMessages(messages)
        if (messages.isNotEmpty()) rvMessages.scrollToPosition(messages.size - 1)
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(newMessageReceiver)
    }
}