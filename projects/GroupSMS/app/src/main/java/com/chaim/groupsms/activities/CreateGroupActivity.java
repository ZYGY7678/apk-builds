package com.chaim.groupsms.activities;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.support.v7.app.AppCompatActivity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import com.chaim.groupsms.R;
import com.chaim.groupsms.models.Contact;
import com.chaim.groupsms.models.Group;
import com.chaim.groupsms.utils.DataManager;
import com.chaim.groupsms.utils.PermissionHelper;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

public class CreateGroupActivity extends AppCompatActivity {

    private static final int REQUEST_CONTACTS = 200;
    private static final int REQUEST_IMAGE = 201;

    private EditText etGroupName;
    private Button btnAddContacts;
    private Button btnCreate;
    private Button btnPickImage;
    private ImageView ivGroupImage;
    private TextView tvSelectedContacts;
    private TextView tvSymbolPreview;

    private DataManager dm;
    private List<Contact> selectedContacts = new ArrayList<>();
    private String imagePath;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applyTheme();
        setContentView(R.layout.activity_create_group);

        dm = DataManager.getInstance(this);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(R.string.create_group);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        etGroupName = findViewById(R.id.et_group_name);
        btnAddContacts = findViewById(R.id.btn_add_contacts);
        btnCreate = findViewById(R.id.btn_create);
        btnPickImage = findViewById(R.id.btn_pick_image);
        ivGroupImage = findViewById(R.id.iv_group_image);
        tvSelectedContacts = findViewById(R.id.tv_selected_contacts);
        tvSymbolPreview = findViewById(R.id.tv_symbol_preview);

        // Show what symbol this group will get
        int groupCount = dm.getGroups().size();
        String[] symbols = {"\"", "*", "#", "@"};
        String nextSymbol = symbols[groupCount % symbols.length];
        tvSymbolPreview.setText(getString(R.string.symbol_will_be) + " " + nextSymbol);

        btnPickImage.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!PermissionHelper.hasStoragePermission(CreateGroupActivity.this)) {
                    PermissionHelper.requestStoragePermission(CreateGroupActivity.this);
                    return;
                }
                Intent intent = new Intent(Intent.ACTION_PICK);
                intent.setType("image/*");
                startActivityForResult(intent, REQUEST_IMAGE);
            }
        });

        btnAddContacts.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!PermissionHelper.hasContactsPermission(CreateGroupActivity.this)) {
                    PermissionHelper.requestContactsPermission(CreateGroupActivity.this);
                    return;
                }
                Intent intent = new Intent(CreateGroupActivity.this, ContactPickerActivity.class);
                startActivityForResult(intent, REQUEST_CONTACTS);
            }
        });

        btnCreate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                createGroup();
            }
        });

        setKeyboardNavigation();
    }

    private void setKeyboardNavigation() {
        View.OnKeyListener enterKey = new View.OnKeyListener() {
            @Override
            public boolean onKey(View v, int keyCode, KeyEvent event) {
                if (event.getAction() == KeyEvent.ACTION_DOWN &&
                        (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_CENTER)) {
                    if (v.getId() == R.id.btn_create) createGroup();
                    else if (v.getId() == R.id.btn_add_contacts) btnAddContacts.performClick();
                    else if (v.getId() == R.id.btn_pick_image) btnPickImage.performClick();
                    return true;
                }
                return false;
            }
        };
        btnCreate.setOnKeyListener(enterKey);
        btnAddContacts.setOnKeyListener(enterKey);
        btnPickImage.setOnKeyListener(enterKey);
    }

    private void createGroup() {
        String name = etGroupName.getText().toString().trim();
        if (name.isEmpty()) {
            Toast.makeText(this, R.string.enter_group_name, Toast.LENGTH_SHORT).show();
            return;
        }
        if (selectedContacts.isEmpty()) {
            Toast.makeText(this, R.string.add_at_least_one, Toast.LENGTH_SHORT).show();
            return;
        }

        Group group = dm.createGroup(name);
        group.setMembers(selectedContacts);
        if (imagePath != null) group.setImagePath(imagePath);
        dm.updateGroup(group);

        Toast.makeText(this, R.string.group_created, Toast.LENGTH_SHORT).show();
        finish();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) return;

        if (requestCode == REQUEST_CONTACTS) {
            ArrayList<Contact> contacts = (ArrayList<Contact>) data.getSerializableExtra("contacts");
            if (contacts != null) {
                selectedContacts = contacts;
                tvSelectedContacts.setText(contacts.size() + " " + getString(R.string.contacts_selected));
            }
        } else if (requestCode == REQUEST_IMAGE) {
            Uri uri = data.getData();
            if (uri != null) {
                try {
                    InputStream is = getContentResolver().openInputStream(uri);
                    Bitmap bmp = BitmapFactory.decodeStream(is);
                    if (is != null) is.close();

                    // Save to app directory
                    File dir = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
                    if (dir == null) dir = getFilesDir();
                    File file = new File(dir, "group_" + System.currentTimeMillis() + ".jpg");
                    FileOutputStream fos = new FileOutputStream(file);
                    bmp.compress(Bitmap.CompressFormat.JPEG, 85, fos);
                    fos.close();
                    imagePath = file.getAbsolutePath();
                    ivGroupImage.setImageBitmap(bmp);
                    ivGroupImage.setVisibility(View.VISIBLE);
                } catch (Exception e) {
                    e.printStackTrace();
                    Toast.makeText(this, R.string.image_error, Toast.LENGTH_SHORT).show();
                }
            }
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    private void applyTheme() {
        DataManager dm = DataManager.getInstance(this);
        if (dm.isDarkMode()) setTheme(R.style.AppThemeDark);
        else setTheme(R.style.AppTheme);
    }
}
