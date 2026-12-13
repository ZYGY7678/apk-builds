package com.chayashiomi.groupsms.activities;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.support.v7.app.AppCompatActivity;
import android.support.v7.widget.LinearLayoutManager;
import android.support.v7.widget.RecyclerView;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import com.chayashiomi.groupsms.R;
import com.chayashiomi.groupsms.adapters.ContactPickerAdapter;
import com.chayashiomi.groupsms.adapters.SelectedContactAdapter;
import com.chayashiomi.groupsms.models.Contact;
import com.chayashiomi.groupsms.models.Group;
import com.chayashiomi.groupsms.utils.DataManager;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class CreateGroupActivity extends AppCompatActivity
        implements ContactPickerAdapter.ContactPickListener {

    private EditText etGroupName;
    private EditText etSearch;
    private RecyclerView recyclerContacts;
    private RecyclerView recyclerSelected;
    private TextView tvSymbol;
    private Button btnCreate;
    private ImageButton btnPickImage;

    private ContactPickerAdapter contactPickerAdapter;
    private SelectedContactAdapter selectedAdapter;

    private List<Contact> allContacts = new ArrayList<>();
    private List<Contact> filteredContacts = new ArrayList<>();
    private List<Contact> selectedContacts = new ArrayList<>();

    private int groupIndex;
    private String symbolsArray[] = {"\"", "*", "#", "@"};
    private String groupImagePath = null;

    private static final int REQ_PICK_IMAGE = 10;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_group);

        groupIndex = getIntent().getIntExtra("group_index", 0);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(R.string.create_group);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        etGroupName    = (EditText) findViewById(R.id.etGroupName);
        etSearch       = (EditText) findViewById(R.id.etSearch);
        recyclerContacts = (RecyclerView) findViewById(R.id.recyclerContacts);
        recyclerSelected = (RecyclerView) findViewById(R.id.recyclerSelected);
        tvSymbol       = (TextView) findViewById(R.id.tvSymbol);
        btnCreate      = (Button) findViewById(R.id.btnCreate);
        btnPickImage   = (ImageButton) findViewById(R.id.btnPickImage);

        String sym = groupIndex < symbolsArray.length ? symbolsArray[groupIndex] : "?";
        tvSymbol.setText(getString(R.string.group_symbol) + " " + sym);

        recyclerContacts.setLayoutManager(new LinearLayoutManager(this));
        recyclerSelected.setLayoutManager(new LinearLayoutManager(this));

        contactPickerAdapter = new ContactPickerAdapter(this, filteredContacts, this);
        recyclerContacts.setAdapter(contactPickerAdapter);

        selectedAdapter = new SelectedContactAdapter(this, selectedContacts, new SelectedContactAdapter.RemoveListener() {
            @Override
            public void onRemove(Contact contact) {
                selectedContacts.remove(contact);
                selectedAdapter.notifyDataSetChanged();
            }
        });
        recyclerSelected.setAdapter(selectedAdapter);

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterContacts(s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        btnCreate.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { createGroup(); }
        });

        btnPickImage.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent intent = new Intent(Intent.ACTION_PICK);
                intent.setType("image/*");
                startActivityForResult(intent, REQ_PICK_IMAGE);
            }
        });

        loadContacts();

        // Keyboard navigation
        etGroupName.setNextFocusDownId(R.id.etSearch);
        etSearch.setNextFocusDownId(R.id.recyclerContacts);
        btnCreate.setNextFocusUpId(R.id.etGroupName);
    }

    private void loadContacts() {
        allContacts.clear();
        Uri uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI;
        String[] proj = {
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        };
        Cursor cursor = getContentResolver().query(uri, proj, null, null,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC");

        if (cursor != null) {
            while (cursor.moveToNext()) {
                String name   = cursor.getString(0);
                String number = cursor.getString(1);
                if (name != null && number != null) {
                    allContacts.add(new Contact(name, number));
                }
            }
            cursor.close();
        }
        filteredContacts.addAll(allContacts);
        contactPickerAdapter.notifyDataSetChanged();
    }

    private void filterContacts(String query) {
        filteredContacts.clear();
        if (query.isEmpty()) {
            filteredContacts.addAll(allContacts);
        } else {
            String q = query.toLowerCase();
            for (Contact c : allContacts) {
                if ((c.getName() != null && c.getName().toLowerCase().contains(q))
                    || (c.getPhoneNumber() != null && c.getPhoneNumber().contains(q))) {
                    filteredContacts.add(c);
                }
            }
        }
        contactPickerAdapter.notifyDataSetChanged();
    }

    @Override
    public void onContactPick(Contact contact) {
        for (Contact c : selectedContacts) {
            if (c.getPhoneNumber().equals(contact.getPhoneNumber())) return;
        }
        selectedContacts.add(contact);
        selectedAdapter.notifyDataSetChanged();
    }

    private void createGroup() {
        String name = etGroupName.getText().toString().trim();
        if (name.isEmpty()) {
            Toast.makeText(this, R.string.enter_group_name, Toast.LENGTH_SHORT).show();
            etGroupName.requestFocus();
            return;
        }
        if (selectedContacts.isEmpty()) {
            Toast.makeText(this, R.string.add_members, Toast.LENGTH_SHORT).show();
            return;
        }
        String sym = groupIndex < symbolsArray.length ? symbolsArray[groupIndex] : "?";
        Group group = new Group(UUID.randomUUID().toString(), name, sym);
        for (Contact c : selectedContacts) group.addMember(c);
        if (groupImagePath != null) group.setImagePath(groupImagePath);

        DataManager.getInstance(this).addGroup(group);
        Toast.makeText(this, R.string.group_created, Toast.LENGTH_SHORT).show();
        setResult(RESULT_OK);
        finish();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_IMAGE && resultCode == RESULT_OK && data != null) {
            Uri uri = data.getData();
            if (uri != null) {
                groupImagePath = uri.toString();
                btnPickImage.setImageURI(uri);
            }
        }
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
