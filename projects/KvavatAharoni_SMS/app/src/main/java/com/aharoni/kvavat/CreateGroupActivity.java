package com.aharoni.kvavat;

import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.support.v7.app.AppCompatActivity;
import android.support.v7.widget.LinearLayoutManager;
import android.support.v7.widget.RecyclerView;
import android.support.v7.widget.Toolbar;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import com.aharoni.kvavat.adapter.ContactSelectAdapter;
import com.aharoni.kvavat.db.DatabaseHelper;
import com.aharoni.kvavat.model.Contact;
import com.aharoni.kvavat.util.AppPreferences;

import java.util.ArrayList;
import java.util.List;

public class CreateGroupActivity extends AppCompatActivity {

    private static final int REQUEST_PICK_CONTACT = 200;

    private EditText etGroupName;
    private RecyclerView recyclerContacts;
    private Button btnAddContact, btnCreate;
    private List<Contact> selectedContacts = new ArrayList<>();
    private ContactSelectAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        AppPreferences prefs = AppPreferences.getInstance(this);
        if (prefs.isDarkMode()) setTheme(R.style.AppThemeDark);
        else setTheme(R.style.AppTheme);

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_group);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(R.string.create_group);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        etGroupName = findViewById(R.id.etGroupName);
        recyclerContacts = findViewById(R.id.recyclerSelectedContacts);
        btnAddContact = findViewById(R.id.btnAddContact);
        btnCreate = findViewById(R.id.btnCreateGroup);

        recyclerContacts.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ContactSelectAdapter(this, selectedContacts, contact -> {
            selectedContacts.remove(contact);
            adapter.notifyDataSetChanged();
        });
        recyclerContacts.setAdapter(adapter);

        btnAddContact.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_PICK,
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI);
            startActivityForResult(intent, REQUEST_PICK_CONTACT);
        });

        btnCreate.setOnClickListener(v -> createGroup());

        // Keyboard navigation
        btnAddContact.setNextFocusDownId(R.id.btnCreateGroup);
        btnCreate.setNextFocusUpId(R.id.btnAddContact);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            onBackPressed();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_PICK_CONTACT && resultCode == RESULT_OK && data != null) {
            Uri contactUri = data.getData();
            if (contactUri == null) return;
            Cursor cursor = getContentResolver().query(contactUri,
                    new String[]{
                            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                            ContactsContract.CommonDataKinds.Phone.NUMBER
                    }, null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                String name = cursor.getString(0);
                String phone = cursor.getString(1);
                cursor.close();

                // Check if already added
                for (Contact c : selectedContacts) {
                    if (c.getPhone().equals(phone)) {
                        Toast.makeText(this, R.string.contact_already_added, Toast.LENGTH_SHORT).show();
                        return;
                    }
                }
                Contact contact = new Contact(0, name, phone, null);
                selectedContacts.add(contact);
                adapter.notifyDataSetChanged();
                recyclerContacts.setVisibility(View.VISIBLE);
            }
        }
    }

    private void createGroup() {
        String name = etGroupName.getText().toString().trim();
        if (name.isEmpty()) {
            etGroupName.setError(getString(R.string.enter_group_name));
            etGroupName.requestFocus();
            return;
        }
        if (selectedContacts.isEmpty()) {
            Toast.makeText(this, R.string.add_at_least_one_contact, Toast.LENGTH_SHORT).show();
            return;
        }

        DatabaseHelper db = DatabaseHelper.getInstance(this);
        long groupId = db.insertGroup(name, null);

        for (Contact c : selectedContacts) {
            long contactId = db.insertOrGetContact(c.getName(), c.getPhone(), null);
            db.addMemberToGroup(groupId, contactId);
        }

        Toast.makeText(this, R.string.group_created, Toast.LENGTH_SHORT).show();
        finish();
    }
}
