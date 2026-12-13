package com.mitmachim.prayermode;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.Toast;

public class SettingsActivity extends Activity {

    private CheckBox cbDarkMode;
    private CheckBox cbHasSms;
    private EditText etMessage;
    private EditText etShacharit;
    private EditText etMincha;
    private EditText etArvit;

    private CheckBox cbSchedShacharit;
    private EditText etShacharitHour;
    private EditText etShacharitMinute;

    private CheckBox cbSchedMincha;
    private EditText etMinchaHour;
    private EditText etMinchaMinute;

    private CheckBox cbSchedArvit;
    private EditText etArvitHour;
    private EditText etArvitMinute;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        setTheme(PrefsHelper.isDarkMode(this)
                ? android.R.style.Theme_Holo
                : android.R.style.Theme_Holo_Light);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        cbDarkMode = (CheckBox) findViewById(R.id.cbDarkMode);
        cbHasSms = (CheckBox) findViewById(R.id.cbHasSms);
        etMessage = (EditText) findViewById(R.id.etMessage);
        etShacharit = (EditText) findViewById(R.id.etShacharit);
        etMincha = (EditText) findViewById(R.id.etMincha);
        etArvit = (EditText) findViewById(R.id.etArvit);

        cbSchedShacharit = (CheckBox) findViewById(R.id.cbSchedShacharit);
        etShacharitHour = (EditText) findViewById(R.id.etShacharitHour);
        etShacharitMinute = (EditText) findViewById(R.id.etShacharitMinute);

        cbSchedMincha = (CheckBox) findViewById(R.id.cbSchedMincha);
        etMinchaHour = (EditText) findViewById(R.id.etMinchaHour);
        etMinchaMinute = (EditText) findViewById(R.id.etMinchaMinute);

        cbSchedArvit = (CheckBox) findViewById(R.id.cbSchedArvit);
        etArvitHour = (EditText) findViewById(R.id.etArvitHour);
        etArvitMinute = (EditText) findViewById(R.id.etArvitMinute);

        Button btnSave = (Button) findViewById(R.id.btnSave);
        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveSettings();
            }
        });

        loadSettings();
    }

    private void loadSettings() {
        cbDarkMode.setChecked(PrefsHelper.isDarkMode(this));
        cbHasSms.setChecked(PrefsHelper.getHasSms(this));
        etMessage.setText(PrefsHelper.getMessage(this));
        etShacharit.setText(String.valueOf(PrefsHelper.getShacharitMinutes(this)));
        etMincha.setText(String.valueOf(PrefsHelper.getMinchaMinutes(this)));
        etArvit.setText(String.valueOf(PrefsHelper.getArvitMinutes(this)));

        cbSchedShacharit.setChecked(PrefsHelper.isShacharitSchedEnabled(this));
        etShacharitHour.setText(String.valueOf(PrefsHelper.getShacharitSchedHour(this)));
        etShacharitMinute.setText(String.valueOf(PrefsHelper.getShacharitSchedMinute(this)));

        cbSchedMincha.setChecked(PrefsHelper.isMinchaSchedEnabled(this));
        etMinchaHour.setText(String.valueOf(PrefsHelper.getMinchaSchedHour(this)));
        etMinchaMinute.setText(String.valueOf(PrefsHelper.getMinchaSchedMinute(this)));

        cbSchedArvit.setChecked(PrefsHelper.isArvitSchedEnabled(this));
        etArvitHour.setText(String.valueOf(PrefsHelper.getArvitSchedHour(this)));
        etArvitMinute.setText(String.valueOf(PrefsHelper.getArvitSchedMinute(this)));
    }

    private void saveSettings() {
        SharedPreferences.Editor editor = PrefsHelper.get(this).edit();

        editor.putBoolean(PrefsHelper.KEY_DARK_MODE, cbDarkMode.isChecked());
        editor.putBoolean(PrefsHelper.KEY_HAS_SMS, cbHasSms.isChecked());

        String message = etMessage.getText().toString().trim();
        if (message.length() == 0) {
            message = getString(R.string.default_sms_message);
        }
        editor.putString(PrefsHelper.KEY_MESSAGE, message);

        editor.putInt(PrefsHelper.KEY_SHACHARIT_MIN,
                parseOrDefault(etShacharit, PrefsHelper.DEFAULT_SHACHARIT_MIN));
        editor.putInt(PrefsHelper.KEY_MINCHA_MIN,
                parseOrDefault(etMincha, PrefsHelper.DEFAULT_MINCHA_MIN));
        editor.putInt(PrefsHelper.KEY_ARVIT_MIN,
                parseOrDefault(etArvit, PrefsHelper.DEFAULT_ARVIT_MIN));

        editor.putBoolean(PrefsHelper.KEY_SHACHARIT_SCHED_ENABLED, cbSchedShacharit.isChecked());
        editor.putInt(PrefsHelper.KEY_SHACHARIT_SCHED_HOUR,
                parseHourOrDefault(etShacharitHour, PrefsHelper.DEFAULT_SHACHARIT_HOUR));
        editor.putInt(PrefsHelper.KEY_SHACHARIT_SCHED_MINUTE,
                parseMinuteOrDefault(etShacharitMinute, PrefsHelper.DEFAULT_SHACHARIT_MINUTE));

        editor.putBoolean(PrefsHelper.KEY_MINCHA_SCHED_ENABLED, cbSchedMincha.isChecked());
        editor.putInt(PrefsHelper.KEY_MINCHA_SCHED_HOUR,
                parseHourOrDefault(etMinchaHour, PrefsHelper.DEFAULT_MINCHA_HOUR));
        editor.putInt(PrefsHelper.KEY_MINCHA_SCHED_MINUTE,
                parseMinuteOrDefault(etMinchaMinute, PrefsHelper.DEFAULT_MINCHA_MINUTE));

        editor.putBoolean(PrefsHelper.KEY_ARVIT_SCHED_ENABLED, cbSchedArvit.isChecked());
        editor.putInt(PrefsHelper.KEY_ARVIT_SCHED_HOUR,
                parseHourOrDefault(etArvitHour, PrefsHelper.DEFAULT_ARVIT_HOUR));
        editor.putInt(PrefsHelper.KEY_ARVIT_SCHED_MINUTE,
                parseMinuteOrDefault(etArvitMinute, PrefsHelper.DEFAULT_ARVIT_MINUTE));

        editor.apply();

        PrayerScheduler.rescheduleAll(this);

        Toast.makeText(this, R.string.saved_toast, Toast.LENGTH_SHORT).show();
        finish();
    }

    private int parseHourOrDefault(EditText editText, int defaultValue) {
        try {
            int value = Integer.parseInt(editText.getText().toString().trim());
            return (value >= 0 && value <= 23) ? value : defaultValue;
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private int parseMinuteOrDefault(EditText editText, int defaultValue) {
        try {
            int value = Integer.parseInt(editText.getText().toString().trim());
            return (value >= 0 && value <= 59) ? value : defaultValue;
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private int parseOrDefault(EditText editText, int defaultValue) {
        try {
            String text = editText.getText().toString().trim();
            int value = Integer.parseInt(text);
            return value > 0 ? value : defaultValue;
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}
