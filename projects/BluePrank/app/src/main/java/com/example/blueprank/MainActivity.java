package com.example.blueprank;

import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.os.Bundle;
import android.os.Handler;
import androidx.appcompat.app.AppCompatActivity;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private EditText targetNameInput;
    private Button startButton;
    private Button resetButton;
    private ScrollView consoleScroll;
    private TextView consoleText;

    private final Handler handler = new Handler();
    private final List<Runnable> pendingRunnables = new ArrayList<>();

    private ProgressDialog scanDialog;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        targetNameInput = findViewById(R.id.targetNameInput);
        startButton = findViewById(R.id.startButton);
        resetButton = findViewById(R.id.resetButton);
        consoleScroll = findViewById(R.id.consoleScroll);
        consoleText = findViewById(R.id.consoleText);

        startButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startPrank();
            }
        });

        resetButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                resetPrank();
            }
        });
    }

    private void startPrank() {
        String targetName = targetNameInput.getText().toString().trim();
        if (TextUtils.isEmpty(targetName)) {
            targetName = "מכשיר לא ידוע";
        }
        final String finalTargetName = targetName;

        startButton.setEnabled(false);
        consoleText.setText("");

        // שלב 1: דיאלוג "סריקת מכשירים" מזויף - אין חיבור בלוטוס אמיתי
        scanDialog = new ProgressDialog(this);
        scanDialog.setMessage("מחפש מכשירי בלוטוס בסביבה...");
        scanDialog.setCancelable(false);
        scanDialog.show();

        postDelayed(new Runnable() {
            @Override
            public void run() {
                if (scanDialog != null) {
                    scanDialog.setMessage("נמצא מכשיר: " + finalTargetName + "\nמתחבר...");
                }
            }
        }, 1400);

        postDelayed(new Runnable() {
            @Override
            public void run() {
                if (scanDialog != null) {
                    scanDialog.dismiss();
                }
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("החיבור אושר")
                        .setMessage("מחובר בהצלחה אל: " + finalTargetName)
                        .setCancelable(false)
                        .setPositiveButton("המשך", new android.content.DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(android.content.DialogInterface dialog, int which) {
                                dialog.dismiss();
                                runConsoleSequence(finalTargetName);
                            }
                        })
                        .show();
            }
        }, 3000);
    }

    private void runConsoleSequence(String targetName) {
        String[] lines = new String[]{
                "מתחיל גישה מרחוק אל " + targetName + " ...",
                "סורק פורטים פתוחים...",
                "עוקף אבטחה... 17%",
                "עוקף אבטחה... 42%",
                "עוקף אבטחה... 68%",
                "עוקף אבטחה... 91%",
                "גישה אושרה!",
                "טוען רשימת קבצים...",
                "נמצאו 214 קבצים",
                "מוחק נתונים... (מדומה בלבד)",
                "מתקין תוסף 'וירוס_בדיחה.apk' ... (מדומה בלבד)",
                "חוסם את מסך המכשיר...",
                "שולח פקודת השבתה...",
                "הפעולה הושלמה בהצלחה 😈",
                "",
                "--- זו הייתה מתיחה בלבד! שום דבר לא נעשה בפועל 😄 ---"
        };

        long delay = 300;
        for (final String line : lines) {
            delay += 550;
            postDelayed(new Runnable() {
                @Override
                public void run() {
                    appendConsoleLine(line);
                }
            }, delay);
        }

        postDelayed(new Runnable() {
            @Override
            public void run() {
                resetButton.setEnabled(true);
            }
        }, delay + 300);
    }

    private void appendConsoleLine(String line) {
        String current = consoleText.getText().toString();
        if (TextUtils.isEmpty(current)) {
            consoleText.setText(line);
        } else {
            consoleText.setText(current + "\n" + line);
        }
        consoleScroll.post(new Runnable() {
            @Override
            public void run() {
                consoleScroll.fullScroll(View.FOCUS_DOWN);
            }
        });
    }

    private void postDelayed(Runnable runnable, long delayMillis) {
        pendingRunnables.add(runnable);
        handler.postDelayed(runnable, delayMillis);
    }

    private void resetPrank() {
        for (Runnable r : pendingRunnables) {
            handler.removeCallbacks(r);
        }
        pendingRunnables.clear();

        if (scanDialog != null) {
            scanDialog.dismiss();
            scanDialog = null;
        }

        consoleText.setText("");
        targetNameInput.setText("");
        startButton.setEnabled(true);
        resetButton.setEnabled(true);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        for (Runnable r : pendingRunnables) {
            handler.removeCallbacks(r);
        }
        pendingRunnables.clear();
        if (scanDialog != null) {
            scanDialog.dismiss();
        }
    }
}
