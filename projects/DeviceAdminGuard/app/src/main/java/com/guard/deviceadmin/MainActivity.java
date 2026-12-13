package com.guard.deviceadmin;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.*;

public class MainActivity extends Activity {
    private TextView tvService, tvState;
    private EditText etPass, etNew;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_main);
        tvService = (TextView) findViewById(R.id.tvService);
        tvState = (TextView) findViewById(R.id.tvState);
        etPass = (EditText) findViewById(R.id.etPass);
        etNew = (EditText) findViewById(R.id.etNew);

        findViewById(R.id.btnAccess).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
        });
        findViewById(R.id.btnOn).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { Prefs.setEnabled(MainActivity.this, true); Prefs.clearPause(MainActivity.this); refresh(); }
        });
        findViewById(R.id.btnOff).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { if (authorized()) { Prefs.setEnabled(MainActivity.this, false); refresh(); } }
        });
        findViewById(R.id.btnPause).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { if (authorized()) { Prefs.pauseFor(MainActivity.this, 10 * 60 * 1000L); refresh(); } }
        });
        findViewById(R.id.btnSetPass).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String n = etNew.getText().toString();
                if (n.length() < 4) { toast("סיסמה חדשה: לפחות 4 תווים"); return; }
                if (Prefs.hasPassword(MainActivity.this) && !Prefs.check(MainActivity.this, etPass.getText().toString())) {
                    toast("סיסמה נוכחית שגויה"); return;
                }
                Prefs.setPassword(MainActivity.this, n);
                etNew.setText(""); etPass.setText("");
                toast("הסיסמה נשמרה");
            }
        });
    }

    @Override protected void onResume() { super.onResume(); refresh(); }

    private boolean authorized() {
        if (!Prefs.hasPassword(this)) { toast("הגדר סיסמה קודם"); return false; }
        if (!Prefs.check(this, etPass.getText().toString())) { toast("סיסמה שגויה"); return false; }
        etPass.setText("");
        return true;
    }

    private void refresh() {
        tvService.setText(isServiceOn() ? "שירות הנגישות: פעיל" : "שירות הנגישות: כבוי - הפעל בהגדרות נגישות");
        String s;
        long left = Prefs.pausedUntil(this) - System.currentTimeMillis();
        if (!Prefs.isEnabled(this)) s = "ההגנה: כבויה";
        else if (left > 0) s = "ההגנה: מושהית עוד " + (left / 60000 + 1) + " דק'";
        else s = "ההגנה: פעילה";
        tvState.setText(s);
    }

    private boolean isServiceOn() {
        String en = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (en == null) return false;
        ComponentName cn = new ComponentName(this, GuardService.class);
        return en.contains(cn.flattenToString()) || en.contains(cn.flattenToShortString());
    }

    private void toast(String m) { Toast.makeText(this, m, Toast.LENGTH_SHORT).show(); }
}