package com.smsgroups.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import java.util.ArrayList;
import java.util.List;

public class NewChatActivity extends AppCompatActivity {

    private boolean isGroup = false;
    private List<String> members = new ArrayList<>();
    private Button btnTypePrivate, btnTypeGroup;
    private LinearLayout layoutPhone, layoutMembers, layoutMemberTags;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_new_chat);

        btnTypePrivate = findViewById(R.id.btnTypePrivate);
        btnTypeGroup = findViewById(R.id.btnTypeGroup);
        layoutPhone = findViewById(R.id.layoutPhone);
        layoutMembers = findViewById(R.id.layoutMembers);
        layoutMemberTags = findViewById(R.id.layoutMemberTags);
        EditText etName = findViewById(R.id.etChatName);
        EditText etPhone = findViewById(R.id.etPhone);
        EditText etMember = findViewById(R.id.etMemberPhone);
        Button btnAddMember = findViewById(R.id.btnAddMember);
        Button btnCreate = findViewById(R.id.btnCreate);
        ImageButton btnBack = findViewById(R.id.btnBack);

        btnBack.setOnClickListener(v -> finish());

        btnTypePrivate.setOnClickListener(v -> {
            isGroup = false;
            btnTypePrivate.setBackgroundResource(R.drawable.type_btn_selected);
            btnTypePrivate.setTextColor(getResources().getColor(R.color.colorPrimary));
            btnTypeGroup.setBackgroundResource(R.drawable.type_btn_normal);
            btnTypeGroup.setTextColor(getResources().getColor(R.color.colorTextSecondary));
            layoutPhone.setVisibility(View.VISIBLE);
            layoutMembers.setVisibility(View.GONE);
        });

        btnTypeGroup.setOnClickListener(v -> {
            isGroup = true;
            btnTypeGroup.setBackgroundResource(R.drawable.type_btn_selected);
            btnTypeGroup.setTextColor(getResources().getColor(R.color.colorGroup));
            btnTypePrivate.setBackgroundResource(R.drawable.type_btn_normal);
            btnTypePrivate.setTextColor(getResources().getColor(R.color.colorTextSecondary));
            layoutPhone.setVisibility(View.GONE);
            layoutMembers.setVisibility(View.VISIBLE);
        });

        btnAddMember.setOnClickListener(v -> {
            String phone = etMember.getText().toString().trim();
            if (!phone.isEmpty() && !members.contains(phone)) {
                members.add(phone);
                etMember.setText("");
                refreshMemberTags();
            }
        });

        btnCreate.setOnClickListener(v -> {
            String name = etName.getText().toString().trim();
            if (name.isEmpty()) {
                Toast.makeText(this, "נא להזין שם", Toast.LENGTH_SHORT).show();
                return;
            }

            Chat newChat = new Chat(System.currentTimeMillis(),
                    isGroup ? Chat.TYPE_GROUP : Chat.TYPE_PRIVATE, name);

            if (!isGroup) {
                String phone = etPhone.getText().toString().trim();
                if (phone.isEmpty()) {
                    Toast.makeText(this, "נא להזין מספר טלפון", Toast.LENGTH_SHORT).show();
                    return;
                }
                newChat.setPhone(phone);
            } else {
                if (members.isEmpty()) {
                    Toast.makeText(this, "נא להוסיף לפחות חבר אחד", Toast.LENGTH_SHORT).show();
                    return;
                }
                for (String m : members) newChat.addMember(m);
            }

            DataManager.getInstance().addChat(newChat);
            DataManager.getInstance().saveToPrefs(this);

            Intent intent = new Intent(this, ChatActivity.class);
            intent.putExtra("chatId", newChat.getId());
            startActivity(intent);
            finish();
        });
    }

    private void refreshMemberTags() {
        layoutMemberTags.removeAllViews();
        for (int i = 0; i < members.size(); i++) {
            final int idx = i;
            final String phone = members.get(i);

            LinearLayout tag = new LinearLayout(this);
            tag.setOrientation(LinearLayout.HORIZONTAL);
            tag.setBackgroundResource(R.drawable.badge_bg);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 8, 8);
            tag.setLayoutParams(lp);
            tag.setPadding(20, 8, 12, 8);

            TextView tvPhone = new TextView(this);
            tvPhone.setText(phone);
            tvPhone.setTextSize(12);
            tvPhone.setTextColor(getResources().getColor(R.color.colorTextPrimary));

            TextView tvRemove = new TextView(this);
            tvRemove.setText("  ×");
            tvRemove.setTextSize(14);
            tvRemove.setTextColor(getResources().getColor(R.color.colorTextSecondary));
            tvRemove.setOnClickListener(v -> {
                members.remove(idx);
                refreshMemberTags();
            });

            tag.addView(tvPhone);
            tag.addView(tvRemove);
            layoutMemberTags.addView(tag);
        }
    }
}
