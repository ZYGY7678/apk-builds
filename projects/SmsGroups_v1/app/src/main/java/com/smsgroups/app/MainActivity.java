package com.smsgroups.app;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.widget.ImageButton;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.DividerItemDecoration;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private ChatAdapter adapter;
    private TextView tabAll, tabPrivate, tabGroup;
    private String currentTab = "all";
    private RecyclerView recyclerView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        DataManager.getInstance().loadFromPrefs(this);

        recyclerView = findViewById(R.id.recyclerChats);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.addItemDecoration(new DividerItemDecoration(this, DividerItemDecoration.VERTICAL));

        List<Chat> chats = DataManager.getInstance().getAllChats();

        adapter = new ChatAdapter(this, chats,
                // ✅ קליק רגיל — פתח צ'אט
                chat -> {
                    Intent intent = new Intent(this, ChatActivity.class);
                    intent.putExtra("chatId", chat.getId());
                    startActivity(intent);
                },
                // ✅ לחיצה ארוכה — תפריט: מחיקה / עריכת קבוצה
                chat -> {
                    showChatOptionsDialog(chat);
                    return true;
                }
        );
        recyclerView.setAdapter(adapter);

        tabAll = findViewById(R.id.tabAll);
        tabPrivate = findViewById(R.id.tabPrivate);
        tabGroup = findViewById(R.id.tabGroup);

        tabAll.setOnClickListener(v -> switchTab("all"));
        tabPrivate.setOnClickListener(v -> switchTab("private"));
        tabGroup.setOnClickListener(v -> switchTab("group"));

        ImageButton btnNew = findViewById(R.id.btnNewChat);
        btnNew.setOnClickListener(v -> startActivity(new Intent(this, NewChatActivity.class)));
    }

    private void showChatOptionsDialog(Chat chat) {
        List<String> options = new java.util.ArrayList<>();
        options.add("🗑️  מחק צ'אט");
        if (chat.getType().equals(Chat.TYPE_GROUP)) {
            options.add("✏️  ערוך קבוצה");
        }

        String[] arr = options.toArray(new String[0]);

        new AlertDialog.Builder(this)
                .setTitle(chat.getName())
                .setItems(arr, (dialog, which) -> {
                    String chosen = arr[which];
                    if (chosen.contains("מחק")) {
                        confirmDelete(chat);
                    } else if (chosen.contains("ערוך")) {
                        Intent intent = new Intent(this, EditGroupActivity.class);
                        intent.putExtra("chatId", chat.getId());
                        startActivity(intent);
                    }
                })
                .setNegativeButton("ביטול", null)
                .show();
    }

    private void confirmDelete(Chat chat) {
        new AlertDialog.Builder(this)
                .setTitle("מחיקת צ'אט")
                .setMessage("האם למחוק את \"" + chat.getName() + "\"? לא ניתן לשחזר.")
                .setPositiveButton("מחק", (d, w) -> {
                    DataManager.getInstance().deleteChat(chat.getId());
                    DataManager.getInstance().saveToPrefs(this);
                    refreshList();
                })
                .setNegativeButton("ביטול", null)
                .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshList();
    }

    private void switchTab(String tab) {
        currentTab = tab;
        tabAll.setTypeface(null, tab.equals("all") ? Typeface.BOLD : Typeface.NORMAL);
        tabPrivate.setTypeface(null, tab.equals("private") ? Typeface.BOLD : Typeface.NORMAL);
        tabGroup.setTypeface(null, tab.equals("group") ? Typeface.BOLD : Typeface.NORMAL);

        int colorActive = getResources().getColor(R.color.colorPrimary);
        int colorInactive = getResources().getColor(R.color.colorTextSecondary);
        tabAll.setTextColor(tab.equals("all") ? colorActive : colorInactive);
        tabPrivate.setTextColor(tab.equals("private") ? colorActive : colorInactive);
        tabGroup.setTextColor(tab.equals("group") ? colorActive : colorInactive);

        refreshList();
    }

    private void refreshList() {
        List<Chat> filtered;
        if (currentTab.equals("private")) {
            filtered = DataManager.getInstance().getChatsByType(Chat.TYPE_PRIVATE);
        } else if (currentTab.equals("group")) {
            filtered = DataManager.getInstance().getChatsByType(Chat.TYPE_GROUP);
        } else {
            filtered = DataManager.getInstance().getAllChats();
        }
        adapter.updateChats(filtered);
    }
}