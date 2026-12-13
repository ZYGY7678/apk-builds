package com.chayashiomi.groupsms.activities;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Typeface;
import android.os.Bundle;
import android.support.v7.app.AppCompatActivity;
import android.support.v7.widget.LinearLayoutManager;
import android.support.v7.widget.RecyclerView;
import android.text.TextUtils;
import android.view.KeyEvent;
import android.view.MenuItem;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;

import com.chayashiomi.groupsms.R;
import com.chayashiomi.groupsms.adapters.MessageAdapter;
import com.chayashiomi.groupsms.models.Group;
import com.chayashiomi.groupsms.models.Message;
import com.chayashiomi.groupsms.receivers.SmsReceiver;
import com.chayashiomi.groupsms.utils.DataManager;
import com.chayashiomi.groupsms.utils.PrefsManager;
import com.chayashiomi.groupsms.utils.SmsHelper;
import com.chayashiomi.groupsms.utils.SoundHelper;

import java.util.List;

public class ChatActivity extends AppCompatActivity {

    private RecyclerView recyclerMessages;
    private EditText etMessage;
    private ImageButton btnSend;
    private MessageAdapter adapter;
    private Group group;
    private String groupId;

    private BroadcastReceiver newMsgReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String gid = intent.getStringExtra(SmsReceiver.EXTRA_GROUP_ID);
            if (groupId != null && groupId.equals(gid)) {
                loadMessages();
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (PrefsManager.getInstance(this).isDarkMode()) {
            setTheme(R.style.AppTheme_Dark);
        }

        setContentView(R.layout.activity_chat);

        groupId = getIntent().getStringExtra("group_id");
        group   = DataManager.getInstance(this).findGroupById(groupId);

        if (group == null) { finish(); return; }

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(group.getName());
            getSupportActionBar().setSubtitle(group.getSymbol() + " · " + group.getMembers().size() + " חברים");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        recyclerMessages = (RecyclerView) findViewById(R.id.recyclerMessages);
        etMessage        = (EditText) findViewById(R.id.etMessage);
        btnSend          = (ImageButton) findViewById(R.id.btnSend);

        recyclerMessages.setLayoutManager(new LinearLayoutManager(this));

        // Apply font settings
        PrefsManager prefs = PrefsManager.getInstance(this);
        etMessage.setTextColor(prefs.getFontColor());
        etMessage.setTextSize(prefs.getFontSize());

        btnSend.setNextFocusLeftId(R.id.etMessage);
        etMessage.setNextFocusRightId(R.id.btnSend);

        btnSend.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { sendMessage(); }
        });

        etMessage.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_SEND) {
                    sendMessage();
                    return true;
                }
                return false;
            }
        });

        loadMessages();
    }

    private void loadMessages() {
        List<Message> messages = DataManager.getInstance(this).loadMessages(groupId);
        if (adapter == null) {
            adapter = new MessageAdapter(this, messages, group);
            recyclerMessages.setAdapter(adapter);
        } else {
            adapter.updateMessages(messages);
        }
        if (!messages.isEmpty()) {
            recyclerMessages.scrollToPosition(messages.size() - 1);
        }
    }

    private void sendMessage() {
        String text = etMessage.getText().toString().trim();
        if (TextUtils.isEmpty(text)) return;

        String username = PrefsManager.getInstance(this).getUsername();
        if (TextUtils.isEmpty(username)) {
            // Prompt user to set name
            new android.app.AlertDialog.Builder(this)
                .setTitle(R.string.set_username_title)
                .setMessage(R.string.set_username_msg)
                .setPositiveButton(R.string.go_to_settings, new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface dialog, int which) {
                        startActivity(new Intent(ChatActivity.this, SettingsActivity.class));
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
            return;
        }

        // Send SMS to all group members
        SmsHelper.sendToGroup(this, group, username, text);

        // Save as sent message locally
        Message msg = new Message(groupId, username, "me", text, Message.TYPE_SENT);
        DataManager.getInstance(this).saveMessage(msg);

        // Sound
        SoundHelper.playSendSound(this);

        etMessage.setText("");
        loadMessages();
    }

    @Override
    protected void onResume() {
        super.onResume();
        registerReceiver(newMsgReceiver, new IntentFilter(SmsReceiver.ACTION_NEW_MESSAGE));
        loadMessages();
    }

    @Override
    protected void onPause() {
        super.onPause();
        try { unregisterReceiver(newMsgReceiver); } catch (Exception ignored) {}
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            onBackPressed();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}
