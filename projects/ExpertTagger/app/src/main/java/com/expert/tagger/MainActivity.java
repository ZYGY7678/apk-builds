package com.expert.tagger;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends Activity {
    private TextView status;
    private WebView web;
    private Button loginBtn;
    private LinearLayout panel;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        int p = dp(14);
        root.setPadding(p, p, p, p);

        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        ScrollView sv = new ScrollView(this);
        sv.addView(panel);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));

        status = new TextView(this);
        status.setTextSize(16);
        status.setTextDirection(View.TEXT_DIRECTION_RTL);
        panel.addView(status);

        loginBtn = btn("התחברות לפורום (פעם אחת)", v -> toggleWeb());
        panel.addView(loginBtn);
        panel.addView(btn("🔄 רענן עכשיו", v -> refresh(true)));
        panel.addView(btn("הפעל שירות נגישות", v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))));

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        CookieManager.getInstance().setAcceptCookie(true);
        web.setWebViewClient(new WebViewClient());
        web.setVisibility(View.GONE);
        root.addView(web, new LinearLayout.LayoutParams(-1, 0, 3f));
        web.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 0f));

        setContentView(root);
    }

    private Button btn(String t, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(t);
        b.setOnClickListener(l);
        return b;
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private void toggleWeb() {
        if (web.getVisibility() == View.GONE) {
            web.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 3f));
            web.setVisibility(View.VISIBLE);
            if (web.getUrl() == null) web.loadUrl(Store.BASE + "/login");
            loginBtn.setText("סיימתי להתחבר – סגור ורענן");
        } else {
            web.setVisibility(View.GONE);
            web.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 0f));
            CookieManager.getInstance().flush();
            loginBtn.setText("התחברות לפורום (פעם אחת)");
            refresh(true);
        }
    }

    @Override public void onBackPressed() {
        if (web.getVisibility() == View.VISIBLE) toggleWeb(); else super.onBackPressed();
    }

    private void refresh(boolean force) {
        status.setText("מרענן… (עד כדקה)");
        Fetcher.run(this, force, (ok, msg) -> {
            updateStatus();
            if (!ok) status.append("\n\n⚠ " + msg);
        });
    }

    @Override protected void onResume() {
        super.onResume();
        updateStatus();
        if (Store.stale(this)) refresh(false);
    }

    private boolean serviceOn() {
        String en = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        return en != null && en.contains(getPackageName() + "/");
    }

    private void updateStatus() {
        StringBuilder sb = new StringBuilder();
        sb.append("שירות נגישות: ").append(serviceOn() ? "פעיל ✓" : "כבוי ✗ (לחץ 'הפעל שירות נגישות')").append("\n\n");
        JSONObject c = Store.get(this);
        if (c == null) {
            sb.append("אין נתונים עדיין. התחבר לפורום ולחץ 'סיימתי להתחבר'.");
        } else {
            try {
                JSONObject by = c.getJSONObject("byCid");
                Set<String> all = new HashSet<>();
                Iterator<String> it = by.keys();
                int cats = 0;
                while (it.hasNext()) {
                    JSONArray ex = by.getJSONObject(it.next()).getJSONArray("experts");
                    if (ex.length() > 0) cats++;
                    for (int i = 0; i < ex.length(); i++) all.add(ex.getString(i));
                }
                sb.append("עודכן: ").append(new SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
                    .format(new java.util.Date(c.optLong("t")))).append("\n");
                sb.append(cats).append(" קטגוריות · ").append(all.size()).append(" מומחים");
                JSONArray un = c.optJSONArray("unmatched");
                if (un != null && un.length() > 0) sb.append("\n\nלא הותאמו לקטגוריה: ").append(un.join(", ").replace("\"", ""));
            } catch (Exception e) {
                sb.append("שגיאה בקריאת הנתונים");
            }
        }
        status.setText(sb.toString());
        status.setTextColor(Color.BLACK);
        status.setGravity(Gravity.START);
    }
}