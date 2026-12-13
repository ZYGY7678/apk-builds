package com.example.applocker;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    private static final int REQUEST_ADMIN = 1;

    private DevicePolicyManager dpm;
    private ComponentName adminComponent;
    private MdmHelper mdmHelper;
    private TextView statusText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        dpm = (DevicePolicyManager) getSystemService(DEVICE_POLICY_SERVICE);
        adminComponent = new ComponentName(this, AdminReceiver.class);
        mdmHelper = new MdmHelper(this);

        statusText = findViewById(R.id.statusText);
        Button btnEnableAdmin = findViewById(R.id.btnEnableAdmin);
        Button btnStartService = findViewById(R.id.btnStartService);
        Button btnSetPassword = findViewById(R.id.btnSetPassword);
        Button btnPickApps = findViewById(R.id.btnPickApps);
        Button btnDeviceOwnerInfo = findViewById(R.id.btnDeviceOwnerInfo);
        Button btnToggleKiosk = findViewById(R.id.btnToggleKiosk);
        Button btnBlockFactoryReset = findViewById(R.id.btnBlockFactoryReset);

        btnEnableAdmin.setOnClickListener(v -> requestAdminPermission());

        btnStartService.setOnClickListener(v -> {
            if (!dpm.isAdminActive(adminComponent)) {
                Toast.makeText(this, "יש להפעיל קודם הרשאות מנהל מכשיר", Toast.LENGTH_SHORT).show();
                return;
            }
            startService(new Intent(this, LockService.class));
            Toast.makeText(this, "שירות הנעילה הופעל", Toast.LENGTH_SHORT).show();
        });

        btnSetPassword.setOnClickListener(v -> showSetPinDialog());

        btnPickApps.setOnClickListener(v ->
                startActivity(new Intent(this, AppListActivity.class)));

        btnDeviceOwnerInfo.setOnClickListener(v -> showDeviceOwnerInfoDialog());

        btnToggleKiosk.setOnClickListener(v -> {
            if (!mdmHelper.isDeviceOwner()) {
                Toast.makeText(this, "האפליקציה חייבת להיות Device Owner כדי להפעיל מצב Kiosk",
                        Toast.LENGTH_LONG).show();
                return;
            }
            mdmHelper.enableKioskForSelf();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                mdmHelper.setStatusBarDisabled(true);
            }
            Toast.makeText(this, "מצב Kiosk הופעל", Toast.LENGTH_SHORT).show();
        });

        btnBlockFactoryReset.setOnClickListener(v -> {
            if (!mdmHelper.isDeviceOwner()) {
                Toast.makeText(this, "דורש הרשאות Device Owner", Toast.LENGTH_SHORT).show();
                return;
            }
            mdmHelper.setFactoryResetDisabled(true);
            Toast.makeText(this, "איפוס יצרן מה-Settings נחסם", Toast.LENGTH_SHORT).show();
        });

        updateStatus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateStatus();
    }

    private void updateStatus() {
        boolean isAdmin = dpm.isAdminActive(adminComponent);
        boolean isOwner = mdmHelper.isDeviceOwner();
        String text = "מנהל מכשיר: " + (isAdmin ? "פעיל" : "לא פעיל")
                + "\nDevice Owner (MDM מלא): " + (isOwner ? "פעיל" : "לא פעיל");
        statusText.setText(text);
    }

    private void requestAdminPermission() {
        if (!dpm.isAdminActive(adminComponent)) {
            Intent intent = new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
            intent.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent);
            intent.putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    "יש להפעיל הרשאת מנהל כדי שהאפליקציה תוכל למנוע הסרה ולחסום אפליקציות אחרות");
            startActivityForResult(intent, REQUEST_ADMIN);
        } else {
            Toast.makeText(this, "הרשאות מנהל כבר פעילות", Toast.LENGTH_SHORT).show();
        }
    }

    private void showSetPinDialog() {
        final EditText input = new EditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER
                | android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD);

        new AlertDialog.Builder(this)
                .setTitle("הגדר קוד נעילה חדש")
                .setView(input)
                .setPositiveButton("שמור", (dialog, which) -> {
                    String newPin = input.getText().toString();
                    if (!newPin.isEmpty()) {
                        PrefsHelper.savePin(this, newPin);
                        Toast.makeText(this, "הקוד נשמר", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("ביטול", null)
                .show();
    }

    private void showDeviceOwnerInfoDialog() {
        String command = mdmHelper.getAdbEnrollCommand();
        String message = "כדי לקבל שליטת MDM מלאה (Device Owner), האפליקציה חייבת "
                + "להיות מוגדרת כ-Device Owner. זה אפשרי רק במכשיר ללא חשבון Google מוגדר "
                + "(מכשיר אחרי איפוס יצרן, לפני הוספת חשבון), באמצעות ADB ממחשב:\n\n"
                + command
                + "\n\nלאחר ההרצה, חזור למסך זה - הסטטוס יתעדכן אוטומטית.";

        new AlertDialog.Builder(this)
                .setTitle("הפעלת מצב MDM (Device Owner)")
                .setMessage(message)
                .setPositiveButton("הבנתי", null)
                .show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_ADMIN) {
            updateStatus();
        }
    }
}