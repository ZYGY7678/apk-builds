package com.example.longpresspointerspeed;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.io.DataOutputStream;

public class MainActivity extends AppCompatActivity {

    public static final String PREFS = "lpps_prefs";
    public static final String KEY_HOLD_MS = "hold_ms";
    public static final String KEY_SPEEDS = "speeds";
    public static final String KEY_SPEED_INDEX = "speed_index";

    private TextView statusText;
    private EditText holdMsEdit;
    private EditText speedsEdit;
    private Button toggleButton;
    private boolean serviceRunning = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        statusText = findViewById(R.id.statusText);
        holdMsEdit = findViewById(R.id.holdMsEdit);
        speedsEdit = findViewById(R.id.speedsEdit);
        toggleButton = findViewById(R.id.toggleButton);
        Button checkRootButton = findViewById(R.id.checkRootButton);

        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        holdMsEdit.setText(String.valueOf(prefs.getLong(KEY_HOLD_MS, 800)));
        speedsEdit.setText(prefs.getString(KEY_SPEEDS, "-7,-4,-1,2,5,7"));

        toggleButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!serviceRunning) {
                    startMonitorService();
                } else {
                    stopMonitorService();
                }
            }
        });

        checkRootButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                checkRoot();
            }
        });
    }

    private void saveSettings() {
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        SharedPreferences.Editor editor = prefs.edit();
        try {
            long holdMs = Long.parseLong(holdMsEdit.getText().toString().trim());
            editor.putLong(KEY_HOLD_MS, holdMs);
        } catch (NumberFormatException e) {
            editor.putLong(KEY_HOLD_MS, 800);
        }
        editor.putString(KEY_SPEEDS, speedsEdit.getText().toString().trim());
        editor.putInt(KEY_SPEED_INDEX, 0);
        editor.apply();
    }

    private void startMonitorService() {
        saveSettings();
        Intent intent = new Intent(this, KeyMonitorService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent);
        } else {
            startService(intent);
        }
        serviceRunning = true;
        toggleButton.setText(getString(R.string.stop_service));
        statusText.setText(getString(R.string.status_running));
    }

    private void stopMonitorService() {
        Intent intent = new Intent(this, KeyMonitorService.class);
        stopService(intent);
        serviceRunning = false;
        toggleButton.setText(getString(R.string.start_service));
        statusText.setText(getString(R.string.status_stopped));
    }

    private void checkRoot() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                final boolean has = hasRoot();
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        Toast.makeText(MainActivity.this,
                                has ? getString(R.string.root_ok) : getString(R.string.root_missing),
                                Toast.LENGTH_LONG).show();
                    }
                });
            }
        }).start();
    }

    public static boolean hasRoot() {
        Process process = null;
        try {
            process = Runtime.getRuntime().exec("su");
            DataOutputStream os = new DataOutputStream(process.getOutputStream());
            os.writeBytes("id\n");
            os.writeBytes("exit\n");
            os.flush();
            int result = process.waitFor();
            return result == 0;
        } catch (Exception e) {
            return false;
        } finally {
            if (process != null) {
                process.destroy();
            }
        }
    }
}
