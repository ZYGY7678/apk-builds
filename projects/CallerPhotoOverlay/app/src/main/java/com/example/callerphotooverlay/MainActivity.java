package com.example.callerphotooverlay;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import android.view.View;

public class MainActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        updateStatus();

        // כפתור ניהול תמונות לאנשי קשר
        Button btnContacts = (Button) findViewById(R.id.btn_contacts);
        btnContacts.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, ContactsActivity.class));
            }
        });

        // הרשאת Overlay
        Button btnOverlay = (Button) findViewById(R.id.btn_overlay_permission);
        btnOverlay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("הרשאת Overlay")
                        .setMessage("אם האפליקציה לא מציגה תמונה מעל מסך השיחה, " +
                                "לך ל: הגדרות > אפליקציות > CallerPhotoOverlay > " +
                                "הרשאות > חלונות קופצים / הצגה מעל אפליקציות אחרות")
                        .setPositiveButton("הבנתי", null)
                        .show();
            }
        });

        // בדיקת Overlay
        Button btnTest = (Button) findViewById(R.id.btn_test);
        btnTest.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent serviceIntent = new Intent(MainActivity.this, OverlayService.class);
                serviceIntent.setAction(OverlayService.ACTION_SHOW);
                serviceIntent.putExtra(OverlayService.EXTRA_NUMBER, "0501234567");
                startService(serviceIntent);
                Toast.makeText(MainActivity.this, "מוצג Overlay בדיקה — לחץ כפתור חיוג לסגור", Toast.LENGTH_LONG).show();
            }
        });

        // סגור Overlay
        Button btnStop = (Button) findViewById(R.id.btn_stop);
        btnStop.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent serviceIntent = new Intent(MainActivity.this, OverlayService.class);
                serviceIntent.setAction(OverlayService.ACTION_HIDE);
                startService(serviceIntent);
            }
        });
    }

    private void updateStatus() {
        TextView tvStatus = (TextView) findViewById(R.id.tv_status);
        tvStatus.setText("האפליקציה פעילה ✓\nממתינה לשיחות נכנסות");
    }
}