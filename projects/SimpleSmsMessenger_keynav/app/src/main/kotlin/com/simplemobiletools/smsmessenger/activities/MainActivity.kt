package com.simplemobiletools.smsmessenger.activities

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.Menu
import android.view.MenuItem
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.simplemobiletools.smsmessenger.R
import com.simplemobiletools.smsmessenger.adapters.ConversationsAdapter
import com.simplemobiletools.smsmessenger.databinding.ActivityMainBinding
import com.simplemobiletools.smsmessenger.helpers.KeyboardNavigationHelper
import com.simplemobiletools.smsmessenger.helpers.SmsHelper

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var adapter: ConversationsAdapter? = null
    private val PERMISSIONS_REQUEST = 100

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)

        binding.fab.setOnClickListener {
            startActivity(Intent(this, NewConversationActivity::class.java))
        }

        // ---- Keyboard navigation: FAB focusable ----
        binding.fab.isFocusable = true
        binding.fab.isFocusableInTouchMode = true

        if (hasRequiredPermissions()) {
            initConversationsList()
        } else {
            requestPermissions()
        }
    }

    private fun initConversationsList() {
        val conversations = SmsHelper.getConversations(this)

        if (conversations.isEmpty()) {
            binding.conversationsList.visibility = View.GONE
            binding.noConversationsPlaceholder.visibility = View.VISIBLE
        } else {
            binding.conversationsList.visibility = View.VISIBLE
            binding.noConversationsPlaceholder.visibility = View.GONE

            adapter = ConversationsAdapter(conversations) { conversation ->
                Intent(this, ThreadActivity::class.java).apply {
                    putExtra("thread_id", conversation.threadId)
                    putExtra("thread_title", conversation.title)
                    putExtra("thread_number", conversation.phoneNumber)
                    startActivity(this)
                }
            }

            binding.conversationsList.apply {
                layoutManager = LinearLayoutManager(this@MainActivity)
                adapter = this@MainActivity.adapter
            }

            // ---- Setup D-pad / keyboard navigation on list ----
            KeyboardNavigationHelper.setupRecyclerViewKeyNav(binding.conversationsList)
        }
    }

    // ---- Handle hardware keyboard / D-pad at activity level ----
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                binding.conversationsList.requestFocus()
                super.onKeyDown(keyCode, event)
            }
            KeyEvent.KEYCODE_N -> {
                // Press N to start new conversation
                startActivity(Intent(this, NewConversationActivity::class.java))
                true
            }
            KeyEvent.KEYCODE_S -> {
                // Press S to open settings
                startActivity(Intent(this, SettingsActivity::class.java))
                true
            }
            else -> super.onKeyDown(keyCode, event)
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.new_conversation -> {
                startActivity(Intent(this, NewConversationActivity::class.java))
                true
            }
            R.id.settings -> {
                startActivity(Intent(this, SettingsActivity::class.java))
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    override fun onResume() {
        super.onResume()
        if (hasRequiredPermissions()) {
            initConversationsList()
        }
    }

    private fun hasRequiredPermissions(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
        return ActivityCompat.checkSelfPermission(this, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED &&
               ActivityCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED &&
               ActivityCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(
                    Manifest.permission.READ_SMS,
                    Manifest.permission.SEND_SMS,
                    Manifest.permission.RECEIVE_SMS,
                    Manifest.permission.READ_CONTACTS,
                    Manifest.permission.READ_PHONE_STATE
                ),
                PERMISSIONS_REQUEST
            )
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERMISSIONS_REQUEST && grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            initConversationsList()
        }
    }
}
