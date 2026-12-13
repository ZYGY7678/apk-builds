package com.chayasimchi.smsgroups.activities

import android.os.Bundle
import android.view.KeyEvent
import android.view.Menu
import android.view.MenuItem
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.chayasimchi.smsgroups.R
import com.chayasimchi.smsgroups.adapters.MessagesAdapter
import com.chayasimchi.smsgroups.database.AppDatabase
import com.chayasimchi.smsgroups.databinding.ActivityGroupChatBinding
import com.chayasimchi.smsgroups.models.Message
import com.chayasimchi.smsgroups.utils.Prefs
import com.chayasimchi.smsgroups.utils.SmsHelper
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class GroupChatActivity : AppCompatActivity() {
    private lateinit var binding: ActivityGroupChatBinding
    private lateinit var adapter: MessagesAdapter
    private lateinit var db: AppDatabase
    private var groupId: Long = -1
    private var groupSymbol: String = "\""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityGroupChatBinding.inflate(layoutInflater)
        setContentView(binding.root)

        groupId = intent.getLongExtra("groupId", -1)
        db = AppDatabase.getDatabase(this)

        lifecycleScope.launch {
            val group = db.groupDao().getGroupById(groupId) ?: return@launch
            groupSymbol = group.symbol
            supportActionBar?.title = group.name
        }

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        adapter = MessagesAdapter()
        binding.recyclerMessages.layoutManager = LinearLayoutManager(this).apply { stackFromEnd = true }
        binding.recyclerMessages.adapter = adapter

        lifecycleScope.launch {
            db.messageDao().getMessagesForGroup(groupId).collectLatest {
                adapter.submitList(it)
                if (it.isNotEmpty()) binding.recyclerMessages.scrollToPosition(it.size - 1)
            }
        }

        binding.btnSend.setOnClickListener { sendMessage() }
        binding.btnSend.isFocusable = true
    }

    private fun sendMessage() {
        val text = binding.etMessage.text.toString().trim()
        if (text.isEmpty()) return
        lifecycleScope.launch {
            val members = db.groupMemberDao().getMembersOfGroup(groupId)
            SmsHelper.sendGroupMessage(this@GroupChatActivity, members, groupSymbol, text)
            db.messageDao().insertMessage(
                Message(groupId = groupId, senderName = "\"${Prefs.myName}\"", content = text, isOutgoing = true)
            )
            binding.etMessage.setText("")
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> {
                if (!binding.etMessage.hasFocus()) {
                    binding.recyclerMessages.focusSearch(android.view.View.FOCUS_UP)?.requestFocus()
                    return true
                }
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                binding.recyclerMessages.focusSearch(android.view.View.FOCUS_DOWN)?.requestFocus()
                return true
            }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                if (binding.btnSend.hasFocus()) { sendMessage(); return true }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }
}
