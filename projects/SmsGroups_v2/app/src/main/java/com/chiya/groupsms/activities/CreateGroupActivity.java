package com.chiya.groupsms.activities;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.MenuItem;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.chiya.groupsms.R;
import com.chiya.groupsms.adapters.ContactsAdapter;
import com.chiya.groupsms.models.Contact;
import com.chiya.groupsms.models.Group;
import com.chiya.groupsms.utils.ContactsHelper;
import com.chiya.groupsms.utils.DataManager;

import java.util.ArrayList;
import java.util.List;

public class CreateGroupActivity extends AppCompatActivity implements ContactsAdapter.OnContactClickListener {

    private static final int PICK_IMAGE = 200;
    private EditText etGroupName, etSearch;
    private RecyclerView rvContacts;
    private ContactsAdapter adapter;
    private List<Contact> allContacts;
    private List<Contact> selectedContacts = new ArrayList<>();
    private TextView tvSelected, tvSymbolPreview;
    private ImageView ivGroupImage;
    private String selectedImagePath;
    private Button btnCreate;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        if (DataManager.isDarkMode(this)) {
            setTheme(R.style.AppThemeDark);
        }

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_group);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(getString(R.string.create_group));
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        etGroupName = findViewById(R.id.etGroupName);
        etSearch = findViewById(R.id.etSearch);
        rvContacts = findViewById(R.id.rvContacts);
        tvSelected = findViewById(R.id.tvSelected);
        tvSymbolPreview = findViewById(R.id.tvSymbolPreview);
        ivGroupImage = findViewById(R.id.ivGroupImage);
        btnCreate = findViewById(R.id.btnCreate);

        // Show which symbol this group will get
        int groupCount = DataManager.getGroups(this).size();
        if (groupCount < DataManager.GROUP_SYMBOLS.length) {
            tvSymbolPreview.setText("סימן קבוצה: " + DataManager.GROUP_SYMBOLS[groupCount]);
        }

        // Load contacts
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS)
                == PackageManager.PERMISSION_GRANTED) {
            allContacts = ContactsHelper.getAllContacts(this);
        } else {
            allContacts = new ArrayList<>();
            Toast.makeText(this, "אין הרשאה לגשת לאנשי קשר", Toast.LENGTH_SHORT).show();
        }

        adapter = new ContactsAdapter(this, allContacts, true, this);
        rvContacts.setLayoutManager(new LinearLayoutManager(this));
        rvContacts.setAdapter(adapter);

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                List<Contact> filtered = ContactsHelper.searchContacts(
                        CreateGroupActivity.this, s.toString());
                adapter.updateContacts(filtered);
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        ivGroupImage.setOnClickListener(v -> pickImage());

        btnCreate.setOnClickListener(v -> createGroup());
    }

    private void pickImage() {
        Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        startActivityForResult(intent, PICK_IMAGE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_IMAGE && resultCode == RESULT_OK && data != null) {
            Uri uri = data.getData();
            if (uri != null) {
                selectedImagePath = uri.getPath();
                ivGroupImage.setImageURI(uri);
            }
        }
    }

    @Override
    public void onContactClick(Contact contact, int position) {
        if (contact.isSelected()) {
            if (!selectedContacts.contains(contact)) selectedContacts.add(contact);
        } else {
            selectedContacts.remove(contact);
        }
        tvSelected.setText("נבחרו: " + selectedContacts.size() + " אנשי קשר");
    }

    private void createGroup() {
        String name = etGroupName.getText().toString().trim();
        if (name.isEmpty()) {
            Toast.makeText(this, "נא להזין שם לקבוצה", Toast.LENGTH_SHORT).show();
            etGroupName.requestFocus();
            return;
        }
        if (selectedContacts.isEmpty()) {
            Toast.makeText(this, "נא לבחור לפחות איש קשר אחד", Toast.LENGTH_SHORT).show();
            return;
        }

        Group group = new Group();
        group.setName(name);
        if (selectedImagePath != null) group.setImagePath(selectedImagePath);

        for (Contact c : selectedContacts) {
            group.addMember(c.getPhone());
        }

        DataManager.addGroup(this, group);
        Toast.makeText(this, "קבוצה נוצרה!", Toast.LENGTH_SHORT).show();
        finish();
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            onBackPressed();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    // Keyboard navigation
    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN || keyCode == KeyEvent.KEYCODE_DPAD_UP) {
            if (!rvContacts.hasFocus()) rvContacts.requestFocus();
        }
        return super.onKeyDown(keyCode, event);
    }
}
