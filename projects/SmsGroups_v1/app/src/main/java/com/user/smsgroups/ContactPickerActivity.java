package com.user.smsgroups;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

public class ContactPickerActivity extends Activity {

    public static final String EXTRA_NAMES = "names";
    public static final String EXTRA_PHONES = "phones";

    private List<Member> allContacts = new ArrayList<>();
    private ContactAdapter adapter;
    private ListView listContacts;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_contact_picker);

        loadContacts();

        listContacts = findViewById(R.id.listContacts);
        adapter = new ContactAdapter(this, allContacts);
        listContacts.setAdapter(adapter);

        listContacts.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                adapter.toggle(adapter.getItem(position));
            }
        });

        EditText editSearch = findViewById(R.id.editSearch);
        editSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filter(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        Button btnConfirm = findViewById(R.id.btnConfirmSelection);
        btnConfirm.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                List<Member> selected = adapter.getSelected();
                if (selected.isEmpty()) {
                    Toast.makeText(ContactPickerActivity.this, R.string.no_members_selected, Toast.LENGTH_SHORT).show();
                    return;
                }
                String[] names = new String[selected.size()];
                String[] phones = new String[selected.size()];
                for (int i = 0; i < selected.size(); i++) {
                    names[i] = selected.get(i).name;
                    phones[i] = selected.get(i).phone;
                }
                Intent result = new Intent();
                result.putExtra(EXTRA_NAMES, names);
                result.putExtra(EXTRA_PHONES, phones);
                setResult(RESULT_OK, result);
                finish();
            }
        });
    }

    private void filter(String query) {
        if (query == null || query.trim().isEmpty()) {
            adapter.clear();
            adapter.addAll(allContacts);
            adapter.notifyDataSetChanged();
            return;
        }
        String q = query.toLowerCase();
        List<Member> filtered = new ArrayList<>();
        for (Member m : allContacts) {
            if (m.name.toLowerCase().contains(q) || m.phone.contains(q)) filtered.add(m);
        }
        adapter.clear();
        adapter.addAll(filtered);
        adapter.notifyDataSetChanged();
    }

    private void loadContacts() {
        Cursor cursor = getContentResolver().query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                new String[]{
                        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                        ContactsContract.CommonDataKinds.Phone.NUMBER
                },
                null, null,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC");

        if (cursor == null) return;

        java.util.Set<String> seen = new java.util.HashSet<>();
        while (cursor.moveToNext()) {
            String name = cursor.getString(0);
            String phone = cursor.getString(1);
            if (name == null || phone == null) continue;

            String key = DBHelper.normalizePhone(phone);
            if (seen.contains(key)) continue; // skip duplicate numbers (contact w/ multiple entries)
            seen.add(key);

            Member m = new Member();
            m.name = name;
            m.phone = phone;
            allContacts.add(m);
        }
        cursor.close();
    }
}
