package com.aiask;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;

public class MainActivity extends Activity implements ChatUi.Listener {
    private SharedPreferences sp;
    private ChatUi ui;
    private JSONArray history = new JSONArray();
    private String pageText = "", pageUrl = "", selection = "";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = getSharedPreferences("p", 0);
        ui = new ChatUi(this, false, this);
        setContentView(ui.root);
        if (Build.VERSION.SDK_INT >= 21) {
            getWindow().setStatusBarColor(ChatUi.A1);
            getWindow().setNavigationBarColor(ChatUi.BG);
        }
        ui.root.setAlpha(0f);
        ui.root.animate().alpha(1f).setDuration(350).start();
        handleIntent(getIntent());
        if (key().isEmpty()) askKey();
    }

    @Override protected void onNewIntent(Intent in) {
        super.onNewIntent(in);
        setIntent(in);
        handleIntent(in);
    }

    @Override protected void onResume() {
        super.onResume();
        ui.setBanner(PageService.instance == null);
    }

    private String key() { return sp.getString("key", ""); }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    @Override public void onAction(int id) {
        switch (id) {
            case ChatUi.A_KEY: askKey(); break;
            case ChatUi.A_CLEAR: history = new JSONArray(); ui.clear(); break;
            case ChatUi.A_REFRESH: loadPage(); break;
            case ChatUi.A_ACCESS: startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); break;
        }
    }

    private void handleIntent(Intent in) {
        String a = in == null ? null : in.getAction();
        boolean fresh = false;
        pageUrl = "";
        selection = "";
        if (Intent.ACTION_SEND.equals(a)) {
            String extra = in.getStringExtra(Intent.EXTRA_TEXT);
            pageUrl = extra == null ? "" : extra;
            fresh = true;
        } else if (Build.VERSION.SDK_INT >= 23 && Intent.ACTION_PROCESS_TEXT.equals(a)) {
            CharSequence c = in.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT);
            selection = c == null ? "" : c.toString();
            fresh = true;
        }
        if (fresh) { history = new JSONArray(); ui.clear(); }
        loadPage();
    }

    private void loadPage() {
        pageText = PageService.lastText;
        if (pageText.isEmpty()) {
            ui.setInfo("לא נקרא טקסט. הפעל את שירות הנגישות ופתח דף.");
        } else {
            ui.setInfo("הועתקו " + pageText.length() + " תווים מ-" + PageService.lastPkg
                    + (selection.isEmpty() ? "" : " | נבחר טקסט"));
        }
    }

    private void askKey() {
        final EditText e = new EditText(this);
        e.setText(key());
        e.setSingleLine(true);
        TextView link = new TextView(this);
        link.setText("להשגת מפתח חינם לחץ כאן:\nhttps://aistudio.google.com/apikey");
        link.setTextColor(0xFF93C5FD);
        link.setTextSize(14);
        link.setPadding(dp(8), dp(8), dp(8), dp(8));
        link.setFocusable(true);
        link.setClickable(true);
        link.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW,
                            android.net.Uri.parse("https://aistudio.google.com/apikey")));
                } catch (Exception ex) { /* no browser */ }
            }
        });
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(8), dp(8), dp(8), 0);
        box.addView(link);
        box.addView(e);
        new AlertDialog.Builder(this, AlertDialog.THEME_HOLO_DARK)
                .setTitle("מפתח API של Gemini")
                .setView(box)
                .setPositiveButton("שמור", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        sp.edit().putString("key", e.getText().toString().trim()).apply();
                    }
                })
                .setNegativeButton("ביטול", null)
                .show();
    }

    private JSONObject turn(String role, String text) {
        try {
            return new JSONObject().put("role", role).put("parts",
                    new JSONArray().put(new JSONObject().put("text", text)));
        } catch (Exception e) { return new JSONObject(); }
    }

    @Override public void onSend(final String text) {
        if (key().isEmpty()) {
            ui.finish("אין מפתח API. לחץ על \"מפתח\" בראש המסך.", true);
            askKey();
            return;
        }
        history.put(turn("user", text));
        final String sys = "אתה עוזר שעונה למשתמש על סמך תוכן הדף שהוא צופה בו. ענה בשפה שבה המשתמש כותב (ברירת מחדל: עברית), בקצרה וישירות.\n"
                + (pageUrl.isEmpty() ? "" : "כתובת הדף: " + pageUrl + "\n")
                + (selection.isEmpty() ? "" : "הטקסט שהמשתמש סימן בדף: " + selection + "\n")
                + "\n===== תוכן הדף =====\n" + pageText;
        final JSONArray h = history;
        final int g = ui.gen();
        new Thread(new Runnable() {
            public void run() {
                String r = null, err = null;
                try { r = Gemini.ask(key(), sys, h); } catch (Exception e) { err = e.getMessage(); }
                final String fr = r, fe = err;
                runOnUiThread(new Runnable() {
                    public void run() {
                        if (g != ui.gen()) return;
                        if (fr != null) {
                            history.put(turn("model", fr));
                            ui.finish(fr, false);
                        } else {
                            history.remove(history.length() - 1);
                            ui.finish("שגיאה: " + fe, true);
                        }
                    }
                });
            }
        }).start();
    }
}