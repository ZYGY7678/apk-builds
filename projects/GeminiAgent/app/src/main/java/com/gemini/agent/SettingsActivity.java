package com.gemini.agent;

import android.app.Activity;
import android.app.NotificationManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class SettingsActivity extends Activity {

    private final EditText[] keyFields = new EditText[KeyPool.COUNT];
    private EditText modelField;
    private TextView stAcc, stOvl, stBat, stNot;
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ChatStore.init(this);
        getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        getWindow().setStatusBarColor(UI.SURFACE);
        getWindow().setNavigationBarColor(UI.BG);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(UI.BG);

        // top bar
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(UI.SURFACE);
        bar.setPadding(dp(10), dp(10), dp(16), dp(10));
        TextView back = UI.text(this, "→", 22, UI.TEXT, false);
        back.setGravity(Gravity.CENTER);
        back.setBackground(UI.ripple(UI.oval(UI.SURFACE2), UI.oval(0xFFFFFFFF)));
        back.setClickable(true);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(dp(42), dp(42));
        bl.setMarginEnd(dp(12));
        bar.addView(back, bl);
        bar.addView(UI.text(this, "הגדרות", 18, UI.TEXT, true));
        root.addView(bar);
        View div = new View(this);
        div.setBackgroundColor(UI.STROKE);
        root.addView(div, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));

        ScrollView sv = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(14), dp(14), dp(14), dp(24));
        sv.addView(col);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        SharedPreferences prefs = KeyPool.prefs(this);

        // --- keys
        LinearLayout kc = card(col, "מפתחות API של Gemini", "עד 5 מפתחות מחשבונות שונים. הסוכן מחליף ביניהם אוטומטית כשמפתח מגיע למכסה.");
        for (int i = 0; i < KeyPool.COUNT; i++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rl.topMargin = dp(6);

            TextView badge = UI.text(this, String.valueOf(i + 1), 13, UI.TEXT, true);
            badge.setGravity(Gravity.CENTER);
            badge.setBackground(UI.oval(UI.SURFACE2));
            LinearLayout.LayoutParams bgl = new LinearLayout.LayoutParams(dp(28), dp(28));
            bgl.setMarginEnd(dp(8));
            row.addView(badge, bgl);

            final EditText e = field("הדבק מפתח");
            e.setText(prefs.getString("key" + i, ""));
            e.addTextChangedListener(saver());
            keyFields[i] = e;
            row.addView(e, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView paste = UI.pill(this, "הדבק", UI.SURFACE2, 0xFF8FB8FF);
            paste.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { pasteInto(e); }
            });
            LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            pl.setMarginStart(dp(8));
            row.addView(paste, pl);
            kc.addView(row, rl);
        }

        // --- model
        LinearLayout mc = card(col, "מודל", "ברירת מחדל: " + AgentService.DEFAULT_MODEL);
        modelField = field("שם מודל");
        modelField.setText(prefs.getString("model", AgentService.DEFAULT_MODEL));
        modelField.addTextChangedListener(saver());
        mc.addView(modelField);

        // --- permissions
        LinearLayout pc = card(col, "הרשאות", "כדי שהסוכן יוכל לשלוט בטלפון ולחזור אליך בסוף.");
        stAcc = permRow(pc, "שירות נגישות", "קורא את המסך ולוחץ, מקליד וגולל באפליקציות", "הפעל", true, new Runnable() {
            public void run() { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
        });
        stOvl = permRow(pc, "הצגה מעל אפליקציות אחרות", "מאפשר לסוכן לפתוח אפליקציות ולחזור אליך מהרקע", "פתח", true, new Runnable() {
            public void run() {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
            }
        });
        stBat = permRow(pc, "ללא הגבלת סוללה", "שהסוכן לא יופסק באמצע משימה ארוכה", "פתח", true, new Runnable() {
            public void run() {
                startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName())));
            }
        });
        stNot = permRow(pc, "התראות", "הודעת סיום והכפתור ״עצור״", "פתח", true, new Runnable() {
            public void run() {
                startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
            }
        });
        permRow(pc, "פרטי האפליקציה", "אם הנגישות אפורה (Android 13+): ⋮ ← ״אפשר הגדרות מוגבלות״", "פתח", false, new Runnable() {
            public void run() {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
            }
        });

        // --- chat
        LinearLayout cc = card(col, "שיחה", "מוחק את היסטוריית השיחה עם הסוכן.");
        TextView clear = UI.pill(this, "נקה שיחה", 0x33FF5C6C, UI.RED);
        clear.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                ChatStore.clear();
                Toast.makeText(SettingsActivity.this, "השיחה נוקתה", Toast.LENGTH_SHORT).show();
            }
        });
        cc.addView(clear, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        updatePerms();
        ui.postDelayed(new Runnable() {
            public void run() { updatePerms(); }
        }, 900);
    }

    @Override
    protected void onPause() {
        saveAll();
        super.onPause();
    }

    // ------------------------------------------------------------------ helpers

    private LinearLayout card(LinearLayout parent, String title, String sub) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(UI.rect(this, UI.SURFACE, 16, UI.STROKE));
        c.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        parent.addView(c, lp);
        c.addView(UI.text(this, title, 16, UI.TEXT, true));
        if (sub != null) {
            TextView s = UI.text(this, sub, 12.5f, UI.TEXT2, false);
            s.setPadding(0, dp(2), 0, dp(8));
            c.addView(s);
        }
        return c;
    }

    private EditText field(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(UI.TEXT2);
        e.setTextColor(UI.TEXT);
        e.setTextSize(13);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setTextDirection(View.TEXT_DIRECTION_LTR);
        e.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
        e.setBackground(UI.rect(this, UI.SURFACE2, 12, UI.STROKE));
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        return e;
    }

    private TextView permRow(LinearLayout card, String title, String sub, String btn, boolean withStatus, final Runnable action) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(8), 0, dp(8));

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.addView(UI.text(this, title, 14.5f, UI.TEXT, true));
        left.addView(UI.text(this, sub, 12, UI.TEXT2, false));
        row.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView st = UI.text(this, "", 18, UI.TEXT, false);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sl.setMarginStart(dp(8));
        sl.setMarginEnd(dp(8));
        if (withStatus) row.addView(st, sl);

        TextView b = UI.pill(this, btn, UI.SURFACE2, 0xFF8FB8FF);
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    action.run();
                } catch (Exception e) {
                    Toast.makeText(SettingsActivity.this, "לא ניתן לפתוח: " + e.getMessage(), Toast.LENGTH_LONG).show();
                }
            }
        });
        row.addView(b);
        card.addView(row);
        return st;
    }

    private void updatePerms() {
        setSt(stAcc, AgentAccessibilityService.instance != null);
        setSt(stOvl, Settings.canDrawOverlays(this));
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        setSt(stBat, pm.isIgnoringBatteryOptimizations(getPackageName()));
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        setSt(stNot, nm.areNotificationsEnabled());
    }

    private void setSt(TextView t, boolean ok) {
        if (t != null) t.setText(ok ? "✅" : "❌");
    }

    private void pasteInto(EditText e) {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        ClipData d = cm.getPrimaryClip();
        if (d != null && d.getItemCount() > 0) {
            CharSequence t = d.getItemAt(0).coerceToText(this);
            if (t != null) e.setText(t.toString().trim());
        } else {
            Toast.makeText(this, "הלוח ריק", Toast.LENGTH_SHORT).show();
        }
    }

    private TextWatcher saver() {
        return new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int c, int d) { }
            public void onTextChanged(CharSequence s, int a, int c, int d) { }
            public void afterTextChanged(Editable s) { saveAll(); }
        };
    }

    private void saveAll() {
        SharedPreferences.Editor ed = KeyPool.prefs(this).edit();
        for (int i = 0; i < KeyPool.COUNT; i++) {
            if (keyFields[i] != null) ed.putString("key" + i, keyFields[i].getText().toString());
        }
        if (modelField != null) ed.putString("model", modelField.getText().toString());
        ed.apply();
    }

    private int dp(int v) { return UI.dp(this, v); }
}