package com.ziggy.nokiakeyboard;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.LinearLayout;

public class StarMenuActivity extends Activity {

    private Button mBtnTouch;
    private Button mBtnEmoji;
    private Button mBtnSymbols;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_star_menu);

        mBtnTouch   = (Button) findViewById(R.id.btn_touch_keyboard);
        mBtnEmoji   = (Button) findViewById(R.id.btn_emoji);
        mBtnSymbols = (Button) findViewById(R.id.btn_symbols);

        mBtnTouch.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // Switch to touch keyboard (system IME picker)
                InputMethodManager imm = (InputMethodManager)
                        getSystemService(INPUT_METHOD_SERVICE);
                if (imm != null) {
                    imm.showInputMethodPicker();
                }
                finish();
            }
        });

        mBtnEmoji.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish(); // close menu first
                Intent intent = new Intent(StarMenuActivity.this, EmojiPickerActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
            }
        });

        mBtnSymbols.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
                Intent intent = new Intent(StarMenuActivity.this, SymbolsPickerActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
            }
        });

        // Focus first button for DPAD
        mBtnTouch.requestFocus();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            finish();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
            View focused = getCurrentFocus();
            if (focused == mBtnTouch) { mBtnEmoji.requestFocus(); return true; }
            if (focused == mBtnEmoji) { mBtnSymbols.requestFocus(); return true; }
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
            View focused = getCurrentFocus();
            if (focused == mBtnSymbols) { mBtnEmoji.requestFocus(); return true; }
            if (focused == mBtnEmoji)   { mBtnTouch.requestFocus(); return true; }
        }
        return super.onKeyDown(keyCode, event);
    }
}
