package com.smsgroups.app;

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

// ✅ חדש: מסך עריכת קבוצה - הוספה/הסרת חברים
public class EditGroupActivity extends AppCompatActivity {

    private Chat chat;
    private List<String> members;
    private LinearLayout layoutMemberTags;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit_group);

        long chatId = getIntent().getLongExtra("chatId", -1);
        chat = DataManager.getInstance().getChatById(chatId);
        if (chat == null || !chat.getType().equals(Chat.TYPE_GROUP)) {
            finish();
            return;
        }

        members = new ArrayList<>(chat.getMembers());

        ImageButton btnBack = findViewById(R.id.btnBack);
        TextView tvTitle = findViewById(R.id.tvTitle);
        EditText etMember = findViewById(R.id.etMemberPhone);
        Button btnAdd = findViewById(R.id.btnAddMember);
        Button btnSave = findViewById(R.id.btnSave);
        layoutMemberTags = findViewById(R.id.layoutMemberTags);

        tvTitle.setText("עריכת קבוצה: " + chat.getName());
        btnBack.setOnClickListener(v -> finish());

        refreshMemberTags();

        btnAdd.setOnClickListener(v -> {
            String phone = etMember.getText().toString().trim();
            if (phone.isEmpty()) {
                Toast.makeText(this, "נא להזין מספר טלפון", Toast.LENGTH_SHORT).show();
                return;
            }
            if (members.contains(phone)) {
                Toast.makeText(this, "מספר זה כבר בקבוצה", Toast.LENGTH_SHORT).show();
                return;
            }
            members.add(phone);
            etMember.setText("");
            refreshMemberTags();
        });

        btnSave.setOnClickListener(v -> {
            if (members.isEmpty()) {
                Toast.makeText(this, "קבוצה חייבת לכלול לפחות חבר אחד", Toast.LENGTH_SHORT).show();
                return;
            }
            // עדכן את רשימת החברים
            chat.getMembers().clear();
            for (String m : members) chat.addMember(m);
            DataManager.getInstance().saveToPrefs(this);
            Toast.makeText(this, "הקבוצה עודכנה ✓", Toast.LENGTH_SHORT).show();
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
            tag.setPadding(20, 10, 12, 10);

            TextView tvPhone = new TextView(this);
            tvPhone.setText(phone);
            tvPhone.setTextSize(13);
            tvPhone.setTextColor(getResources().getColor(R.color.colorTextPrimary));

            TextView tvRemove = new TextView(this);
            tvRemove.setText("  ✕");
            tvRemove.setTextSize(15);
            tvRemove.setTextColor(getResources().getColor(R.color.colorDanger));
            tvRemove.setOnClickListener(v -> {
                members.remove(idx);
                refreshMemberTags();
            });

            tag.addView(tvPhone);
            tag.addView(tvRemove);
            layoutMemberTags.addView(tag);
        }

        if (members.isEmpty()) {
            TextView tvEmpty = new TextView(this);
            tvEmpty.setText("אין חברים עדיין");
            tvEmpty.setTextColor(getResources().getColor(R.color.colorTextSecondary));
            tvEmpty.setTextSize(13);
            layoutMemberTags.addView(tvEmpty);
        }
    }
}