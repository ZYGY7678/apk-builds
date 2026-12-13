package com.ziggy.nokiakeyboard;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.TextView;

public class SetupActivity extends Activity {

    private Button mBtnEnable;
    private Button mBtnSetDefault;
    private TextView mTvDone;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_setup);

        mBtnEnable = (Button) findViewById(R.id.btn_enable);
        mBtnSetDefault = (Button) findViewById(R.id.btn_set_default);
        mTvDone = (TextView) findViewById(R.id.tv_done);

        mBtnEnable.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // Open Language & Input settings so user can enable our keyboard
                Intent intent = new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS);
                startActivity(intent);
            }
        });

        mBtnSetDefault.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // Show system IME picker to set as default
                InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                if (imm != null) {
                    imm.showInputMethodPicker();
                }
            }
        });

        // Default focus on first button for DPAD navigation
        mBtnEnable.requestFocus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Check if our IME is now default
        if (isOurKeyboardDefault()) {
            mTvDone.setVisibility(View.VISIBLE);
        }
    }

    private boolean isOurKeyboardDefault() {
        String defaultIme = Settings.Secure.getString(
                getContentResolver(),
                Settings.Secure.DEFAULT_INPUT_METHOD);
        return defaultIme != null && defaultIme.contains("com.ziggy.nokiakeyboard");
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        // DPAD navigation between buttons
        if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
            View focused = getCurrentFocus();
            if (focused == mBtnEnable) {
                mBtnSetDefault.requestFocus();
                return true;
            }
        } else if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
            View focused = getCurrentFocus();
            if (focused == mBtnSetDefault) {
                mBtnEnable.requestFocus();
                return true;
            }
        }
        return super.onKeyDown(keyCode, event);
    }
}
