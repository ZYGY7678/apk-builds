package com.simple.contacts;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Locale;

/** מסך הגדרות: עיצוב ההצג, מסך השיחה, צלילים ורשימת אנשי הקשר. */
public class SettingsActivity extends Activity {

    private LinearLayout box;
    private TextView preview;
    private final ArrayList<Runnable> refreshers = new ArrayList<Runnable>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout root = Ui.vertical(this);
        root.addView(Ui.header(this, getString(R.string.settings_title)));

        ScrollView scroll = new ScrollView(this);
        box = Ui.vertical(this);
        int pad = Ui.dp(this, 12);
        box.setPadding(pad, 0, pad, pad * 2);
        scroll.addView(box);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        build();
        refresh();
    }

    private void build() {
        // ----- תצוגה מקדימה של ההצג -----
        box.addView(Ui.section(this, "הצג (הספרות בזמן שיחה)"));
        LinearLayout stage = Ui.vertical(this);
        stage.setBackgroundColor(0xFF0F2A44);
        stage.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        preview = new TextView(this);
        preview.setText("052-1234567");
        preview.setTextDirection(View.TEXT_DIRECTION_LTR);
        preview.setMinHeight(Ui.dp(this, 56));
        stage.addView(preview, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        box.addView(stage);

        choice("גודל ספרות", Prefs.DISPLAY_SIZE, new String[] { "22", "26", "30", "34", "40", "46", "54", "64" },
                new int[] { 22, 26, 30, 34, 40, 46, 54, 64 });
        choice("גופן", Prefs.DISPLAY_FONT, Prefs.FONT_NAMES, new int[] { 0, 1, 2, 3, 4 });
        toggle("טקסט מודגש", Prefs.DISPLAY_BOLD);
        color("צבע ספרות", Prefs.DISPLAY_COLOR, Prefs.COLOR_NAMES, Prefs.COLOR_VALUES);
        color("צבע רקע ההצג", Prefs.DISPLAY_BG, Prefs.BG_NAMES, Prefs.BG_VALUES);
        choice("עיגול פינות", Prefs.DISPLAY_RADIUS, new String[] { "ישר", "קל", "בינוני", "עגול מאוד" },
                new int[] { 0, 8, 16, 30 });
        toggle("מסגרת בצבע הנושא", Prefs.DISPLAY_BORDER);
        choice("יישור", Prefs.DISPLAY_ALIGN, Prefs.ALIGN_NAMES, new int[] { 0, 1, 2 });
        toggle("הצג טקסט רמז כשהצג ריק", Prefs.DISPLAY_HINT);

        // ----- מסך שיחה -----
        box.addView(Ui.section(this, "מסך שיחה"));
        String[] themeNames = new String[Prefs.THEMES.length];
        int[] themeVals = new int[Prefs.THEMES.length];
        for (int i = 0; i < themeNames.length; i++) { themeNames[i] = Prefs.THEMES[i].name; themeVals[i] = i; }
        choice("ערכת נושא", Prefs.THEME, themeNames, themeVals);
        choice("צורת תמונה", Prefs.AVATAR_SHAPE, new String[] { "עיגול", "ריבוע מעוגל" }, new int[] { 0, 1 });
        choice("גודל תמונה", Prefs.AVATAR_SIZE, new String[] { "קטן", "בינוני", "גדול", "ענק" },
                new int[] { 80, 110, 140, 170 });
        choice("גודל שם", Prefs.NAME_SIZE, new String[] { "22", "26", "28", "32", "36" },
                new int[] { 22, 26, 28, 32, 36 });
        choice("גודל כפתורים", Prefs.BTN_SIZE, new String[] { "קטן", "בינוני", "גדול" }, new int[] { 0, 1, 2 });
        toggle("אנימציית גלים סביב התמונה", Prefs.RINGS);
        toggle("עיגולי רקע דקורטיביים", Prefs.DECOR);
        toggle("הצגת מספר הטלפון", Prefs.SHOW_NUMBER);
        toggle("שעון שיחה גדול", Prefs.BIG_TIMER);
        toggle("מסך דלוק בזמן שיחה", Prefs.KEEP_ON);

        TextView p1 = Ui.button(this, "תצוגה מקדימה: שיחה נכנסת", R.drawable.btn_green, 0xFFFFFFFF);
        TextView p2 = Ui.button(this, "תצוגה מקדימה: בשיחה", R.drawable.btn_neutral, 0xFF1B2733);
        p1.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { preview(true); }
        });
        p2.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { preview(false); }
        });
        box.addView(p1, Ui.margins(Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT), 0, Ui.dp(this, 10), 0, 0));
        box.addView(p2, Ui.margins(Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT), 0, Ui.dp(this, 8), 0, 0));

        // ----- צלילים -----
        box.addView(Ui.section(this, "מקשים וצלילים"));
        toggle("צליל בלחיצה על ספרה", Prefs.KEY_TONE);
        toggle("שליחת ספרות לשיחה (DTMF)", Prefs.SEND_DTMF);

        // ----- רשימות -----
        box.addView(Ui.section(this, "רשימת אנשי קשר"));
        choice("גודל גופן ברשימה", Prefs.LIST_SIZE, new String[] { "18", "20", "22", "26", "30" },
                new int[] { 18, 20, 22, 26, 30 });

        // ----- כללי -----
        box.addView(Ui.section(this, "כללי"));
        TextView reset = Ui.button(this, "איפוס כל ההגדרות", R.drawable.btn_danger, 0xFFFFFFFF);
        reset.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(SettingsActivity.this)
                        .setMessage(R.string.reset_confirm)
                        .setPositiveButton(R.string.yes, new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int w) {
                                Prefs.reset(SettingsActivity.this);
                                refresh();
                            }
                        })
                        .setNegativeButton(R.string.no, null)
                        .show();
            }
        });
        box.addView(reset);
    }

    private void addRow(View row) {
        box.addView(row, Ui.margins(Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
                0, Ui.dp(this, 8), 0, 0));
    }

    private void choice(String title, final String key, final String[] labels, final int[] values) {
        final TextView[] v = new TextView[1];
        View row = Ui.settingRow(this, title, v);
        final TextView value = v[0];
        refreshers.add(new Runnable() {
            @Override public void run() {
                int cur = Prefs.get(SettingsActivity.this, key);
                String s = String.valueOf(cur);
                for (int i = 0; i < values.length; i++) if (values[i] == cur) s = labels[i];
                value.setText(s);
            }
        });
        final String t = title;
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                int cur = Prefs.get(SettingsActivity.this, key);
                int sel = -1;
                for (int i = 0; i < values.length; i++) if (values[i] == cur) sel = i;
                new AlertDialog.Builder(SettingsActivity.this)
                        .setTitle(t)
                        .setSingleChoiceItems(labels, sel, new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) {
                                Prefs.set(SettingsActivity.this, key, values[which]);
                                d.dismiss();
                                refresh();
                            }
                        })
                        .show();
            }
        });
        addRow(row);
    }

    private void toggle(String title, final String key) {
        final TextView[] v = new TextView[1];
        View row = Ui.settingRow(this, title, v);
        final TextView value = v[0];
        refreshers.add(new Runnable() {
            @Override public void run() {
                value.setText(Prefs.on(SettingsActivity.this, key) ? "פעיל" : "כבוי");
            }
        });
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                Prefs.set(SettingsActivity.this, key, Prefs.on(SettingsActivity.this, key) ? 0 : 1);
                refresh();
            }
        });
        addRow(row);
    }

    private void color(String title, final String key, final String[] names, final int[] vals) {
        final TextView[] v = new TextView[1];
        View row = Ui.settingRow(this, title, v);
        final TextView value = v[0];
        refreshers.add(new Runnable() {
            @Override public void run() {
                int cur = Prefs.get(SettingsActivity.this, key);
                String s = String.format(Locale.US, "#%08X", cur);
                for (int i = 0; i < vals.length; i++) if (vals[i] == cur) s = names[i];
                value.setText(s);
            }
        });
        final String t = title;
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                final String[] all = new String[names.length + 1];
                System.arraycopy(names, 0, all, 0, names.length);
                all[names.length] = "מותאם אישית (קוד HEX)…";
                new AlertDialog.Builder(SettingsActivity.this)
                        .setTitle(t)
                        .setItems(all, new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) {
                                if (which < vals.length) {
                                    Prefs.set(SettingsActivity.this, key, vals[which]);
                                    refresh();
                                } else {
                                    askHex(key);
                                }
                            }
                        })
                        .show();
            }
        });
        addRow(row);
    }

    private void askHex(final String key) {
        final EditText e = new EditText(this);
        e.setHint("RRGGBB או AARRGGBB");
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setTextDirection(View.TEXT_DIRECTION_LTR);
        new AlertDialog.Builder(this)
                .setTitle("צבע מותאם אישית")
                .setView(e)
                .setPositiveButton(R.string.save, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        String s = e.getText().toString().trim();
                        if (s.startsWith("#")) s = s.substring(1);
                        try {
                            if (s.length() == 6) s = "FF" + s;
                            if (s.length() != 8) throw new NumberFormatException();
                            int c = (int) Long.parseLong(s, 16);
                            Prefs.set(SettingsActivity.this, key, c);
                            refresh();
                        } catch (NumberFormatException ex) {
                            Toast.makeText(SettingsActivity.this, R.string.bad_color, Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void preview(boolean ringing) {
        Intent i = new Intent(this, InCallActivity.class);
        i.putExtra(InCallActivity.EXTRA_PREVIEW, true);
        i.putExtra(InCallActivity.EXTRA_RINGING, ringing);
        i.putExtra(InCallActivity.EXTRA_NUMBER, "0501234567");
        startActivity(i);
    }

    private void refresh() {
        for (Runnable r : refreshers) r.run();
        Prefs.styleDisplay(this, preview);
        preview.setTextSize(Prefs.get(this, Prefs.DISPLAY_SIZE));
    }
}