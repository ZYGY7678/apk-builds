package com.xiaomikeys.controller;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    public static final String PREFS_NAME = "XiaomiKeysPrefs";
    public static final String KEY_MODE   = "input_mode";       // "mouse" | "keys"
    public static final String KEY_SPEED  = "mouse_speed";      // 1-10
    public static final String KEY_SCROLL = "scroll_speed";     // 1-8
    public static final String KEY_ACCEL  = "acceleration";     // 0=off 1=low 2=high
    public static final String KEY_SMOOTH = "smooth_pointer";   // boolean
    public static final String KEY_DIAG   = "diagonal_lock";    // boolean
    public static final String KEY_FN_FAST = "fn_fast";         // boolean
    public static final String KEY_SHIFT_SLOW = "shift_slow";   // boolean
    public static final String KEY_FN_LOCK = "fn_lock";         // boolean
    public static final String KEY_CLICK_PAUSE = "click_pause"; // boolean
    public static final String KEY_SAVE_MODE = "save_mode";     // boolean

    private SharedPreferences prefs;
    private TextView tvMode;
    private TextView tvModeDesc;
    private ImageView ivModeIcon;
    private View btnToggleMode;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        tvMode     = (TextView) findViewById(R.id.tv_mode);
        tvModeDesc = (TextView) findViewById(R.id.tv_mode_desc);
        ivModeIcon = (ImageView) findViewById(R.id.iv_mode_icon);
        btnToggleMode = findViewById(R.id.btn_toggle_mode);

        btnToggleMode.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleMode();
            }
        });

        findViewById(R.id.btn_settings).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            }
        });

        updateModeUI();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateModeUI();
    }

    // ── Star key (*) captured here ──────────────────────────────────────
    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        // KeyEvent.KEYCODE_STAR = 17  (the * key on Xiaomi built-in pointer)
        if (keyCode == KeyEvent.KEYCODE_STAR) {
            toggleMode();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    // ── Toggle between mouse-mode and keys-mode ──────────────────────────
    void toggleMode() {
        String current = prefs.getString(KEY_MODE, "mouse");
        String next    = current.equals("mouse") ? "keys" : "mouse";
        prefs.edit().putString(KEY_MODE, next).apply();
        updateModeUI();

        String msg = next.equals("mouse")
                ? getString(R.string.mode_switched_mouse)
                : getString(R.string.mode_switched_keys);
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }

    private void updateModeUI() {
        String mode = prefs.getString(KEY_MODE, "mouse");
        if (mode.equals("mouse")) {
            tvMode.setText(R.string.mode_mouse);
            tvModeDesc.setText(R.string.mode_mouse_desc);
            ivModeIcon.setImageResource(R.drawable.ic_mouse);
            btnToggleMode.setBackgroundResource(R.drawable.bg_btn_mouse);
        } else {
            tvMode.setText(R.string.mode_keys);
            tvModeDesc.setText(R.string.mode_keys_desc);
            ivModeIcon.setImageResource(R.drawable.ic_keyboard);
            btnToggleMode.setBackgroundResource(R.drawable.bg_btn_keys);
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.action_settings) {
            startActivity(new Intent(this, SettingsActivity.class));
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}
