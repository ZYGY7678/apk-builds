package com.example.applocker;

import android.app.Activity;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

public class LockScreenActivity extends Activity {

    private EditText pinInput;
    private MdmHelper mdmHelper;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_lock_screen);

        mdmHelper = new MdmHelper(this);

        pinInput = findViewById(R.id.pinInput);
        Button btnUnlock = findViewById(R.id.btnUnlock);

        btnUnlock.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String entered = pinInput.getText().toString();
                String correctPin = PrefsHelper.getPin(LockScreenActivity.this);

                if (entered.equals(correctPin)) {
                    exitKioskIfNeeded();
                    finish();
                } else {
                    Toast.makeText(LockScreenActivity.this, "קוד שגוי", Toast.LENGTH_SHORT).show();
                    pinInput.setText("");
                }
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        // If this device is enrolled as Device Owner, force true kiosk mode: the user
        // cannot use home/recents/back to escape the block screen without the PIN.
        if (mdmHelper.isDeviceOwner() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            mdmHelper.enableKioskForPackages(new String[]{getPackageName()});
            startLockTask();
        }
    }

    private void exitKioskIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            try {
                stopLockTask();
            } catch (IllegalArgumentException ignored) {
                // Not currently in lock task mode - nothing to stop
            }
        }
    }

    @Override
    public void onBackPressed() {
        // Prevent leaving the lock screen via back button without entering PIN
        // Intentionally does nothing
    }
}