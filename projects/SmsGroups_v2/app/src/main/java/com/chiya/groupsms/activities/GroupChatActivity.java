package com.chiya.groupsms.activities;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.chiya.groupsms.R;
import com.chiya.groupsms.adapters.MessagesAdapter;
import com.chiya.groupsms.models.Group;
import com.chiya.groupsms.models.Message;
import com.chiya.groupsms.receivers.SmsReceiver;
import com.chiya.groupsms.utils.DataManager;
import com.chiya.groupsms.utils.SmsSender;

import java.util.List;

public class GroupChatActivity extends AppCompatActivity {

    private String groupId;
    private Group group;
    private RecyclerView rvMessages;
    private MessagesAdapter adapter;
    private EditText etMessage;
    private ImageButton btnSend;

    private BroadcastReceiver smsReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String incomingGroupId = intent.getStringExtra("groupId");
            if (groupId.equals(incomingGroupId)) {
                refreshMessages();
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        if (DataManager.isDarkMode(this)) {
            setTheme(R.style.AppThemeDark);
        }

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_group_chat);

        groupId = getIntent().getStringExtra("groupId");
        group = DataManager.getGroupById(this, groupId);

        if (group == null) {
            Toast.makeText(this, "שגיאה: קבוצה לא נמצאה", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(group.getName());
            getSupportActionBar().setSubtitle(group.getMemberPhones().size() + " חברים | סימן: " + group.getSymbol());
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        rvMessages = findViewById(R.id.rvMessages);
        etMessage = findViewById(R.id.etMessage);
        btnSend = findViewById(R.id.btnSend);

        List<Message> messages = DataManager.getMessages(this, groupId);
        adapter = new MessagesAdapter(this, messages);
        LinearLayoutManager llm = new LinearLayoutManager(this);
        llm.setStackFromEnd(true);
        rvMessages.setLayoutManager(llm);
        rvMessages.setAdapter(adapter);

        scrollToBottom();

        btnSend.setOnClickListener(v -> sendMessage());

        etMessage.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendMessage();
                return true;
            }
            return false;
        });

        // Keyboard send with Enter
        etMessage.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() == KeyEvent.ACTION_DOWN &&
                    keyCode == KeyEvent.KEYCODE_ENTER) {
                sendMessage();
                return true;
            }
            return false;
        });
    }

    private void sendMessage() {
        String text = etMessage.getText().toString().trim();
        if (text.isEmpty()) return;

        String myName = DataManager.getMyName(this);
        if (myName.isEmpty()) {
            Toast.makeText(this, "נא להגדיר שם בהגדרות תחילה", Toast.LENGTH_SHORT).show();
            startActivity(new Intent(this, SettingsActivity.class));
            return;
        }

        SmsSender.sendToGroup(this, group, text);
        etMessage.setText("");
        refreshMessages();
    }

    private void refreshMessages() {
        List<Message> messages = DataManager.getMessages(this, groupId);
        adapter.updateMessages(messages);
        scrollToBottom();
    }

    private void scrollToBottom() {
        if (adapter.getItemCount() > 0) {
            rvMessages.scrollToPosition(adapter.getItemCount() - 1);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        registerReceiver(smsReceiver, new IntentFilter(SmsReceiver.ACTION_SMS_RECEIVED));
    }

    @Override
    protected void onPause() {
        super.onPause();
        try { unregisterReceiver(smsReceiver); } catch (Exception ignored) {}
    }

    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }

    // D-pad / keyboard navigation
    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
            rvMessages.requestFocus();
        }
        return super.onKeyDown(keyCode, event);
    }
}
