package com.user.smsgroups;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.ListView;

import java.util.List;

public class MainActivity extends Activity {

    private DBHelper db;
    private ListView listGroups;
    private GroupAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        db = new DBHelper(this);
        listGroups = findViewById(R.id.listGroups);

        listGroups.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                Group g = adapter.getItem(position);
                Intent intent = new Intent(MainActivity.this, GroupChatActivity.class);
                intent.putExtra(GroupChatActivity.EXTRA_GROUP_ID, g.id);
                startActivity(intent);
            }
        });

        Button btnNewGroup = findViewById(R.id.btnNewGroup);
        btnNewGroup.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, CreateGroupActivity.class));
            }
        });

        refreshGroups();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshGroups();
    }

    private void refreshGroups() {
        List<Group> groups = db.getAllGroups();
        adapter = new GroupAdapter(this, groups);
        listGroups.setAdapter(adapter);
        if (!groups.isEmpty()) {
            listGroups.requestFocus();
        }
    }
}
