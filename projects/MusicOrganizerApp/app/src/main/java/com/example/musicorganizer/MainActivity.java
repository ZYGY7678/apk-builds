package com.example.musicorganizer;

import android.app.Activity;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    private static final int PERMISSION_REQUEST_CODE = 100;
    private ProgressBar progressBar;
    private TextView statusText;
    private RadioGroup radioGroup;
    private Button startButton;
    private MusicScanner musicScanner;
    private FolderOrganizer folderOrganizer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        try {
            int layoutId = getResources().getIdentifier("activity_main", "layout", getPackageName());
            setContentView(layoutId);

            int progressBarId = getResources().getIdentifier("progressBar", "id", getPackageName());
            int statusTextId = getResources().getIdentifier("statusText", "id", getPackageName());
            int radioGroupId = getResources().getIdentifier("radioGroup", "id", getPackageName());
            int startButtonId = getResources().getIdentifier("startButton", "id", getPackageName());
            
            progressBar = (ProgressBar) findViewById(progressBarId);
            statusText = (TextView) findViewById(statusTextId);
            radioGroup = (RadioGroup) findViewById(radioGroupId);
            startButton = (Button) findViewById(startButtonId);

            progressBar.setVisibility(ProgressBar.GONE);

            startButton.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (hasPermissions()) {
                        startOrganization();
                    } else {
                        requestPermissions();
                    }
                }
            });

            musicScanner = new MusicScanner(this);
            folderOrganizer = new FolderOrganizer();
        } catch (Exception e) {
            Toast.makeText(this, "שגיאה: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private boolean hasPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            return checkSelfPermission("android.permission.WRITE_EXTERNAL_STORAGE")
                    == PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }

    private void requestPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            requestPermissions(
                    new String[]{"android.permission.READ_EXTERNAL_STORAGE",
                            "android.permission.WRITE_EXTERNAL_STORAGE"},
                    PERMISSION_REQUEST_CODE);
        }
    }

    private void startOrganization() {
        int selectedId = radioGroup.getCheckedRadioButtonId();
        if (selectedId == -1) {
            Toast.makeText(this, "בחר העברה או העתקה", Toast.LENGTH_SHORT).show();
            return;
        }

        View viewAtId = findViewById(selectedId);
        if (!(viewAtId instanceof RadioButton)) {
            Toast.makeText(this, "שגיאה בבחירה", Toast.LENGTH_SHORT).show();
            return;
        }
        RadioButton selectedRadio = (RadioButton) viewAtId;
        final boolean isCopy = selectedRadio.getText().toString().contains("העתקה");

        progressBar.setVisibility(ProgressBar.VISIBLE);
        statusText.setText("סורק שירים...");
        startButton.setEnabled(false);

        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    java.util.List<MusicFile> musicFiles = musicScanner.scanAllMusic();
                    final int count = musicFiles.size();
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            statusText.setText("נמצאו " + count + " שירים");
                        }
                    });

                    boolean success = folderOrganizer.organizeMusic(musicFiles, isCopy);

                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            progressBar.setVisibility(ProgressBar.GONE);
                            startButton.setEnabled(true);
                            statusText.setText("ארגון השירים הושלם!");
                            Toast.makeText(MainActivity.this, "ארגון הושלם!", Toast.LENGTH_LONG).show();
                        }
                    });
                } catch (Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            progressBar.setVisibility(ProgressBar.GONE);
                            startButton.setEnabled(true);
                            statusText.setText("שגיאה בתהליך");
                        }
                    });
                }
            }
        }).start();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "הרשאה אושרה", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "צריך הרשאה לגישה לאחסון", Toast.LENGTH_SHORT).show();
            }
        }
    }
}