package com.keyphone.app;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.KeyEvent;
import android.widget.TextView;

public class MainActivity extends Activity {

    private TextView numberDisplay;
    private StringBuilder typed = new StringBuilder();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        numberDisplay = (TextView) findViewById(R.id.number_display);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode >= KeyEvent.KEYCODE_0 && keyCode <= KeyEvent.KEYCODE_9) {
            char digit = (char) ('0' + (keyCode - KeyEvent.KEYCODE_0));
            typed.append(digit);
            numberDisplay.setText(typed.toString());
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_CALL) {
            if (typed.length() > 0) {
                Intent intent = new Intent(Intent.ACTION_CALL);
                intent.setData(Uri.parse("tel:" + typed.toString()));
                startActivity(intent);
            }
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_ENDCALL) {
            if (typed.length() > 0) {
                typed.deleteCharAt(typed.length() - 1);
                numberDisplay.setText(typed.toString());
            }
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }
}