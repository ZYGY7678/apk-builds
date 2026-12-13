package com.aharoni.kvavat;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.support.v7.app.AppCompatActivity;
import android.support.v7.widget.SwitchCompat;
import android.support.v7.widget.Toolbar;
import android.view.KeyEvent;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import com.aharoni.kvavat.util.AppPreferences;

import yuku.ambilwarna.AmbilWarnaDialog;

public class SettingsActivity extends AppCompatActivity {

    private static final int REQUEST_SEND_SOUND = 301;
    private static final int REQUEST_RECV_SOUND = 302;

    private EditText etUserName;
    private SwitchCompat switchDarkMode;
    private SeekBar seekFontSize;
    private TextView tvFontSizeValue;
    private Button btnFontColor, btnBgColor;
    private Spinner spinnerFontType;
    private Button btnSendSound, btnRecvSound;
    private Button btnSave;

    private AppPreferences prefs;
    private int selectedFontColor;
    private int selectedBgColor;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        prefs = AppPreferences.getInstance(this);
        if (prefs.isDarkMode()) setTheme(R.style.AppThemeDark);
        else setTheme(R.style.AppTheme);

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(R.string.settings);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        etUserName = findViewById(R.id.etUserName);
        switchDarkMode = findViewById(R.id.switchDarkMode);
        seekFontSize = findViewById(R.id.seekFontSize);
        tvFontSizeValue = findViewById(R.id.tvFontSizeValue);
        btnFontColor = findViewById(R.id.btnFontColor);
        btnBgColor = findViewById(R.id.btnBgColor);
        spinnerFontType = findViewById(R.id.spinnerFontType);
        btnSendSound = findViewById(R.id.btnSendSound);
        btnRecvSound = findViewById(R.id.btnRecvSound);
        btnSave = findViewById(R.id.btnSave);

        // Load current values
        etUserName.setText(prefs.getUserName());
        switchDarkMode.setChecked(prefs.isDarkMode());

        int fontSize = (int) prefs.getFontSize();
        seekFontSize.setProgress(fontSize - 10);
        tvFontSizeValue.setText(fontSize + "sp");
        seekFontSize.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean f) {
                tvFontSizeValue.setText((p + 10) + "sp");
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });

        selectedFontColor = prefs.getFontColor();
        selectedBgColor = prefs.getBgColor();
        updateColorButtons();

        btnFontColor.setOnClickListener(v -> pickColor(true));
        btnBgColor.setOnClickListener(v -> pickColor(false));

        // Font type spinner
        String[] fontTypes = {"ברירת מחדל", "מונו", "סריף", "סאן-סריף"};
        ArrayAdapter<String> fontAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, fontTypes);
        fontAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerFontType.setAdapter(fontAdapter);

        String savedFont = prefs.getFontType();
        switch (savedFont) {
            case "mono": spinnerFontType.setSelection(1); break;
            case "serif": spinnerFontType.setSelection(2); break;
            case "sans": spinnerFontType.setSelection(3); break;
            default: spinnerFontType.setSelection(0);
        }

        btnSendSound.setOnClickListener(v -> pickSound(REQUEST_SEND_SOUND));
        btnRecvSound.setOnClickListener(v -> pickSound(REQUEST_RECV_SOUND));

        btnSave.setOnClickListener(v -> saveSettings());

        // Keyboard focus order
        etUserName.setNextFocusDownId(R.id.btnFontColor);
        btnFontColor.setNextFocusDownId(R.id.btnBgColor);
        btnBgColor.setNextFocusDownId(R.id.btnSendSound);
        btnSendSound.setNextFocusDownId(R.id.btnRecvSound);
        btnRecvSound.setNextFocusDownId(R.id.btnSave);
    }

    private void pickColor(final boolean isFontColor) {
        int initial = isFontColor ? selectedFontColor : selectedBgColor;
        new AmbilWarnaDialog(this, initial, new AmbilWarnaDialog.OnAmbilWarnaListener() {
            @Override public void onOk(AmbilWarnaDialog dialog, int color) {
                if (isFontColor) {
                    selectedFontColor = color;
                } else {
                    selectedBgColor = color;
                }
                updateColorButtons();
            }
            @Override public void onCancel(AmbilWarnaDialog dialog) {}
        }).show();
    }

    private void updateColorButtons() {
        btnFontColor.setBackgroundColor(selectedFontColor);
        btnFontColor.setTextColor(invertColor(selectedFontColor));
        btnBgColor.setBackgroundColor(selectedBgColor);
        btnBgColor.setTextColor(invertColor(selectedBgColor));
    }

    private int invertColor(int color) {
        int r = 255 - Color.red(color);
        int g = 255 - Color.green(color);
        int b = 255 - Color.blue(color);
        return Color.rgb(r, g, b);
    }

    private void pickSound(int requestCode) {
        Intent intent = new Intent(RingtoneManager.ACTION_RINGTONE_PICKER);
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION);
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true);
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true);
        startActivityForResult(intent, requestCode);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != Activity.RESULT_OK || data == null) return;
        Uri uri = data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI);
        if (uri != null) {
            if (requestCode == REQUEST_SEND_SOUND) {
                prefs.setSendSoundUri(uri.toString());
                Toast.makeText(this, R.string.send_sound_set, Toast.LENGTH_SHORT).show();
            } else {
                prefs.setRecvSoundUri(uri.toString());
                Toast.makeText(this, R.string.recv_sound_set, Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void saveSettings() {
        String name = etUserName.getText().toString().trim();
        if (name.isEmpty()) {
            etUserName.setError(getString(R.string.enter_name));
            etUserName.requestFocus();
            return;
        }

        prefs.setUserName(name);
        prefs.setDarkMode(switchDarkMode.isChecked());
        prefs.setFontSize(seekFontSize.getProgress() + 10);
        prefs.setFontColor(selectedFontColor);
        prefs.setBgColor(selectedBgColor);

        String[] fontKeys = {"default", "mono", "serif", "sans"};
        prefs.setFontType(fontKeys[spinnerFontType.getSelectedItemPosition()]);

        Toast.makeText(this, R.string.settings_saved, Toast.LENGTH_SHORT).show();

        // Recreate to apply theme change
        recreate();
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
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }
}
