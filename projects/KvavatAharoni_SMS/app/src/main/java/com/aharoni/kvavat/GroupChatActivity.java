package com.aharoni.kvavat;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.support.v4.content.ContextCompat;
import android.support.v7.app.AlertDialog;
import android.support.v7.app.AppCompatActivity;
import android.support.v7.widget.LinearLayoutManager;
import android.support.v7.widget.RecyclerView;
import android.support.v7.widget.Toolbar;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.Toast;

import com.aharoni.kvavat.adapter.MessageAdapter;
import com.aharoni.kvavat.db.DatabaseHelper;
import com.aharoni.kvavat.model.Group;
import com.aharoni.kvavat.model.Message;
import com.aharoni.kvavat.receiver.SmsReceiver;
import com.aharoni.kvavat.util.AppPreferences;
import com.aharoni.kvavat.util.SmsUtil;
import com.aharoni.kvavat.util.SoundUtil;

import java.util.List;

public class GroupChatActivity extends AppCompatActivity {

    private static final int REQUEST_PICK_IMAGE = 101;

    private RecyclerView recyclerMessages;
    private EditText etMessage;
    private ImageButton btnSend;
    private MessageAdapter adapter;
    private List<Message> messages;
    private Group group;
    private DatabaseHelper db;
    private AppPreferences prefs;

    private BroadcastReceiver messageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            long incomingGroupId = intent.getLongExtra(SmsReceiver.EXTRA_GROUP_ID, -1);
            if (incomingGroupId == group.getId()) {
                loadMessages();
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        prefs = AppPreferences.getInstance(this);
        if (prefs.isDarkMode()) setTheme(R.style.AppThemeDark);
        else setTheme(R.style.AppTheme);

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_group_chat);

        db = DatabaseHelper.getInstance(this);
        long groupId = getIntent().getLongExtra("group_id", -1);
        if (groupId == -1) { finish(); return; }

        group = db.getGroupById(groupId);
        if (group == null) { finish(); return; }

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(group.getName());
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        recyclerMessages = findViewById(R.id.recyclerMessages);
        etMessage = findViewById(R.id.etMessage);
        btnSend = findViewById(R.id.btnSend);

        recyclerMessages.setLayoutManager(new LinearLayoutManager(this));
        loadMessages();

        btnSend.setOnClickListener(v -> sendMessage());

        etMessage.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND ||
                (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                        && event.getAction() == KeyEvent.ACTION_DOWN)) {
                sendMessage();
                return true;
            }
            return false;
        });
    }

    private void loadMessages() {
        messages = db.getMessagesForGroup(group.getId());
        adapter = new MessageAdapter(this, messages, prefs);
        recyclerMessages.setAdapter(adapter);
        if (!messages.isEmpty()) recyclerMessages.scrollToPosition(messages.size() - 1);
    }

    private void sendMessage() {
        String text = etMessage.getText().toString().trim();
        if (text.isEmpty()) return;

        String userName = prefs.getUserName();
        if (userName.isEmpty()) {
            Toast.makeText(this, getString(R.string.set_username_first), Toast.LENGTH_SHORT).show();
            startActivity(new Intent(this, SettingsActivity.class));
            return;
        }

        if (group.getMembers().isEmpty()) {
            Toast.makeText(this, getString(R.string.no_members), Toast.LENGTH_SHORT).show();
            return;
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS)
                != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, getString(R.string.sms_permission_needed), Toast.LENGTH_SHORT).show();
            return;
        }

        // Send SMS to all members
        SmsUtil.sendToGroup(this, group, userName, text);

        // Save to DB
        long timestamp = System.currentTimeMillis();
        db.insertMessage(group.getId(), userName, "me", text, timestamp, Message.TYPE_SENT);

        // Play send sound
        SoundUtil.playSendSound(this);

        etMessage.setText("");
        loadMessages();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
            if (!etMessage.hasFocus()) {
                etMessage.requestFocus();
                return true;
            }
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_chat, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == android.R.id.home) {
            onBackPressed();
            return true;
        } else if (id == R.id.action_change_image) {
            pickGroupImage();
            return true;
        } else if (id == R.id.action_delete_group) {
            confirmDeleteGroup();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void pickGroupImage() {
        Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        startActivityForResult(intent, REQUEST_PICK_IMAGE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_PICK_IMAGE && resultCode == RESULT_OK && data != null) {
            Uri imageUri = data.getData();
            if (imageUri != null) {
                db.updateGroupImage(group.getId(), imageUri.toString());
                group = db.getGroupById(group.getId());
            }
        }
    }

    private void confirmDeleteGroup() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.delete_group)
                .setMessage(R.string.delete_group_confirm)
                .setPositiveButton(R.string.yes, (d, w) -> {
                    db.deleteGroup(group.getId());
                    finish();
                })
                .setNegativeButton(R.string.no, null)
                .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        registerReceiver(messageReceiver, new IntentFilter(SmsReceiver.ACTION_NEW_MESSAGE));
    }

    @Override
    protected void onPause() {
        super.onPause();
        try { unregisterReceiver(messageReceiver); } catch (Exception ignored) {}
    }
}
