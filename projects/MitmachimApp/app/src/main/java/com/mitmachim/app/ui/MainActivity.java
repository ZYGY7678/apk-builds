package com.mitmachim.app.ui;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.support.customtabs.CustomTabsIntent;
import android.support.v7.app.AppCompatActivity;
import android.view.KeyEvent;
import android.widget.TextView;

import com.mitmachim.app.R;

public class MainActivity extends AppCompatActivity {

    private static final String BASE_URL = "https://mitmachim.top/";

    private TextView offlineBanner;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        offlineBanner = findViewById(R.id.offlineBanner);

        findViewById(R.id.navHome).setOnClickListener(v -> openInApp(BASE_URL));
        findViewById(R.id.navRecent).setOnClickListener(v -> openInApp(BASE_URL + "recent"));
        findViewById(R.id.navPopular).setOnClickListener(v -> openInApp(BASE_URL + "popular"));
        findViewById(R.id.navSearch).setOnClickListener(v -> openInApp(BASE_URL + "search"));
        findViewById(R.id.navLogin).setOnClickListener(v -> openInApp(BASE_URL + "login"));

        openInApp(BASE_URL);
    }

    /**
     * The device's system WebView component is broken/outdated, so a plain
     * embedded WebView can't render the site. Chrome Custom Tabs uses the
     * same working Chrome rendering engine but shows the page as an overlay
     * on top of this app (no address bar, no tab switcher, colored toolbar,
     * back button returns straight into the app) instead of switching to a
     * separate Chrome app/task.
     */
    private void openInApp(String url) {
        try {
            CustomTabsIntent customTabsIntent = new CustomTabsIntent.Builder()
                    .setShowTitle(true)
                    .build();
            customTabsIntent.launchUrl(this, Uri.parse(url));
        } catch (Exception e) {
            // Fall back to a normal browser intent if no Custom Tabs provider exists.
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            } catch (Exception e2) {
                offlineBanner.setText("לא ניתן לפתוח את מיתמחים: " + e2.getMessage());
                offlineBanner.setVisibility(android.view.View.VISIBLE);
            }
        }
    }

    /**
     * Xiaomi QIN 1+ physical numeric keypad shortcuts for bottom nav.
     */
    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_1: openInApp(BASE_URL); return true;
            case KeyEvent.KEYCODE_2: openInApp(BASE_URL + "recent"); return true;
            case KeyEvent.KEYCODE_3: openInApp(BASE_URL + "popular"); return true;
            case KeyEvent.KEYCODE_4: openInApp(BASE_URL + "search"); return true;
            case KeyEvent.KEYCODE_5: openInApp(BASE_URL + "login"); return true;
            default:
                return super.onKeyDown(keyCode, event);
        }
    }
}
