package com.example.aiassist;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.widget.*;

public class MainActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        final SharedPreferences p = getSharedPreferences("cfg", MODE_PRIVATE);
        ScrollView sv = new ScrollView(this);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(48, 96, 48, 48);
        l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        sv.addView(l);

        TextView t = new TextView(this);
        t.setText("מפתח Gemini API (חינמי מ-aistudio.google.com/apikey)");
        final EditText key = new EditText(this);
        key.setSingleLine(true);
        key.setText(p.getString("key", ""));

        TextView t2 = new TextView(this);
        t2.setText("מודל");
        final EditText model = new EditText(this);
        model.setSingleLine(true);
        String saved = p.getString("model", "gemini-3.1-flash-lite");
        if (saved.equals("gemini-2.5-flash") || saved.equals("gemini-flash-latest")) saved = "gemini-3.1-flash-lite";
        model.setText(saved);

        TextView t3 = new TextView(this);
        t3.setText("הנחיה קבועה לתשובות (למשל: ענה בנימוס ובקצרה, בגוף ראשון)");
        final EditText instr = new EditText(this);
        instr.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        instr.setMinLines(3);
        instr.setText(p.getString("instr", ""));

        final Switch auto = new Switch(this);
        auto.setText("שליחה אוטומטית כשמגיעה הודעה חדשה (בזמן מעקב 📋)");
        auto.setChecked(p.getBoolean("auto", false));
        TextView warn = new TextView(this);
        warn.setText("שים לב: שליחה אוטומטית שולחת הודעות בלי אישור. מתעלמת משעון, תאריכים והודעות שהאפליקציה עצמה שלחה.");
        warn.setTextSize(12);

        Button save = new Button(this);
        save.setText("שמור");
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                p.edit().putString("key", key.getText().toString().trim())
                        .putString("model", model.getText().toString().trim())
                        .putString("instr", instr.getText().toString().trim())
                        .putBoolean("auto", auto.isChecked()).apply();
                Toast.makeText(MainActivity.this, "נשמר", Toast.LENGTH_SHORT).show();
            }
        });
        Button acc = new Button(this);
        acc.setText("הפעל שירות נגישות");
        acc.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            }
        });

        l.addView(t); l.addView(key); l.addView(t2); l.addView(model); l.addView(t3); l.addView(instr);
        l.addView(auto); l.addView(warn); l.addView(save); l.addView(acc);
        if (android.os.Build.VERSION.SDK_INT >= 33)
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        setContentView(sv);
    }
}