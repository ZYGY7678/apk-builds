package com.expert.tagger;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

/** ניהול תוספים: הוספה מקישור או מקוד מודבק, הפעלה/כיבוי, מחיקה ועדכון. */
public class PluginsActivity extends Activity {
    private LinearLayout list;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Plugins.ensureBuiltin(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        int p = (int) (12 * getResources().getDisplayMetrics().density);
        root.setPadding(p, p, p, p);

        TextView t = new TextView(this);
        t.setText("תוספים (userscripts)");
        t.setTextSize(20);
        root.addView(t);
        root.addView(btn("➕ הוסף מקישור", v -> askUrl()));
        root.addView(btn("📋 הדבק קוד", v -> askCode()));
        root.addView(btn("⟳ בדוק עדכונים", v -> update()));

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        ScrollView sv = new ScrollView(this);
        sv.addView(list);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));
        setContentView(root);
    }

    @Override protected void onResume() { super.onResume(); render(); }

    private Button btn(String s, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setOnClickListener(l);
        return b;
    }

    private void render() {
        list.removeAllViews();
        JSONArray a = Plugins.list(this);
        for (int i = 0; i < a.length(); i++) {
            final JSONObject pl = a.optJSONObject(i);
            if (pl == null) continue;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            Switch sw = new Switch(this);
            String v = pl.optString("version");
            sw.setText(pl.optString("name") + (v.isEmpty() ? "" : "  v" + v));
            sw.setChecked(pl.optBoolean("enabled"));
            final String id = pl.optString("id");
            sw.setOnCheckedChangeListener((x, on) -> Plugins.setEnabled(this, id, on));
            row.addView(sw, new LinearLayout.LayoutParams(0, -2, 1f));
            if (!pl.optBoolean("builtin")) {
                Button del = new Button(this);
                del.setText("🗑");
                del.setOnClickListener(x -> new AlertDialog.Builder(this)
                    .setMessage("למחוק את \"" + pl.optString("name") + "\"?")
                    .setPositiveButton("מחק", (d, w) -> { Plugins.remove(this, id); render(); })
                    .setNegativeButton("ביטול", null).show());
                row.addView(del);
            }
            list.addView(row);
        }
    }

    private void askUrl() {
        final EditText e = new EditText(this);
        e.setHint("https://.../script.user.js");
        e.setInputType(InputType.TYPE_TEXT_VARIATION_URI);
        new AlertDialog.Builder(this).setTitle("קישור לתוסף (.user.js)").setView(e)
            .setPositiveButton("הוסף", (d, w) -> {
                final String u = e.getText().toString().trim();
                new Thread(() -> {
                    try {
                        String code = Net.get(u);
                        String name = Plugins.add(getApplicationContext(), code, u);
                        ui("נוסף: " + name);
                    } catch (Exception ex) {
                        ui("נכשל: " + ex.getMessage());
                    }
                }).start();
            }).setNegativeButton("ביטול", null).show();
    }

    private void askCode() {
        final EditText e = new EditText(this);
        e.setHint("הדבק כאן את קוד הסקריפט");
        e.setMinLines(6);
        e.setGravity(android.view.Gravity.TOP);
        new AlertDialog.Builder(this).setTitle("הדבקת קוד").setView(e)
            .setPositiveButton("הוסף", (d, w) -> {
                try {
                    Toast.makeText(this, "נוסף: " + Plugins.add(this, e.getText().toString(), ""), Toast.LENGTH_SHORT).show();
                    render();
                } catch (Exception ex) {
                    Toast.makeText(this, "נכשל: " + ex.getMessage(), Toast.LENGTH_LONG).show();
                }
            }).setNegativeButton("ביטול", null).show();
    }

    private void update() {
        Toast.makeText(this, "בודק עדכונים…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            int n = Plugins.updateAll(getApplicationContext(), true);
            ui(n == 0 ? "הכל מעודכן" : "עודכנו " + n + " תוספים");
        }).start();
    }

    private void ui(final String msg) {
        runOnUiThread(() -> { Toast.makeText(this, msg, Toast.LENGTH_LONG).show(); render(); });
    }
}