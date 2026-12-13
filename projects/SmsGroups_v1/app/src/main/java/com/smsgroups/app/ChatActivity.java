package com.smsgroups.app;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.telephony.SmsManager;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class ChatActivity extends AppCompatActivity {

    private static final int SMS_PERMISSION_CODE = 101;
    private Chat chat;
    private MessageAdapter adapter;
    private EditText etMessage;
    private RecyclerView recyclerMessages;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat);

        long chatId = getIntent().getLongExtra("chatId", -1);
        chat = DataManager.getInstance().getChatById(chatId);
        if (chat == null) { finish(); return; }

        setupHeader();
        setupMessages();
        setupInput();
    }

    private void setupHeader() {
        TextView tvName = findViewById(R.id.tvChatName);
        TextView tvSubtitle = findViewById(R.id.tvChatSubtitle);
        TextView tvAvatar = findViewById(R.id.tvChatAvatar);
        TextView tvMode = findViewById(R.id.tvModeIndicator);
        ImageButton btnBack = findViewById(R.id.btnBack);
        ImageButton btnEdit = findViewById(R.id.btnEdit);

        tvName.setText(chat.getName());
        tvAvatar.setText(chat.getAvatarText());

        if (chat.getType().equals(Chat.TYPE_PRIVATE)) {
            tvSubtitle.setText(chat.getPhone());
            tvMode.setText("מצב פרטי (.)");
            tvMode.setTextColor(getResources().getColor(R.color.colorPrivate));
            tvAvatar.setBackgroundResource(R.drawable.avatar_bg);
            btnEdit.setVisibility(android.view.View.GONE);
        } else {
            updateGroupSubtitle(tvSubtitle);
            tvMode.setText("מצב קבוצתי (@)");
            tvMode.setTextColor(getResources().getColor(R.color.colorGroup));
            tvAvatar.setBackgroundResource(R.drawable.avatar_bg_group);
            // ✅ כפתור עריכת קבוצה
            btnEdit.setVisibility(android.view.View.VISIBLE);
            btnEdit.setOnClickListener(v -> {
                Intent intent = new Intent(this, EditGroupActivity.class);
                intent.putExtra("chatId", chat.getId());
                startActivityForResult(intent, 200);
            });
        }

        btnBack.setOnClickListener(v -> finish());
    }

    private void updateGroupSubtitle(TextView tvSubtitle) {
        tvSubtitle.setText(chat.getMembers().size() + " חברים");
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 200) {
            // רענן header אחרי עריכת קבוצה
            TextView tvSubtitle = findViewById(R.id.tvChatSubtitle);
            updateGroupSubtitle(tvSubtitle);
        }
    }

    private void setupMessages() {
        recyclerMessages = findViewById(R.id.recyclerMessages);
        LinearLayoutManager lm = new LinearLayoutManager(this);
        lm.setStackFromEnd(true);
        recyclerMessages.setLayoutManager(lm);
        adapter = new MessageAdapter(this, chat.getMessages(), chat.getType().equals(Chat.TYPE_GROUP));
        recyclerMessages.setAdapter(adapter);
        scrollToBottom();
    }

    private void setupInput() {
        etMessage = findViewById(R.id.etMessage);
        TextView tvPreview = findViewById(R.id.tvSmsPreview);
        ImageButton btnSend = findViewById(R.id.btnSend);

        tvPreview.setText(chat.getPrefix() + " ...");

        etMessage.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                String preview = chat.getPrefix() + (s.length() > 0 ? s.toString() : " ...");
                if (preview.length() > 40) preview = preview.substring(0, 40) + "...";
                tvPreview.setText(preview);
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        btnSend.setOnClickListener(v -> sendMessage());
    }

    private void sendMessage() {
        String text = etMessage.getText().toString().trim();
        if (text.isEmpty()) return;

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.SEND_SMS}, SMS_PERMISSION_CODE);
            return;
        }

        String smsText = chat.getPrefix() + text;
        String time = new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date());

        try {
            SmsManager smsManager = SmsManager.getDefault();
            if (chat.getType().equals(Chat.TYPE_PRIVATE)) {
                smsManager.sendTextMessage(chat.getPhone(), null, smsText, null, null);
            } else {
                for (String member : chat.getMembers()) {
                    smsManager.sendTextMessage(member, null, smsText, null, null);
                }
            }
            Toast.makeText(this, "SMS נשלח ✓", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "שגיאה בשליחה: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }

        Message msg = new Message(System.currentTimeMillis(), text, Message.TYPE_SENT, time);
        chat.addMessage(msg);
        adapter.notifyItemInserted(chat.getMessages().size() - 1);
        etMessage.setText("");
        DataManager.getInstance().saveToPrefs(this);
        scrollToBottom();
    }

    private void scrollToBottom() {
        if (adapter.getItemCount() > 0) {
            recyclerMessages.scrollToPosition(adapter.getItemCount() - 1);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == SMS_PERMISSION_CODE && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            sendMessage();
        } else {
            Toast.makeText(this, "נדרשת הרשאת SMS לשליחה", Toast.LENGTH_LONG).show();
        }
    }
}