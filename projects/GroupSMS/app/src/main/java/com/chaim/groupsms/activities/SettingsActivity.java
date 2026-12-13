package com.chaim.groupsms.activities;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.support.v7.app.AppCompatActivity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.chaim.groupsms.R;
import com.chaim.groupsms.utils.DataManager;

public class SettingsActivity extends AppCompatActivity {

    private static final int REQUEST_SEND_RINGTONE = 301;
    private static final int REQUEST_RECV_RINGTONE = 302;

    private DataManager dm;
    private EditText etUsername;
    private SeekBar sbFontSize;
    private TextView tvFontSizeVal;
    private Spinner spFontFamily;
    private Button btnFontColor;
    private Button btnBgColor;
    private Switch swDarkMode;
    private Button btnSendSound;
    private Button btnReceiveSound;
    private Button btnSave;

    private int selectedFontColor;
    private int selectedBgColor;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applyTheme();
        setContentView(R.layout.activity_settings);

        dm = DataManager.getInstance(this);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(R.string.settings);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        etUsername = findViewById(R.id.et_username);
        sbFontSize = findViewById(R.id.sb_font_size);
        tvFontSizeVal = findViewById(R.id.tv_font_size_val);
        spFontFamily = findViewById(R.id.sp_font_family);
        btnFontColor = findViewById(R.id.btn_font_color);
        btnBgColor = findViewById(R.id.btn_bg_color);
        swDarkMode = findViewById(R.id.sw_dark_mode);
        btnSendSound = findViewById(R.id.btn_send_sound);
        btnReceiveSound = findViewById(R.id.btn_receive_sound);
        btnSave = findViewById(R.id.btn_save);

        // Load current values
        etUsername.setText(dm.getUsername());
        sbFontSize.setMax(24); // 8-32
        sbFontSize.setProgress(dm.getFontSize() - 8);
        tvFontSizeVal.setText(dm.getFontSize() + "sp");
        selectedFontColor = dm.getFontColor();
        selectedBgColor = dm.getBgColor();
        swDarkMode.setChecked(dm.isDarkMode());
        btnFontColor.setBackgroundColor(selectedFontColor);
        btnBgColor.setBackgroundColor(selectedBgColor);

        // Font family spinner
        String[] fonts = {"ברירת מחדל", "Sans Serif", "Serif", "Monospace"};
        ArrayAdapter<String> fontAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, fonts);
        fontAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spFontFamily.setAdapter(fontAdapter);
        String currentFont = dm.getFontFamily();
        if ("SANS_SERIF".equals(currentFont)) spFontFamily.setSelection(1);
        else if ("SERIF".equals(currentFont)) spFontFamily.setSelection(2);
        else if ("MONOSPACE".equals(currentFont)) spFontFamily.setSelection(3);
        else spFontFamily.setSelection(0);

        // Seekbar listener
        sbFontSize.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                tvFontSizeVal.setText((progress + 8) + "sp");
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        // Font color picker
        btnFontColor.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showColorPicker(true);
            }
        });

        // BG color picker
        btnBgColor.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showColorPicker(false);
            }
        });

        // Dark mode
        swDarkMode.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                // will apply on save
            }
        });

        // Sound pickers
        btnSendSound.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickRingtone(REQUEST_SEND_RINGTONE);
            }
        });
        btnReceiveSound.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickRingtone(REQUEST_RECV_RINGTONE);
            }
        });

        // Save
        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveSettings();
            }
        });

        btnSave.setOnKeyListener(new View.OnKeyListener() {
            @Override
            public boolean onKey(View v, int keyCode, KeyEvent event) {
                if (event.getAction() == KeyEvent.ACTION_DOWN &&
                        (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_CENTER)) {
                    saveSettings();
                    return true;
                }
                return false;
            }
        });
    }

    private void saveSettings() {
        String username = etUsername.getText().toString().trim();
        if (username.isEmpty()) {
            Toast.makeText(this, R.string.enter_username, Toast.LENGTH_SHORT).show();
            return;
        }
        dm.setUsername(username);
        dm.setFontSize(sbFontSize.getProgress() + 8);
        dm.setFontColor(selectedFontColor);
        dm.setBgColor(selectedBgColor);
        dm.setDarkMode(swDarkMode.isChecked());

        int fontPos = spFontFamily.getSelectedItemPosition();
        String[] fontKeys = {"DEFAULT", "SANS_SERIF", "SERIF", "MONOSPACE"};
        dm.setFontFamily(fontKeys[fontPos]);

        Toast.makeText(this, R.string.settings_saved, Toast.LENGTH_SHORT).show();
        finish();
    }

    private void showColorPicker(final boolean isFontColor) {
        // Simple color picker with preset colors
        final int[] colors = {
                Color.BLACK, Color.WHITE, Color.DKGRAY, Color.GRAY,
                Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW,
                Color.CYAN, Color.MAGENTA, 0xFF1565C0, 0xFF2E7D32,
                0xFFB71C1C, 0xFFFF6F00, 0xFF4A148C, 0xFF006064
        };
        String[] colorNames = {
                "שחור", "לבן", "אפור כהה", "אפור",
                "אדום", "ירוק", "כחול", "צהוב",
                "ציאן", "מגנטה", "כחול כהה", "ירוק כהה",
                "אדום כהה", "כתום", "סגול", "טורקיז"
        };

        new android.app.AlertDialog.Builder(this)
                .setTitle(isFontColor ? R.string.pick_font_color : R.string.pick_bg_color)
                .setItems(colorNames, new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface dialog, int which) {
                        if (isFontColor) {
                            selectedFontColor = colors[which];
                            btnFontColor.setBackgroundColor(selectedFontColor);
                        } else {
                            selectedBgColor = colors[which];
                            btnBgColor.setBackgroundColor(selectedBgColor);
                        }
                    }
                })
                .show();
    }

    private void pickRingtone(int requestCode) {
        Intent intent = new Intent(RingtoneManager.ACTION_RINGTONE_PICKER);
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION);
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true);
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true);
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE,
                requestCode == REQUEST_SEND_RINGTONE ? getString(R.string.send_sound) : getString(R.string.receive_sound));
        startActivityForResult(intent, requestCode);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) return;

        Uri uri = data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI);
        String uriStr = uri != null ? uri.toString() : "none";

        if (requestCode == REQUEST_SEND_RINGTONE) {
            dm.setSendSound(uriStr);
            Toast.makeText(this, R.string.sound_set, Toast.LENGTH_SHORT).show();
        } else if (requestCode == REQUEST_RECV_RINGTONE) {
            dm.setReceiveSound(uriStr);
            Toast.makeText(this, R.string.sound_set, Toast.LENGTH_SHORT).show();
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
