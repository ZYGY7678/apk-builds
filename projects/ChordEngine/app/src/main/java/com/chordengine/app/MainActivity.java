package com.chordengine.app;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.chordengine.ChordEngine;
import com.chordengine.ChordSegment;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int REQ_PICK = 1;

    private TextView status, result;
    private ProgressBar bar;
    private RadioButton rbFast;
    private CheckBox cbSimple;
    private Button pick, copy, share;
    private List<ChordSegment> last;
    private volatile boolean busy;
    private String lastText = "";

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(16), dp(16), dp(16));

        TextView title = new TextView(this);
        title.setText("מזהה אקורדים");
        title.setTextSize(24);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText("בחר קובץ שמע (m4a, mp3, wav...). הזיהוי נעשה במכשיר, בלי אינטרנט.");
        root.addView(sub);

        RadioGroup rg = new RadioGroup(this);
        rbFast = new RadioButton(this);
        rbFast.setText("מהיר (ChordNet 2E1D, מומלץ)");
        RadioButton rbBtc = new RadioButton(this);
        rbBtc.setText("BTC (קצת כבד יותר)");
        rg.addView(rbFast);
        rg.addView(rbBtc);
        rbFast.setChecked(true);
        root.addView(rg);

        cbSimple = new CheckBox(this);
        cbSimple.setText("אקורדים פשוטים (מז'ור / מינור בלבד)");
        cbSimple.setOnClickListener(v -> render());
        root.addView(cbSimple);

        pick = new Button(this);
        pick.setText("בחר שיר");
        pick.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("audio/*");
            startActivityForResult(i, REQ_PICK);
        });
        root.addView(pick);

        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setVisibility(View.GONE);
        root.addView(bar);

        status = new TextView(this);
        status.setPadding(0, dp(8), 0, dp(8));
        root.addView(status);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        copy = new Button(this);
        copy.setText("העתק");
        copy.setEnabled(false);
        copy.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("chords", lastText));
            Toast.makeText(this, "הועתק", Toast.LENGTH_SHORT).show();
        });
        share = new Button(this);
        share.setText("שתף");
        share.setEnabled(false);
        share.setOnClickListener(v -> {
            Intent s = new Intent(Intent.ACTION_SEND);
            s.setType("text/plain");
            s.putExtra(Intent.EXTRA_TEXT, lastText);
            startActivity(Intent.createChooser(s, "שתף אקורדים"));
        });
        row.addView(copy);
        row.addView(share);
        row.setGravity(Gravity.START);
        root.addView(row);

        result = new TextView(this);
        result.setTypeface(Typeface.MONOSPACE);
        result.setTextSize(16);
        result.setTextIsSelectable(true);
        result.setTextDirection(View.TEXT_DIRECTION_LTR);
        ScrollView sv = new ScrollView(this);
        sv.addView(result);
        root.addView(sv, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);

        Intent in = getIntent();
        if (b == null && in != null && Intent.ACTION_SEND.equals(in.getAction())) {
            @SuppressWarnings("deprecation")
            Uri u = in.getParcelableExtra(Intent.EXTRA_STREAM);
            if (u != null) start(u);
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_PICK && res == RESULT_OK && data != null && data.getData() != null) start(data.getData());
    }

    private void start(final Uri uri) {
        if (busy) return;
        busy = true;
        final ChordEngine.Model model = rbFast.isChecked() ? ChordEngine.Model.CHORDNET_2E1D : ChordEngine.Model.BTC;
        pick.setEnabled(false);
        copy.setEnabled(false);
        share.setEnabled(false);
        result.setText("");
        bar.setVisibility(View.VISIBLE);
        bar.setIndeterminate(true);
        status.setText("מפענח שמע...");
        new Thread(() -> {
            try (ChordEngine engine = new ChordEngine(this, model)) {
                final List<ChordSegment> segs = engine.analyzeFile(this, uri, p -> runOnUiThread(() -> {
                    bar.setIndeterminate(false);
                    bar.setProgress((int) (p * 100));
                    status.setText("מזהה אקורדים... " + (int) (p * 100) + "%");
                }));
                runOnUiThread(() -> {
                    last = segs;
                    status.setText("סיימתי: " + segs.size() + " קטעים");
                    render();
                });
            } catch (Throwable t) {
                final String msg = String.valueOf(t);
                runOnUiThread(() -> status.setText("שגיאה: " + msg));
            } finally {
                runOnUiThread(() -> {
                    busy = false;
                    pick.setEnabled(true);
                    bar.setVisibility(View.GONE);
                });
            }
        }).start();
    }

    private void render() {
        if (last == null) return;
        boolean simple = cbSimple.isChecked();
        List<String> names = new ArrayList<>();
        List<Double> times = new ArrayList<>();
        for (ChordSegment s : last) {
            if (s.label.equals("N") || s.label.equals("X")) continue;
            String n = simple ? s.simple() : s.display();
            if (!names.isEmpty() && names.get(names.size() - 1).equals(n)) continue;
            names.add(n);
            times.add(s.startSec);
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < names.size(); i++) {
            int t = (int) Math.round(times.get(i));
            sb.append(String.format(Locale.US, "%d:%02d  %s%n", t / 60, t % 60, names.get(i)));
        }
        sb.append("\nרצף:\n");
        for (int i = 0; i < names.size(); i++) {
            sb.append(names.get(i)).append(i % 8 == 7 ? "\n" : "  ");
        }
        lastText = sb.toString();
        result.setText(lastText);
        copy.setEnabled(!names.isEmpty());
        share.setEnabled(!names.isEmpty());
    }
}