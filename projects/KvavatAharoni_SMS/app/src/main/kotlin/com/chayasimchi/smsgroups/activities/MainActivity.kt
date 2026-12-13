package com.chayasimchi.smsgroups.activities

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.view.Menu
import android.view.MenuItem
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.chayasimchi.smsgroups.R
import com.chayasimchi.smsgroups.adapters.GroupsAdapter
import com.chayasimchi.smsgroups.models.Group
import com.chayasimchi.smsgroups.utils.AppPreferences
import com.chayasimchi.smsgroups.utils.GroupRepository
import com.google.android.material.floatingactionbutton.FloatingActionButton

class MainActivity : AppCompatActivity() {
    private lateinit var repo: GroupRepository
    private lateinit var adapter: GroupsAdapter
    private lateinit var rvGroups: RecyclerView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyTheme()
        setContentView(R.layout.activity_main)
        setSupportActionBar(findViewById(R.id.toolbar))

        repo = GroupRepository.getInstance(this)
        rvGroups = findViewById(R.id.rv_groups)
        rvGroups.layoutManager = LinearLayoutManager(this)

        adapter = GroupsAdapter(
            groups = mutableListOf(),
            onClick = { group ->
                val intent = Intent(this, GroupChatActivity::class.java)
                intent.putExtra("groupId", group.id)
                startActivity(intent)
            },
            onLongClick = { group ->
                showDeleteGroupDialog(group)
            }
        )
        rvGroups.adapter = adapter

        val fab = findViewById<FloatingActionButton>(R.id.fab_new_group)
        fab.setOnClickListener {
            val groups = repo.getGroups()
            if (groups.size >= AppPreferences.GROUP_SYMBOLS.size) {
                android.widget.Toast.makeText(this, "מקסימום 4 קבוצות", android.widget.Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            startActivity(Intent(this, CreateGroupActivity::class.java))
        }
    }

    private fun showDeleteGroupDialog(group: Group) {
        AlertDialog.Builder(this)
            .setTitle("מחיקת קבוצה")
            .setMessage("האם למחוק את הקבוצה \"${group.name}\"?\nכל ההודעות ימחקו לצמיתות.")
            .setPositiveButton("מחק") { _, _ ->
                repo.deleteGroup(group.id)
                loadGroups()
                android.widget.Toast.makeText(this, "הקבוצה נמחקה", android.widget.Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("ביטול", null)
            .show()
    }

    override fun onResume() {
        super.onResume()
        loadGroups()
    }

    private fun loadGroups() {
        val groups = repo.getGroups().toMutableList()
        adapter.updateGroups(groups)
    }

    private fun applyTheme() {
        val prefs = AppPreferences.getInstance(this)
        if (prefs.isDarkMode) {
            setTheme(R.style.Theme_SmsGroups_Dark)
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_settings -> {
                startActivity(Intent(this, SettingsActivity::class.java))
                true
            }
            R.id.action_about -> {
                startActivity(Intent(this, AboutActivity::class.java))
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN || keyCode == KeyEvent.KEYCODE_DPAD_UP) {
            rvGroups.requestFocus()
        }
        return super.onKeyDown(keyCode, event)
    }
}