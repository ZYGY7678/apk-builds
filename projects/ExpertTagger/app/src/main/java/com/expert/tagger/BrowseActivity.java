package com.expert.tagger;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.LinearLayout;

import org.json.JSONArray;
import org.json.JSONObject;

/** גלישה בפורום בתוך האפליקציה, עם הזרקת התוספים המופעלים. */
public class BrowseActivity extends Activity {
    private WebView web;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Plugins.ensureBuiltin(this);
        final Context0 ctx = null;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.addView(barBtn("→", v -> { if (web.canGoBack()) web.goBack(); else finish(); }));
        bar.addView(barBtn("⟳", v -> web.reload()));
        bar.addView(barBtn("🏠", v -> web.loadUrl(Store.BASE + "/")));
        bar.addView(barBtn("תוספים", v -> startActivity(new Intent(this, PluginsActivity.class))));
        bar.addView(barBtn("✕", v -> finish()));
        root.addView(bar, new LinearLayout.LayoutParams(-1, -2));

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        CookieManager.getInstance().setAcceptCookie(true);
        web.setWebViewClient(new WebViewClient() {
            @SuppressWarnings("deprecation")
            @Override public boolean shouldOverrideUrlLoading(WebView v, String url) {
                Uri u = Uri.parse(url);
                String h = u.getHost() == null ? "" : u.getHost();
                if (h.equals("mitmachim.top") || h.endsWith(".mitmachim.top")) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception ignored) {}
                return true;
            }
            @Override public void onPageFinished(WebView v, String url) {
                JSONArray a = Plugins.list(BrowseActivity.this);
                for (int i = 0; i < a.length(); i++) {
                    JSONObject p = a.optJSONObject(i);
                    if (p != null && p.optBoolean("enabled") && Plugins.runsOn(p, url)) v.evaluateJavascript(Plugins.wrap(p), null);
                }
            }
        });
        root.addView(web, new LinearLayout.LayoutParams(-1, 0, 1f));
        setContentView(root);
        web.loadUrl(Store.BASE + "/");

        new Thread(() -> Plugins.updateAll(getApplicationContext(), false)).start();   // עדכון תוספים פעם ביום
    }

    private Button barBtn(String t, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(t);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        b.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        return b;
    }

    @Override protected void onPause() {
        super.onPause();
        CookieManager.getInstance().flush();
    }

    @Override public void onBackPressed() {
        if (web.canGoBack()) web.goBack(); else super.onBackPressed();
    }
}