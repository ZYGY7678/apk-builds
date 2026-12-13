package com.chaim.groupsms.activities;

import android.content.Intent;
import android.os.Bundle;
import android.support.v7.app.AppCompatActivity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import com.chaim.groupsms.R;
import com.chaim.groupsms.utils.DataManager;
import com.chaim.groupsms.utils.PermissionHelper;

public class SplashActivity extends AppCompatActivity {

    private EditText etUsername;
    private Button btnStart;
    private DataManager dm;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        dm = DataManager.getInstance(this);

        // If already set up, go directly to main
        if (!dm.isFirstRun()) {
            goToMain();
            return;
        }

        setContentView(R.layout.activity_splash);
        etUsername = findViewById(R.id.et_username);
        btnStart = findViewById(R.id.btn_start);

        btnStart.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveAndContinue();
            }
        });

        etUsername.setOnKeyListener(new View.OnKeyListener() {
            @Override
            public boolean onKey(View v, int keyCode, KeyEvent event) {
                if (event.getAction() == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_ENTER) {
                    saveAndContinue();
                    return true;
                }
                return false;
            }
        });

        // Request permissions
        if (!PermissionHelper.hasSmsPermissions(this)) {
            PermissionHelper.requestSmsPermissions(this);
        }
    }

    private void saveAndContinue() {
        String name = etUsername.getText().toString().trim();
        if (name.isEmpty()) {
            Toast.makeText(this, R.string.enter_username, Toast.LENGTH_SHORT).show();
            return;
        }
        dm.setUsername(name);
        goToMain();
    }

    private void goToMain() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }
}
