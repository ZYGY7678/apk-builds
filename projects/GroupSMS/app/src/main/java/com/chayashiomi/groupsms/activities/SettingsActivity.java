package com.chayashiomi.groupsms.activities;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.support.v7.app.AppCompatActivity;
import android.view.MenuItem;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.chayashiomi.groupsms.R;
import com.chayashiomi.groupsms.utils.PrefsManager;

public class SettingsActivity extends AppCompatActivity {

    private EditText etUsername;
    private Switch switchDarkMode;
    private SeekBar seekFontSize;
    private TextView tvFontSizeValue;
    private Spinner spinnerFont;
    private View swatchFontColor;
    private View swatchBgColor;
    private TextView tvSendSound;
    private TextView tvReceiveSound;

    private PrefsManager prefs;

    private static final int REQ_SEND_SOUND    = 20;
    private static final int REQ_RECEIVE_SOUND = 21;

    private static final int[] FONT_COLORS = {
        Color.BLACK, Color.WHITE, Color.DKGRAY,
        0xFF1976D2, 0xFF388E3C, 0xFFE53935
    };
    private static final int[] BG_COLORS = {
        Color.WHITE, Color.BLACK, 0xFFF5F5F5,
        0xFF1A1A2E, 0xFFE8F5E9, 0xFFE3F2FD
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = PrefsManager.getInstance(this);

        if (prefs.isDarkMode()) setTheme(R.style.AppTheme_Dark);

        setContentView(R.layout.activity_settings);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(R.string.settings);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        etUsername       = (EditText) findViewById(R.id.etUsername);
        switchDarkMode   = (Switch) findViewById(R.id.switchDarkMode);
        seekFontSize     = (SeekBar) findViewById(R.id.seekFontSize);
        tvFontSizeValue  = (TextView) findViewById(R.id.tvFontSizeValue);
        spinnerFont      = (Spinner) findViewById(R.id.spinnerFont);
        swatchFontColor  = findViewById(R.id.swatchFontColor);
        swatchBgColor    = findViewById(R.id.swatchBgColor);
        tvSendSound      = (TextView) findViewById(R.id.tvSendSound);
        tvReceiveSound   = (TextView) findViewById(R.id.tvReceiveSound);

        // Load current values
        etUsername.setText(prefs.getUsername());
        switchDarkMode.setChecked(prefs.isDarkMode());

        int fontSize = prefs.getFontSize();
        seekFontSize.setProgress(fontSize - 10); // range 10-30
        tvFontSizeValue.setText(fontSize + "sp");

        swatchFontColor.setBackgroundColor(prefs.getFontColor());
        swatchBgColor.setBackgroundColor(prefs.getBgColor());

        // Font spinner
        String[] fonts = {"ברירת מחדל", "Sans-Serif", "Serif", "Monospace"};
        ArrayAdapter<String> fontAdapter = new ArrayAdapter<>(this,
            android.R.layout.simple_spinner_item, fonts);
        fontAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerFont.setAdapter(fontAdapter);

        // Dark mode toggle
        switchDarkMode.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                prefs.setDarkMode(isChecked);
                recreate();
            }
        });

        // Font size
        seekFontSize.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int size = progress + 10;
                prefs.setFontSize(size);
                tvFontSizeValue.setText(size + "sp");
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        // Font color picker
        swatchFontColor.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                showColorPicker(true);
            }
        });

        // BG color picker
        swatchBgColor.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                showColorPicker(false);
            }
        });

        // Send sound
        tvSendSound.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                showSoundPicker(true);
            }
        });

        // Receive sound
        tvReceiveSound.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                showSoundPicker(false);
            }
        });

        // Save username on focus change
        etUsername.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean hasFocus) {
                if (!hasFocus) {
                    prefs.setUsername(etUsername.getText().toString().trim());
                }
            }
        });

        // Keyboard navigation
        etUsername.setNextFocusDownId(R.id.seekFontSize);
    }

    private void showColorPicker(final boolean isFontColor) {
        String[] colorNames = {
            getString(R.string.color_black), getString(R.string.color_white),
            getString(R.string.color_gray),  getString(R.string.color_blue),
            getString(R.string.color_green), getString(R.string.color_red)
        };
        final int[] colors = isFontColor ? FONT_COLORS : BG_COLORS;

        new AlertDialog.Builder(this)
            .setTitle(isFontColor ? R.string.font_color : R.string.bg_color)
            .setItems(colorNames, new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface dialog, int which) {
                    int color = colors[which];
                    if (isFontColor) {
                        prefs.setFontColor(color);
                        swatchFontColor.setBackgroundColor(color);
                    } else {
                        prefs.setBgColor(color);
                        swatchBgColor.setBackgroundColor(color);
                    }
                }
            })
            .show();
    }

    private void showSoundPicker(final boolean isSend) {
        String[] options = {
            getString(R.string.sound_default),
            getString(R.string.sound_none),
            getString(R.string.sound_custom)
        };
        new AlertDialog.Builder(this)
            .setTitle(isSend ? R.string.send_sound : R.string.receive_sound)
            .setItems(options, new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface dialog, int which) {
                    if (which == 0) {
                        if (isSend) prefs.setSendSound("default");
                        else prefs.setReceiveSound("default");
                    } else if (which == 1) {
                        if (isSend) prefs.setSendSound("none");
                        else prefs.setReceiveSound("none");
                    } else {
                        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                        intent.setType("audio/*");
                        startActivityForResult(intent, isSend ? REQ_SEND_SOUND : REQ_RECEIVE_SOUND);
                    }
                }
            })
            .show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode == RESULT_OK && data != null && data.getData() != null) {
            String path = data.getData().toString();
            if (requestCode == REQ_SEND_SOUND) {
                prefs.setSendSound(path);
                Toast.makeText(this, R.string.sound_set, Toast.LENGTH_SHORT).show();
            } else if (requestCode == REQ_RECEIVE_SOUND) {
                prefs.setReceiveSound(path);
                Toast.makeText(this, R.string.sound_set, Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        prefs.setUsername(etUsername.getText().toString().trim());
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
