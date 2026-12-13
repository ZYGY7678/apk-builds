package com.haya.prankbt;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Random;

/**
 * אפליקציית מתיחה בלבד.
 *
 * האפליקציה איננה ניגשת בפועל לבלוטוס, איננה סורקת התקנים אמיתיים,
 * ואיננה מבצעת שום פעולה אמיתית על שום מכשיר - לא של המשתמש ולא של אף אחד אחר.
 * כל מה שקורה כאן הוא הצגת טקסטים, אנימציות ומספרים מדומים על המסך, לצורך
 * צחוק בלבד. אין כאן קוד בלוטוס אמיתי, אין הרשאות מיוחדות, ואין השפעה על
 * שום נתון אמיתי במכשיר.
 */
public class MainActivity extends Activity {

    // ---------- מסכים ----------
    private LinearLayout idleScreen, sequenceScreen, selectScreen, injectingScreen, doneScreen;

    // ---------- רצף פתיחה ----------
    private TextView matrixText, percentText, statusText;
    private Button startButton;

    // ---------- בחירת "וירוס" ----------
    private CheckBox virus1, virus2, virus3, virus4, virus5;
    private TextView multiWarning;
    private Button confirmVirusButton;
    private CheckBox lastChecked = null;
    private String selectedVirusName = "";

    // ---------- מסך חדרה ----------
    private TextView injectTopText, injectMatrixText, injectPercentText, injectSecondsText;

    // ---------- מסך סיום ----------
    private TextView doneText;
    private Button resetButton;

    private final Handler handler = new Handler();
    private final Random random = new Random();

    private static final String MATRIX_CHARS =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789$#@%&*";

    // רצף ההודעות המדומות (בעברית) - כל אחת מוצגת אחרי הבזק "מטריקס"
    private String[] script = new String[]{
            "מחפש התקני בלוטוס בסביבה...",
            "נמצא התקן: \"הטלפון של הקורבן\"",
            "מתחבר להתקן...",
            "החיבור אושר בהצלחה!",
            "עוקף אבטחה...",              // <- כאן ירוצו האחוזים
            "משתלט על מסך המכשיר...",
            "חוסם את הטלפון מרחוק..."
    };
    private static final int SECURITY_BYPASS_INDEX = 4;

    private int step = 0;
    private static final int STEP_DELAY_MS = 1300;
    private static final int MATRIX_FLICKER_MS = 450;
    private static final int MATRIX_UPDATE_MS = 60;

    private int bypassPercent = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        idleScreen = (LinearLayout) findViewById(R.id.idleScreen);
        sequenceScreen = (LinearLayout) findViewById(R.id.sequenceScreen);
        selectScreen = (LinearLayout) findViewById(R.id.selectScreen);
        injectingScreen = (LinearLayout) findViewById(R.id.injectingScreen);
        doneScreen = (LinearLayout) findViewById(R.id.doneScreen);

        matrixText = (TextView) findViewById(R.id.matrixText);
        percentText = (TextView) findViewById(R.id.percentText);
        statusText = (TextView) findViewById(R.id.statusText);
        startButton = (Button) findViewById(R.id.startButton);

        virus1 = (CheckBox) findViewById(R.id.virus1);
        virus2 = (CheckBox) findViewById(R.id.virus2);
        virus3 = (CheckBox) findViewById(R.id.virus3);
        virus4 = (CheckBox) findViewById(R.id.virus4);
        virus5 = (CheckBox) findViewById(R.id.virus5);
        multiWarning = (TextView) findViewById(R.id.multiWarning);
        confirmVirusButton = (Button) findViewById(R.id.confirmVirusButton);

        injectTopText = (TextView) findViewById(R.id.injectTopText);
        injectMatrixText = (TextView) findViewById(R.id.injectMatrixText);
        injectPercentText = (TextView) findViewById(R.id.injectPercentText);
        injectSecondsText = (TextView) findViewById(R.id.injectSecondsText);

        doneText = (TextView) findViewById(R.id.doneText);
        resetButton = (Button) findViewById(R.id.resetButton);

        startButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                beginSequence();
            }
        });

        setupVirusCheckbox(virus1, "השבתת קליטה (SIGNAL-VOID)");
        setupVirusCheckbox(virus2, "השמדת נתונים (DATA-PURGE)");
        setupVirusCheckbox(virus3, "נעילת מכשיר בלתי הפיכה (IRON-LOCK)");
        setupVirusCheckbox(virus4, "האטה כרונית ב-50% (SLOWTROJAN)");
        setupVirusCheckbox(virus5, "התחממות יתר בסוללה (PYROCORE)");

        confirmVirusButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onConfirmVirus();
            }
        });

        resetButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                resetAll();
            }
        });
    }

    // מוודא שרק "וירוס" אחד נבחר בכל רגע נתון - זו רק מתיחה ויזואלית
    private void setupVirusCheckbox(final CheckBox box, final String displayName) {
        box.setOnCheckedChangeListener(new CheckBox.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(android.widget.CompoundButton buttonView, boolean isChecked) {
                if (isChecked) {
                    if (lastChecked != null && lastChecked != box) {
                        // כבר יש בחירה קודמת - מבטלים את הבחירה החדשה ומציגים הודעה
                        box.setOnCheckedChangeListener(null);
                        box.setChecked(false);
                        setupVirusCheckbox(box, displayName);
                        multiWarning.setText("לא ניתן לבצע שתי פעולות בו-זמנית (לצורך המקצועיות של המערכת)");
                        return;
                    }
                    lastChecked = box;
                    selectedVirusName = displayName;
                    multiWarning.setText("");
                } else {
                    if (lastChecked == box) {
                        lastChecked = null;
                        selectedVirusName = "";
                    }
                }
            }
        });
    }

    private void showScreen(LinearLayout screen) {
        idleScreen.setVisibility(View.GONE);
        sequenceScreen.setVisibility(View.GONE);
        selectScreen.setVisibility(View.GONE);
        injectingScreen.setVisibility(View.GONE);
        doneScreen.setVisibility(View.GONE);
        screen.setVisibility(View.VISIBLE);
    }

    // ================= שלב 1: רצף פריצה עם אפקט מטריקס =================

    private void beginSequence() {
        step = 0;
        showScreen(sequenceScreen);
        percentText.setText("");
        statusText.setText("");
        runMatrixFlickerThenStep();
    }

    private void runMatrixFlickerThenStep() {
        if (step >= script.length) {
            handler.removeCallbacksAndMessages(null);
            goToVirusSelection();
            return;
        }
        final long flickerStart = System.currentTimeMillis();
        Runnable flicker = new Runnable() {
            @Override
            public void run() {
                if (System.currentTimeMillis() - flickerStart < MATRIX_FLICKER_MS) {
                    matrixText.setText(randomMatrixLine());
                    handler.postDelayed(this, MATRIX_UPDATE_MS);
                } else {
                    matrixText.setText("");
                    showStep();
                }
            }
        };
        handler.post(flicker);
    }

    private void showStep() {
        statusText.setText(script[step]);
        statusText.setTextColor(step >= 5 ? Color.RED : Color.parseColor("#00FF00"));

        if (step == SECURITY_BYPASS_INDEX) {
            runBypassPercent();
        } else {
            percentText.setText("");
            step++;
            handler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    runMatrixFlickerThenStep();
                }
            }, STEP_DELAY_MS);
        }
    }

    // אחוזים עולים במהלך שלב "עוקף אבטחה"
    private void runBypassPercent() {
        bypassPercent = 0;
        Runnable tick = new Runnable() {
            @Override
            public void run() {
                bypassPercent += 4 + random.nextInt(6);
                if (bypassPercent >= 100) {
                    bypassPercent = 100;
                    percentText.setText(bypassPercent + "%");
                    step++;
                    handler.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            runMatrixFlickerThenStep();
                        }
                    }, 500);
                } else {
                    percentText.setText(bypassPercent + "%");
                    handler.postDelayed(this, 150);
                }
            }
        };
        handler.post(tick);
    }

    private String randomMatrixLine() {
        StringBuilder line1 = new StringBuilder();
        StringBuilder line2 = new StringBuilder();
        for (int i = 0; i < 16; i++) {
            line1.append(MATRIX_CHARS.charAt(random.nextInt(MATRIX_CHARS.length())));
            line2.append(MATRIX_CHARS.charAt(random.nextInt(MATRIX_CHARS.length())));
        }
        return line1 + "\n" + line2;
    }

    // ================= שלב 2: בחירת "וירוס" =================

    private void goToVirusSelection() {
        virus1.setChecked(false);
        virus2.setChecked(false);
        virus3.setChecked(false);
        virus4.setChecked(false);
        virus5.setChecked(false);
        lastChecked = null;
        selectedVirusName = "";
        multiWarning.setText("");
        showScreen(selectScreen);
    }

    private void onConfirmVirus() {
        if (selectedVirusName.isEmpty()) {
            multiWarning.setText("יש לבחור אפשרות אחת לפני שממשיכים");
            return;
        }
        beginInjecting();
    }

    // ================= שלב 3: מסך חדרה מפוצל =================

    private static final int INJECT_SECONDS_TOTAL = 12;
    private int injectSecondsLeft;

    private void beginInjecting() {
        injectTopText.setText("מחדיר וירוסים: " + selectedVirusName);
        injectSecondsLeft = INJECT_SECONDS_TOTAL;
        injectPercentText.setText("0%");
        injectSecondsText.setText(injectSecondsLeft + " שניות לנזק בלתי הפיך");
        showScreen(injectingScreen);
        runInjectMatrix();
        runInjectCountdown();
    }

    // אפקט מטריקס + גולגולות בצד שמאל
    private void runInjectMatrix() {
        Runnable r = new Runnable() {
            @Override
            public void run() {
                if (injectingScreen.getVisibility() != View.VISIBLE) return;
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < 10; i++) {
                    for (int j = 0; j < 8; j++) {
                        if (random.nextInt(6) == 0) {
                            sb.append("☠");
                        } else {
                            sb.append(MATRIX_CHARS.charAt(random.nextInt(MATRIX_CHARS.length())));
                        }
                    }
                    sb.append("\n");
                }
                injectMatrixText.setText(sb.toString());
                handler.postDelayed(this, 90);
            }
        };
        handler.post(r);
    }

    // טיימר/אחוזים בצד ימין
    private void runInjectCountdown() {
        final long startTime = System.currentTimeMillis();
        Runnable r = new Runnable() {
            @Override
            public void run() {
                long elapsedMs = System.currentTimeMillis() - startTime;
                int totalMs = INJECT_SECONDS_TOTAL * 1000;
                int percent = (int) Math.min(100, (elapsedMs * 100) / totalMs);
                injectPercentText.setText(percent + "%");

                int secondsLeft = INJECT_SECONDS_TOTAL - (int) (elapsedMs / 1000);
                if (secondsLeft < 0) secondsLeft = 0;
                injectSecondsText.setText(secondsLeft + " שניות לנזק בלתי הפיך");

                if (percent >= 100) {
                    finishInjecting();
                } else {
                    handler.postDelayed(this, 200);
                }
            }
        };
        handler.post(r);
    }

    private void finishInjecting() {
        handler.removeCallbacksAndMessages(null);
        showReveal();
    }

    // ================= שלב 4: חשיפה =================

    private void showReveal() {
        showScreen(doneScreen);
        doneText.setText(
                "זו הייתה מתיחה בלבד! 😂\n\n" +
                "לא בוצעה שום פעולה אמיתית.\n" +
                "לא הותקן וירוס, לא נמחקו נתונים,\n" +
                "והטלפון שלך בטוח ותקין לגמרי."
        );
    }

    private void resetAll() {
        handler.removeCallbacksAndMessages(null);
        step = 0;
        bypassPercent = 0;
        showScreen(idleScreen);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
    }
}