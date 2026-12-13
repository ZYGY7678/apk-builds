package com.chaim.groupsms.activities;

import android.content.Intent;
import android.database.Cursor;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.support.v7.app.AppCompatActivity;
import android.support.v7.widget.LinearLayoutManager;
import android.support.v7.widget.RecyclerView;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import com.chaim.groupsms.R;
import com.chaim.groupsms.adapters.ContactsAdapter;
import com.chaim.groupsms.models.Contact;

import java.util.ArrayList;
import java.util.List;

public class ContactPickerActivity extends AppCompatActivity implements ContactsAdapter.OnContactSelectedListener {

    private RecyclerView recyclerView;
    private ContactsAdapter adapter;
    private EditText etSearch;
    private Button btnDone;
    private TextView tvCount;

    private List<Contact> allContacts = new ArrayList<>();
    private List<Contact> selectedContacts = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applyTheme();
        setContentView(R.layout.activity_contact_picker);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(R.string.pick_contact);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        recyclerView = findViewById(R.id.recycler_contacts);
        etSearch = findViewById(R.id.et_search);
        btnDone = findViewById(R.id.btn_done);
        tvCount = findViewById(R.id.tv_selected_count);

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ContactsAdapter(this, allContacts, this);
        recyclerView.setAdapter(adapter);

        loadContacts();

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterContacts(s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        btnDone.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                returnSelected();
            }
        });

        btnDone.setOnKeyListener(new View.OnKeyListener() {
            @Override
            public boolean onKey(View v, int keyCode, KeyEvent event) {
                if (event.getAction() == KeyEvent.ACTION_DOWN &&
                        (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_CENTER)) {
                    returnSelected();
                    return true;
                }
                return false;
            }
        });
    }

    private void loadContacts() {
        allContacts.clear();
        try {
            Cursor cursor = getContentResolver().query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    new String[]{
                            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                            ContactsContract.CommonDataKinds.Phone.NUMBER
                    },
                    null, null,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
            );

            if (cursor != null) {
                while (cursor.moveToNext()) {
                    String id = cursor.getString(0);
                    String name = cursor.getString(1);
                    String phone = cursor.getString(2);
                    if (name != null && phone != null) {
                        Contact c = new Contact(id, name, phone);
                        allContacts.add(c);
                    }
                }
                cursor.close();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        adapter.updateList(new ArrayList<>(allContacts));
    }

    private void filterContacts(String query) {
        if (query.isEmpty()) {
            adapter.updateList(new ArrayList<>(allContacts));
            return;
        }
        List<Contact> filtered = new ArrayList<>();
        String lower = query.toLowerCase();
        for (Contact c : allContacts) {
            if ((c.getName() != null && c.getName().toLowerCase().contains(lower))
                    || (c.getPhone() != null && c.getPhone().contains(query))) {
                filtered.add(c);
            }
        }
        adapter.updateList(filtered);
    }

    @Override
    public void onContactSelected(Contact contact, boolean selected) {
        if (selected) selectedContacts.add(contact);
        else selectedContacts.remove(contact);
        tvCount.setText(selectedContacts.size() + " " + getString(R.string.selected));
    }

    private void returnSelected() {
        Intent result = new Intent();
        result.putExtra("contacts", new ArrayList<>(adapter.getSelected()));
        setResult(RESULT_OK, result);
        finish();
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    private void applyTheme() {
        com.chaim.groupsms.utils.DataManager dm = com.chaim.groupsms.utils.DataManager.getInstance(this);
        if (dm.isDarkMode()) setTheme(R.style.AppThemeDark);
        else setTheme(R.style.AppTheme);
    }
}
