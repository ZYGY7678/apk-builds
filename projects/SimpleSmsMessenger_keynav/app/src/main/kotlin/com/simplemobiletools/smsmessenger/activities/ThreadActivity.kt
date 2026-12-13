package com.simplemobiletools.smsmessenger.activities

import android.os.Bundle
import android.view.KeyEvent
import android.view.MenuItem
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.simplemobiletools.smsmessenger.R
import com.simplemobiletools.smsmessenger.adapters.MessagesAdapter
import com.simplemobiletools.smsmessenger.databinding.ActivityThreadBinding
import com.simplemobiletools.smsmessenger.helpers.KeyboardNavigationHelper
import com.simplemobiletools.smsmessenger.helpers.SmsHelper

class ThreadActivity : AppCompatActivity() {

    private lateinit var binding: ActivityThreadBinding
    private var threadId: Long = 0
    private var threadTitle: String = ""
    private var threadNumber: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityThreadBinding.inflate(layoutInflater)
        setContentView(binding.root)

        threadId = intent.getLongExtra("thread_id", 0)
        threadTitle = intent.getStringExtra("thread_title") ?: ""
        threadNumber = intent.getStringExtra("thread_number") ?: ""

        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            title = threadTitle
            setDisplayHomeAsUpEnabled(true)
        }

        SmsHelper.markThreadAsRead(this, threadId)
        loadMessages()
        setupSendButton()
        setupKeyboardNavigation()
    }

    private fun loadMessages() {
        val messages = SmsHelper.getMessages(this, threadId)
        val adapter = MessagesAdapter(messages)
        binding.messagesList.apply {
            layoutManager = LinearLayoutManager(this@ThreadActivity).also { it.stackFromEnd = true }
            this.adapter = adapter
            scrollToPosition(messages.size - 1)
        }
        KeyboardNavigationHelper.setupRecyclerViewKeyNav(binding.messagesList)
    }

    private fun setupSendButton() {
        binding.sendMessageButton.setOnClickListener { sendMessage() }

        // Enter key in message box sends (if not multiline focus needed)
        binding.messageText.setOnKeyListener { _, keyCode, event ->
            if (event.action == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_ENTER) {
                // Shift+Enter = newline, plain Enter = send
                if (!event.isShiftPressed) {
                    sendMessage()
                    return@setOnKeyListener true
                }
            }
            false
        }
    }

    private fun setupKeyboardNavigation() {
        // Chain: message list → message text field → send button
        KeyboardNavigationHelper.chainFocusViews(
            binding.messagesList,
            binding.messageText,
            binding.sendMessageButton
        )

        // Focus message input by default
        binding.messageText.requestFocus()
    }

    // ---- Hardware keyboard navigation ----
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> {
                // Navigate up to message list when at top of input
                if (!binding.messageText.hasFocus()) {
                    binding.messagesList.requestFocus()
                    true
                } else super.onKeyDown(keyCode, event)
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                // Navigate to message input when list is focused
                if (binding.messagesList.hasFocus()) {
                    binding.messageText.requestFocus()
                    true
                } else super.onKeyDown(keyCode, event)
            }
            else -> super.onKeyDown(keyCode, event)
        }
    }

    private fun sendMessage() {
        val body = binding.messageText.text.toString().trim()
        if (body.isEmpty()) return

        SmsHelper.sendSms(this, threadNumber, body)
        binding.messageText.text?.clear()
        loadMessages()
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            android.R.id.home -> { onBackPressed(); true }
            else -> super.onOptionsItemSelected(item)
        }
    }
}
