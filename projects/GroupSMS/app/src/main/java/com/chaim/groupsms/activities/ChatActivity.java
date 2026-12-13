package com.chaim.groupsms.activities;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.support.v7.app.AppCompatActivity;
import android.support.v7.widget.LinearLayoutManager;
import android.support.v7.widget.RecyclerView;
import android.view.KeyEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import com.chaim.groupsms.R;
import com.chaim.groupsms.adapters.MessagesAdapter;
import com.chaim.groupsms.models.Group;
import com.chaim.groupsms.models.Message;
import com.chaim.groupsms.receivers.SmsReceiver;
import com.chaim.groupsms.utils.DataManager;
import com.chaim.groupsms.utils.PermissionHelper;
import com.chaim.groupsms.utils.SmsHelper;
import com.chaim.groupsms.utils.SoundHelper;

import java.util.List;

public class ChatActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private MessagesAdapter adapter;
    private EditText etMessage;
    private ImageButton btnSend;
    private TextView tvGroupInfo;

    private DataManager dm;
    private Group group;
    private BroadcastReceiver smsUpdateReceiver;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applyTheme();
        setContentView(R.layout.activity_chat);

        dm = DataManager.getInstance(this);

        String groupId = getIntent().getStringExtra("group_id");
        if (groupId == null) { finish(); return; }

        // Find group
        for (Group g : dm.getGroups()) {
            if (g.getId().equals(groupId)) { group = g; break; }
        }
        if (group == null) { finish(); return; }

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(group.getName());
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        recyclerView = findViewById(R.id.recycler_messages);
        etMessage = findViewById(R.id.et_message);
        btnSend = findViewById(R.id.btn_send);
        tvGroupInfo = findViewById(R.id.tv_group_info);

        // Group info: symbol + member count
        tvGroupInfo.setText(getString(R.string.symbol_label) + " " + group.getSymbol()
                + "  |  " + group.getMemberCount() + " " + getString(R.string.members));

        LinearLayoutManager layoutManager = new LinearLayoutManager(this);
        layoutManager.setStackFromEnd(true);
        recyclerView.setLayoutManager(layoutManager);

        List<Message> messages = dm.getMessages(groupId);
        adapter = new MessagesAdapter(this, messages, group);
        recyclerView.setAdapter(adapter);

        scrollToBottom();

        // Send button
        btnSend.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sendMessage();
            }
        });

        // Enter key to send
        etMessage.setOnKeyListener(new View.OnKeyListener() {
            @Override
            public boolean onKey(View v, int keyCode, KeyEvent event) {
                if (event.getAction() == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_ENTER) {
                    sendMessage();
                    return true;
                }
                return false;
            }
        });

        btnSend.setOnKeyListener(new View.OnKeyListener() {
            @Override
            public boolean onKey(View v, int keyCode, KeyEvent event) {
                if (event.getAction() == KeyEvent.ACTION_DOWN &&
                        (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_CENTER)) {
                    sendMessage();
                    return true;
                }
                return false;
            }
        });

        // Register for incoming SMS updates
        smsUpdateReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                String updatedGroupId = intent.getStringExtra(SmsReceiver.EXTRA_GROUP_ID);
                if (group.getId().equals(updatedGroupId)) {
                    List<Message> updated = dm.getMessages(group.getId());
                    adapter = new MessagesAdapter(ChatActivity.this, updated, group);
                    recyclerView.setAdapter(adapter);
                    scrollToBottom();
                }
            }
        };
        registerReceiver(smsUpdateReceiver, new IntentFilter(SmsReceiver.ACTION_SMS_RECEIVED));
    }

    private void sendMessage() {
        String text = etMessage.getText().toString().trim();
        if (text.isEmpty()) return;

        if (!PermissionHelper.hasSmsPermissions(this)) {
            PermissionHelper.requestSmsPermissions(this);
            return;
        }

        if (group.getMemberCount() == 0) {
            Toast.makeText(this, R.string.no_members, Toast.LENGTH_SHORT).show();
            return;
        }

        String username = dm.getUsername();

        // Send SMS to all members
        SmsHelper.sendToGroup(this, group, username, text);

        // Save locally
        Message msg = new Message(group.getId(), username, text, Message.TYPE_SENT);
        dm.addMessage(msg);
        adapter.addMessage(msg);
        scrollToBottom();

        // Play send sound
        SoundHelper.playSend(this, dm.getSendSound());

        etMessage.setText("");
    }

    private void scrollToBottom() {
        if (adapter.getItemCount() > 0) {
            recyclerView.scrollToPosition(adapter.getItemCount() - 1);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (smsUpdateReceiver != null) {
            try { unregisterReceiver(smsUpdateReceiver); } catch (Exception ignored) {}
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    private void applyTheme() {
        DataManager dm = DataManager.getInstance(this);
        if (dm.isDarkMode()) setTheme(R.style.AppThemeDark);
        else setTheme(R.style.AppTheme);
    }
}
