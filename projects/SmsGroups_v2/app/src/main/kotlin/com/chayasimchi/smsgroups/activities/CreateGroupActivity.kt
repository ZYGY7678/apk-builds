package com.chayasimchi.smsgroups.activities

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.chayasimchi.smsgroups.adapters.SelectedMembersAdapter
import com.chayasimchi.smsgroups.database.AppDatabase
import com.chayasimchi.smsgroups.databinding.ActivityCreateGroupBinding
import com.chayasimchi.smsgroups.models.GROUP_SYMBOLS
import com.chayasimchi.smsgroups.models.Group
import com.chayasimchi.smsgroups.models.GroupMember
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class CreateGroupActivity : AppCompatActivity() {
    private lateinit var binding: ActivityCreateGroupBinding
    private lateinit var db: AppDatabase
    private val selectedMembers = mutableListOf<GroupMember>()
    private lateinit var membersAdapter: SelectedMembersAdapter
    private var groupImageUri: String? = null

    private val pickImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            groupImageUri = it.toString()
            binding.ivGroupImage.setImageURI(it)
        }
    }

    private val pickContact = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            result.data?.getParcelableExtra<GroupMember>("member")?.let { member ->
                if (selectedMembers.none { it.phoneNumber == member.phoneNumber }) {
                    selectedMembers.add(member)
                    membersAdapter.submitList(selectedMembers.toList())
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCreateGroupBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.title = "קבוצה חדשה"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        db = AppDatabase.getDatabase(this)

        membersAdapter = SelectedMembersAdapter { member ->
            selectedMembers.remove(member)
            membersAdapter.submitList(selectedMembers.toList())
        }
        binding.recyclerMembers.layoutManager = LinearLayoutManager(this)
        binding.recyclerMembers.adapter = membersAdapter

        binding.ivGroupImage.setOnClickListener { pickImage.launch("image/*") }
        binding.btnAddContact.setOnClickListener {
            startActivity(Intent(this, ContactsActivity::class.java))
        }
        binding.btnCreate.setOnClickListener { createGroup() }
        binding.btnCreate.isFocusable = true
    }

    private fun createGroup() {
        val name = binding.etGroupName.text.toString().trim()
        if (name.isEmpty()) { Toast.makeText(this, "הכנס שם קבוצה", Toast.LENGTH_SHORT).show(); return }
        if (selectedMembers.isEmpty()) { Toast.makeText(this, "הוסף לפחות חבר אחד", Toast.LENGTH_SHORT).show(); return }

        lifecycleScope.launch {
            val existing = db.groupDao().getAllGroups().first()
            if (existing.size >= GROUP_SYMBOLS.size) {
                Toast.makeText(this@CreateGroupActivity, "מקסימום קבוצות הגיע", Toast.LENGTH_SHORT).show()
                return@launch
            }
            val symbol = GROUP_SYMBOLS[existing.size]
            val groupId = db.groupDao().insertGroup(Group(name = name, symbol = symbol, imagePath = groupImageUri))
            for (member in selectedMembers) {
                db.groupMemberDao().insertMember(member.copy(groupId = groupId))
            }
            Toast.makeText(this@CreateGroupActivity, "קבוצה נוצרה! סימן: $symbol", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> { currentFocus?.focusSearch(android.view.View.FOCUS_UP)?.requestFocus(); return true }
            KeyEvent.KEYCODE_DPAD_DOWN -> { currentFocus?.focusSearch(android.view.View.FOCUS_DOWN)?.requestFocus(); return true }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> { currentFocus?.performClick(); return true }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onSupportNavigateUp(): Boolean { onBackPressedDispatcher.onBackPressed(); return true }
}
