package com.chiya.groupsms.activities;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.view.MenuItem;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;

import com.chiya.groupsms.R;
import com.chiya.groupsms.models.Contact;
import com.chiya.groupsms.utils.ContactsHelper;
import com.chiya.groupsms.utils.DataManager;
import com.chiya.groupsms.utils.ThemeHelper;

import java.util.List;

public class SettingsActivity extends AppCompatActivity {

    private static final int PICK_CONTACT_IMAGE = 301;
    private static final int PICK_SEND_SOUND = 302;
    private static final int PICK_RECEIVE_SOUND = 303;

    private EditText etMyName;
    private Spinner spinnerFont;
    private SeekBar seekFontSize;
    private TextView tvFontSizeValue;
    private Button btnTextColor, btnPickContactImage, btnSendSound, btnReceiveSound;
    private Switch switchDarkMode;
    private String pendingContactPhone;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        if (DataManager.isDarkMode(this)) {
            setTheme(R.style.AppThemeDark);
        }
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(getString(R.string.settings));
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        etMyName = findViewById(R.id.etMyName);
        spinnerFont = findViewById(R.id.spinnerFont);
        seekFontSize = findViewById(R.id.seekFontSize);
        tvFontSizeValue = findViewById(R.id.tvFontSizeValue);
        btnTextColor = findViewById(R.id.btnTextColor);
        btnPickContactImage = findViewById(R.id.btnPickContactImage);
        btnSendSound = findViewById(R.id.btnSendSound);
        btnReceiveSound = findViewById(R.id.btnReceiveSound);
        switchDarkMode = findViewById(R.id.switchDarkMode);

        // Load current settings
        etMyName.setText(DataManager.getMyName(this));
        switchDarkMode.setChecked(DataManager.isDarkMode(this));

        // Font spinner
        String[] fontNames = ThemeHelper.getFontFamilyNames();
        String[] fontValues = ThemeHelper.getFontFamilies();
        ArrayAdapter<String> fontAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, fontNames);
        fontAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerFont.setAdapter(fontAdapter);

        String currentFont = DataManager.getFontFamily(this);
        for (int i = 0; i < fontValues.length; i++) {
            if (fontValues[i].equals(currentFont)) {
                spinnerFont.setSelection(i);
                break;
            }
        }
        spinnerFont.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                DataManager.setFontFamily(SettingsActivity.this, fontValues[position]);
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });

        // Font size
        int currentSize = DataManager.getFontSize(this);
        seekFontSize.setProgress(currentSize - 10);
        tvFontSizeValue.setText(currentSize + "sp");
        seekFontSize.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int size = progress + 10;
                tvFontSizeValue.setText(size + "sp");
                if (fromUser) DataManager.setFontSize(SettingsActivity.this, size);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        // Text color
        btnTextColor.setOnClickListener(v -> showColorPicker());

        // Dark mode
        switchDarkMode.setOnCheckedChangeListener((buttonView, isChecked) -> {
            DataManager.setDarkMode(this, isChecked);
            Toast.makeText(this, "יש להפעיל מחדש כדי להחיל", Toast.LENGTH_SHORT).show();
        });

        // Contact image
        btnPickContactImage.setOnClickListener(v -> pickContactForImage());

        // Sounds
        btnSendSound.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_PICK,
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI);
            startActivityForResult(intent, PICK_SEND_SOUND);
        });

        btnReceiveSound.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_PICK,
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI);
            startActivityForResult(intent, PICK_RECEIVE_SOUND);
        });

        // Save button
        findViewById(R.id.btnSave).setOnClickListener(v -> {
            String name = etMyName.getText().toString().trim();
            if (name.isEmpty()) {
                Toast.makeText(this, "נא להזין שם", Toast.LENGTH_SHORT).show();
                return;
            }
            DataManager.setMyName(this, name);
            Toast.makeText(this, "הגדרות נשמרו", Toast.LENGTH_SHORT).show();
            finish();
        });
    }

    private void showColorPicker() {
        String[] colorNames = ThemeHelper.getColorNames();
        int[] colorValues = ThemeHelper.getColorOptions();

        new AlertDialog.Builder(this)
                .setTitle("בחר צבע טקסט")
                .setItems(colorNames, (dialog, which) -> {
                    DataManager.setTextColor(this, colorValues[which]);
                    btnTextColor.setTextColor(colorValues[which]);
                })
                .show();
    }

    private void pickContactForImage() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS)
                != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "אין הרשאה לאנשי קשר", Toast.LENGTH_SHORT).show();
            return;
        }

        List<Contact> contacts = ContactsHelper.getAllContacts(this);
        String[] names = new String[contacts.size()];
        for (int i = 0; i < contacts.size(); i++) {
            names[i] = contacts.get(i).getName() + " - " + contacts.get(i).getPhone();
        }

        new AlertDialog.Builder(this)
                .setTitle("בחר איש קשר")
                .setItems(names, (dialog, which) -> {
                    pendingContactPhone = contacts.get(which).getPhone();
                    Intent intent = new Intent(Intent.ACTION_PICK,
                            MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
                    startActivityForResult(intent, PICK_CONTACT_IMAGE);
                })
                .show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) return;

        Uri uri = data.getData();
        if (uri == null) return;

        if (requestCode == PICK_CONTACT_IMAGE && pendingContactPhone != null) {
            DataManager.setContactImage(this, pendingContactPhone, uri.toString());
            Toast.makeText(this, "תמונה נשמרה לאיש הקשר", Toast.LENGTH_SHORT).show();
        } else if (requestCode == PICK_SEND_SOUND) {
            DataManager.setSendSoundUri(this, uri.toString());
            Toast.makeText(this, "צליל שליחה הוגדר", Toast.LENGTH_SHORT).show();
        } else if (requestCode == PICK_RECEIVE_SOUND) {
            DataManager.setReceiveSoundUri(this, uri.toString());
            Toast.makeText(this, "צליל קבלה הוגדר", Toast.LENGTH_SHORT).show();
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
