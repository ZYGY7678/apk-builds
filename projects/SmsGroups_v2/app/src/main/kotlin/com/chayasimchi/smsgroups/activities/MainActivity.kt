package com.chayasimchi.smsgroups.activities

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.KeyEvent
import android.view.Menu
import android.view.MenuItem
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.chayasimchi.smsgroups.R
import com.chayasimchi.smsgroups.adapters.GroupsAdapter
import com.chayasimchi.smsgroups.database.AppDatabase
import com.chayasimchi.smsgroups.databinding.ActivityMainBinding
import com.chayasimchi.smsgroups.models.GROUP_SYMBOLS
import com.chayasimchi.smsgroups.models.Group
import com.chayasimchi.smsgroups.utils.Prefs
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private lateinit var adapter: GroupsAdapter
    private lateinit var db: AppDatabase

    override fun onCreate(savedInstanceState: Bundle?) {
        Prefs.init(this)
        if (Prefs.darkMode) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
        }
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)

        db = AppDatabase.getDatabase(this)
        requestPermissions()
        setupRecyclerView()
        observeGroups()

        binding.fabNewGroup.setOnClickListener { openCreateGroup() }
        binding.fabNewGroup.isFocusable = true
    }

    private fun setupRecyclerView() {
        adapter = GroupsAdapter { group ->
            val intent = Intent(this, GroupChatActivity::class.java)
            intent.putExtra("groupId", group.id)
            startActivity(intent)
        }
        binding.recyclerGroups.layoutManager = LinearLayoutManager(this)
        binding.recyclerGroups.adapter = adapter
    }

    private fun observeGroups() {
        lifecycleScope.launch {
            db.groupDao().getAllGroups().collectLatest {
                adapter.submitList(it)
                binding.tvEmpty.visibility = if (it.isEmpty()) android.view.View.VISIBLE else android.view.View.GONE
            }
        }
    }

    private fun openCreateGroup() {
        lifecycleScope.launch {
            val groups = db.groupDao().getAllGroups()
            var count = 0
            groups.collect { list ->
                count = list.size
                return@collect
            }
            if (count >= GROUP_SYMBOLS.size) {
                android.widget.Toast.makeText(this@MainActivity, "הגעת למקסימום קבוצות", android.widget.Toast.LENGTH_SHORT).show()
                return@launch
            }
            startActivity(Intent(this@MainActivity, CreateGroupActivity::class.java))
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_settings -> { startActivity(Intent(this, SettingsActivity::class.java)); true }
            R.id.action_about -> { startActivity(Intent(this, AboutActivity::class.java)); true }
            else -> super.onOptionsItemSelected(item)
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> { binding.recyclerGroups.focusSearch(android.view.View.FOCUS_UP)?.requestFocus(); return true }
            KeyEvent.KEYCODE_DPAD_DOWN -> { binding.recyclerGroups.focusSearch(android.view.View.FOCUS_DOWN)?.requestFocus(); return true }
            KeyEvent.KEYCODE_MENU -> { openOptionsMenu(); return true }
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun requestPermissions() {
        val perms = arrayOf(
            Manifest.permission.SEND_SMS,
            Manifest.permission.RECEIVE_SMS,
            Manifest.permission.READ_SMS,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.READ_EXTERNAL_STORAGE
        )
        val needed = perms.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (needed.isNotEmpty()) ActivityCompat.requestPermissions(this, needed.toTypedArray(), 1)
    }
}
