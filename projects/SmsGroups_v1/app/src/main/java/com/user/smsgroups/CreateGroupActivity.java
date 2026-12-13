package com.user.smsgroups;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

public class CreateGroupActivity extends Activity {

    private static final int REQ_PICK_CONTACTS = 100;

    private EditText editGroupName;
    private EditText editMyName;
    private ListView listSelectedMembers;
    private List<Member> selectedMembers = new ArrayList<>();
    private ArrayAdapter<String> membersDisplayAdapter;
    private DBHelper db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_group);

        db = new DBHelper(this);

        editGroupName = findViewById(R.id.editGroupName);
        editMyName = findViewById(R.id.editMyName);
        listSelectedMembers = findViewById(R.id.listSelectedMembers);

        membersDisplayAdapter = new ArrayAdapter<>(this, R.layout.item_member_simple);
        listSelectedMembers.setAdapter(membersDisplayAdapter);

        Button btnAddMembers = findViewById(R.id.btnAddMembers);
        btnAddMembers.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivityForResult(new Intent(CreateGroupActivity.this, ContactPickerActivity.class), REQ_PICK_CONTACTS);
            }
        });

        Button btnSave = findViewById(R.id.btnSaveGroup);
        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveGroup();
            }
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_CONTACTS && resultCode == RESULT_OK && data != null) {
            String[] names = data.getStringArrayExtra(ContactPickerActivity.EXTRA_NAMES);
            String[] phones = data.getStringArrayExtra(ContactPickerActivity.EXTRA_PHONES);

            selectedMembers.clear();
            membersDisplayAdapter.clear();
            if (names != null) {
                for (int i = 0; i < names.length; i++) {
                    Member m = new Member();
                    m.name = names[i];
                    m.phone = phones[i];
                    selectedMembers.add(m);
                    membersDisplayAdapter.add(m.toString());
                }
            }
        }
    }

    private void saveGroup() {
        String groupName = editGroupName.getText().toString().trim();
        String myName = editMyName.getText().toString().trim();

        if (groupName.isEmpty()) {
            editGroupName.setError(getString(R.string.group_name_hint));
            editGroupName.requestFocus();
            return;
        }
        if (myName.isEmpty()) {
            editMyName.setError(getString(R.string.my_name_hint));
            editMyName.requestFocus();
            return;
        }
        if (selectedMembers.isEmpty()) {
            Toast.makeText(this, R.string.no_members_selected, Toast.LENGTH_SHORT).show();
            return;
        }

        String marker = db.allocateMarker();
        long groupId = db.createGroup(groupName, marker, myName);
        for (Member m : selectedMembers) {
            db.addMember(groupId, m.name, m.phone);
        }

        Toast.makeText(this, R.string.group_created, Toast.LENGTH_SHORT).show();
        finish();
    }
}
