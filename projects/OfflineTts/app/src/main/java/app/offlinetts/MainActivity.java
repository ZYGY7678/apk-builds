package app.offlinetts;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity implements ReaderEngine.Listener {

    private static final int REQ_OPEN = 1;
    private static final int MAX_BYTES = 300 * 1024;
    private static final int MINT = Color.rgb(0x3E, 0xE0, 0xA0);

    private ReaderEngine engine;
    private EditText input;
    private TextView status;
    private TextView sentenceView;
    private TextView speedView;
    private Button playBtn;
    private Button langBtn;

    private List<String> sentences = new ArrayList<String>();
    private String lastText = "";
    private int resumeIndex = 0;
    private boolean playing = false;
    private boolean engineReady = false;
    private boolean hebrew = true;
    private float speed = 1.0f;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildUi();

        // Stage 1: system speech engine. Stage 2: new NeuralEngine(<your Synthesizer>).
        engine = new SystemTtsEngine(this, localeFor(hebrew));
        engine.setListener(this);
    }

    private Locale localeFor(boolean he) {
        return he ? new Locale("he", "IL") : Locale.US;
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);
        root.setPadding(12, 12, 12, 12);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        input = new EditText(this);
        input.setHint("הדבק או הקלד טקסט, או פתח קובץ");
        input.setHintTextColor(Color.GRAY);
        input.setTextColor(Color.WHITE);
        input.setBackgroundColor(Color.rgb(0x1A, 0x1A, 0x1A));
        input.setGravity(Gravity.TOP | Gravity.START);
        input.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(input);

        status = new TextView(this);
        status.setTextColor(MINT);
        status.setPadding(0, 8, 0, 0);
        status.setText("טוען מנוע דיבור...");
        root.addView(status);

        sentenceView = new TextView(this);
        sentenceView.setTextColor(Color.WHITE);
        sentenceView.setMaxLines(3);
        root.addView(sentenceView);

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        playBtn = makeButton("הקרא", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onPlayClicked();
            }
        });
        row1.addView(playBtn);
        row1.addView(makeButton("מההתחלה", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                restart();
            }
        }));
        row1.addView(makeButton("פתח קובץ", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openFile();
            }
        }));
        root.addView(row1);

        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.setGravity(Gravity.CENTER_VERTICAL);
        row2.addView(makeButton("-", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                changeSpeed(-0.1f);
            }
        }));
        speedView = new TextView(this);
        speedView.setTextColor(Color.WHITE);
        speedView.setGravity(Gravity.CENTER);
        speedView.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row2.addView(speedView);
        row2.addView(makeButton("+", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                changeSpeed(0.1f);
            }
        }));
        root.addView(row2);

        LinearLayout row3 = new LinearLayout(this);
        row3.setOrientation(LinearLayout.HORIZONTAL);
        langBtn = makeButton("שפה: עברית", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleLanguage();
            }
        });
        row3.addView(langBtn);
        row3.addView(makeButton("הגדרות דיבור", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSpeechSettings();
            }
        }));
        root.addView(row3);

        updateSpeedLabel();
        setContentView(root);
    }

    private Button makeButton(String label, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(label);
        b.setOnClickListener(l);
        b.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return b;
    }

    // ---- actions ----

    private void onPlayClicked() {
        if (!engineReady) {
            Toast.makeText(this, "מנוע הדיבור עדיין לא מוכן", Toast.LENGTH_SHORT).show();
            return;
        }
        if (playing) {
            pause();
            return;
        }
        String text = input.getText().toString();
        if (!text.equals(lastText)) {
            lastText = text;
            sentences = SentenceSplitter.split(text);
            resumeIndex = 0;
        }
        if (sentences.isEmpty()) {
            status.setText("אין טקסט להקראה");
            return;
        }
        if (resumeIndex >= sentences.size()) resumeIndex = 0;
        playing = true;
        playBtn.setText("השהה");
        engine.speak(sentences, resumeIndex);
    }

    private void pause() {
        engine.stop();
        playing = false;
        playBtn.setText("הקרא");
    }

    private void restart() {
        if (playing) pause();
        resumeIndex = 0;
        status.setText("מההתחלה");
    }

    private void changeSpeed(float delta) {
        speed = Math.max(0.5f, Math.min(2.0f, speed + delta));
        engine.setSpeed(speed);
        updateSpeedLabel();
    }

    private void updateSpeedLabel() {
        speedView.setText("מהירות: " + String.format(Locale.US, "%.1f", speed) + "x");
    }

    private void toggleLanguage() {
        if (playing) pause();
        hebrew = !hebrew;
        langBtn.setText(hebrew ? "שפה: עברית" : "Language: English");
        engineReady = false;
        engine.setLanguage(localeFor(hebrew));
    }

    private void openSpeechSettings() {
        try {
            startActivity(new Intent("com.android.settings.TTS_SETTINGS"));
        } catch (Exception e) {
            try {
                startActivity(new Intent(Settings.ACTION_SETTINGS));
            } catch (Exception ignored) {
            }
        }
    }

    private void openFile() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("text/plain");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(Intent.createChooser(i, "בחר קובץ טקסט"), REQ_OPEN);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "לא נמצא מנהל קבצים", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_OPEN || resultCode != RESULT_OK
                || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final String text = readText(uri);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (playing) pause();
                            input.setText(text);
                        }
                    });
                } catch (Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            Toast.makeText(MainActivity.this, "קריאת הקובץ נכשלה",
                                    Toast.LENGTH_LONG).show();
                        }
                    });
                }
            }
        }).start();
    }

    private String readText(Uri uri) throws Exception {
        InputStream in = getContentResolver().openInputStream(uri);
        if (in == null) throw new Exception("no stream");
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            int total = 0;
            while (total < MAX_BYTES && (n = in.read(buf)) > 0) {
                bos.write(buf, 0, n);
                total += n;
            }
            byte[] b = bos.toByteArray();
            int len = total >= MAX_BYTES ? Math.max(0, b.length - 3) : b.length;
            String s = new String(b, 0, len, "UTF-8");
            if (s.indexOf('\uFFFD') >= 0) s = new String(b, 0, len, "windows-1255");
            return s;
        } finally {
            in.close();
        }
    }

    // ---- ReaderEngine.Listener (may be called from any thread) ----

    @Override
    public void onReady(final boolean ok, final String message) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                engineReady = ok;
                status.setText(message);
            }
        });
    }

    @Override
    public void onSentenceStart(final int index) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (!playing || index < 0 || index >= sentences.size()) return;
                resumeIndex = index;
                status.setText("משפט " + (index + 1) + " מתוך " + sentences.size());
                sentenceView.setText(sentences.get(index));
            }
        });
    }

    @Override
    public void onFinished() {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (!playing) return;
                playing = false;
                resumeIndex = 0;
                playBtn.setText("הקרא");
                status.setText("הסתיים");
            }
        });
    }

    @Override
    public void onError(final String message) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                playing = false;
                playBtn.setText("הקרא");
                status.setText(message);
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (engine != null) engine.shutdown();
    }
}
