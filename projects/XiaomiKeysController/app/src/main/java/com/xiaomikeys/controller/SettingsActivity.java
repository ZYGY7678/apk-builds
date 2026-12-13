package com.xiaomikeys.controller;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

public class SettingsActivity extends Activity {

    private SharedPreferences prefs;

    // Pointer speed
    private SeekBar sbPointerSpeed;
    private TextView tvPointerSpeedVal;

    // Scroll speed
    private SeekBar sbScrollSpeed;
    private TextView tvScrollSpeedVal;

    // Acceleration radio group
    private RadioGroup rgAccel;
    private RadioButton rbAccelOff, rbAccelLow, rbAccelHigh;

    // Boolean switches
    private Switch swSmooth, swDiagonal, swFnFast, swShiftSlow;
    private Switch swFnLock, swClickPause, swSaveMode;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        prefs = getSharedPreferences(MainActivity.PREFS_NAME, MODE_PRIVATE);

        // ── Pointer speed ────────────────────────────────────────────────
        sbPointerSpeed   = (SeekBar) findViewById(R.id.sb_pointer_speed);
        tvPointerSpeedVal = (TextView) findViewById(R.id.tv_pointer_speed_val);

        sbPointerSpeed.setMax(9); // 0-9 maps to 1-10
        int savedSpeed = prefs.getInt(MainActivity.KEY_SPEED, 4); // default 5
        sbPointerSpeed.setProgress(savedSpeed - 1);
        tvPointerSpeedVal.setText(String.valueOf(savedSpeed));

        sbPointerSpeed.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                int val = progress + 1;
                tvPointerSpeedVal.setText(String.valueOf(val));
                prefs.edit().putInt(MainActivity.KEY_SPEED, val).apply();
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });

        // Speed preset buttons
        findViewById(R.id.btn_speed_slow).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setPointerSpeed(2); }
        });
        findViewById(R.id.btn_speed_normal).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setPointerSpeed(5); }
        });
        findViewById(R.id.btn_speed_fast).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setPointerSpeed(8); }
        });

        // ── Scroll speed ─────────────────────────────────────────────────
        sbScrollSpeed   = (SeekBar) findViewById(R.id.sb_scroll_speed);
        tvScrollSpeedVal = (TextView) findViewById(R.id.tv_scroll_speed_val);

        sbScrollSpeed.setMax(7); // 0-7 maps to 1-8
        int savedScroll = prefs.getInt(MainActivity.KEY_SCROLL, 2); // default 3
        sbScrollSpeed.setProgress(savedScroll - 1);
        tvScrollSpeedVal.setText(String.valueOf(savedScroll));

        sbScrollSpeed.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                int val = progress + 1;
                tvScrollSpeedVal.setText(String.valueOf(val));
                prefs.edit().putInt(MainActivity.KEY_SCROLL, val).apply();
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });

        // Scroll preset buttons
        findViewById(R.id.btn_scroll_line).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setScrollSpeed(1); }
        });
        findViewById(R.id.btn_scroll_normal).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setScrollSpeed(3); }
        });
        findViewById(R.id.btn_scroll_page).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setScrollSpeed(6); }
        });

        // ── Acceleration ─────────────────────────────────────────────────
        rgAccel    = (RadioGroup)   findViewById(R.id.rg_accel);
        rbAccelOff = (RadioButton)  findViewById(R.id.rb_accel_off);
        rbAccelLow = (RadioButton)  findViewById(R.id.rb_accel_low);
        rbAccelHigh= (RadioButton)  findViewById(R.id.rb_accel_high);

        int savedAccel = prefs.getInt(MainActivity.KEY_ACCEL, 1);
        if (savedAccel == 0) rbAccelOff.setChecked(true);
        else if (savedAccel == 2) rbAccelHigh.setChecked(true);
        else rbAccelLow.setChecked(true);

        rgAccel.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(RadioGroup group, int checkedId) {
                int val = 1;
                if (checkedId == R.id.rb_accel_off)  val = 0;
                else if (checkedId == R.id.rb_accel_high) val = 2;
                prefs.edit().putInt(MainActivity.KEY_ACCEL, val).apply();
            }
        });

        // ── Boolean switches ─────────────────────────────────────────────
        swSmooth     = (Switch) findViewById(R.id.sw_smooth);
        swDiagonal   = (Switch) findViewById(R.id.sw_diagonal);
        swFnFast     = (Switch) findViewById(R.id.sw_fn_fast);
        swShiftSlow  = (Switch) findViewById(R.id.sw_shift_slow);
        swFnLock     = (Switch) findViewById(R.id.sw_fn_lock);
        swClickPause = (Switch) findViewById(R.id.sw_click_pause);
        swSaveMode   = (Switch) findViewById(R.id.sw_save_mode);

        swSmooth.setChecked(prefs.getBoolean(MainActivity.KEY_SMOOTH, true));
        swDiagonal.setChecked(prefs.getBoolean(MainActivity.KEY_DIAG, false));
        swFnFast.setChecked(prefs.getBoolean(MainActivity.KEY_FN_FAST, true));
        swShiftSlow.setChecked(prefs.getBoolean(MainActivity.KEY_SHIFT_SLOW, true));
        swFnLock.setChecked(prefs.getBoolean(MainActivity.KEY_FN_LOCK, true));
        swClickPause.setChecked(prefs.getBoolean(MainActivity.KEY_CLICK_PAUSE, false));
        swSaveMode.setChecked(prefs.getBoolean(MainActivity.KEY_SAVE_MODE, true));

        bindSwitch(swSmooth,     MainActivity.KEY_SMOOTH);
        bindSwitch(swDiagonal,   MainActivity.KEY_DIAG);
        bindSwitch(swFnFast,     MainActivity.KEY_FN_FAST);
        bindSwitch(swShiftSlow,  MainActivity.KEY_SHIFT_SLOW);
        bindSwitch(swFnLock,     MainActivity.KEY_FN_LOCK);
        bindSwitch(swClickPause, MainActivity.KEY_CLICK_PAUSE);
        bindSwitch(swSaveMode,   MainActivity.KEY_SAVE_MODE);

        // ── Save button ───────────────────────────────────────────────────
        findViewById(R.id.btn_save).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Toast.makeText(SettingsActivity.this,
                        R.string.settings_saved, Toast.LENGTH_SHORT).show();
                finish();
            }
        });
    }

    private void bindSwitch(Switch sw, final String key) {
        sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton btn, boolean checked) {
                prefs.edit().putBoolean(key, checked).apply();
            }
        });
    }

    private void setPointerSpeed(int val) {
        sbPointerSpeed.setProgress(val - 1);
        tvPointerSpeedVal.setText(String.valueOf(val));
        prefs.edit().putInt(MainActivity.KEY_SPEED, val).apply();
    }

    private void setScrollSpeed(int val) {
        sbScrollSpeed.setProgress(val - 1);
        tvScrollSpeedVal.setText(String.valueOf(val));
        prefs.edit().putInt(MainActivity.KEY_SCROLL, val).apply();
    }
}
