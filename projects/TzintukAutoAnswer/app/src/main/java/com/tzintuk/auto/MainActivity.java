package com.tzintuk.auto;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

import java.io.BufferedReader;
import java.io.InputStreamReader;

public class MainActivity extends Activity {
    CheckBox enabled, all;
    EditText numbers, d1, d2;
    TextView names;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ScrollView sv = new ScrollView(this);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(24, 24, 24, 24);
        l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        sv.addView(l);

        enabled = new CheckBox(this);
        enabled.setText("הפעל מענה אוטומטי לצנתוק");
        enabled.setChecked(Prefs.enabled(this));
        l.addView(enabled);

        l.addView(tv("מספרי הקו (אחד בכל שורה):"));
        numbers = new EditText(this);
        numbers.setInputType(InputType.TYPE_CLASS_PHONE | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        numbers.setMinLines(2);
        numbers.setGravity(Gravity.LEFT);
        numbers.setText(Prefs.numbers(this));
        l.addView(numbers);

        Button pick = new Button(this);
        pick.setText("בחר מאנשי קשר");
        pick.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { pickContact(); } });
        l.addView(pick);

        names = tv("");
        l.addView(names);
        refreshNames();

        all = new CheckBox(this);
        all.setText("ענה לכל מספר (כולל חסוי) - לא מומלץ");
        all.setChecked(Prefs.answerAll(this));
        l.addView(all);

        l.addView(tv("השהיה לפני הספרה הראשונה (מילישניות):"));
        d1 = num(Prefs.d1(this));
        l.addView(d1);
        l.addView(tv("השהיה בין הספרה הראשונה לשנייה (מילישניות):"));
        d2 = num(Prefs.d2(this));
        l.addView(d2);

        Button save = new Button(this);
        save.setText("שמור");
        save.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { save(); } });
        l.addView(save);

        Button chat = new Button(this);
        chat.setText("הודעות מוקלטות");
        chat.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { startActivity(new Intent(MainActivity.this, ChatActivity.class)); }
        });
        l.addView(chat);

        Button root = new Button(this);
        root.setText("בדוק רוט");
        root.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { checkRoot(); } });
        l.addView(root);

        setContentView(sv);
    }

    TextView tv(String s) { TextView t = new TextView(this); t.setText(s); t.setPadding(0, 16, 0, 0); return t; }

    EditText num(int v) {
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setText(String.valueOf(v));
        return e;
    }

    int parse(EditText e, int def) {
        try { return Integer.parseInt(e.getText().toString().trim()); } catch (Exception x) { return def; }
    }

    void refreshNames() {
        StringBuilder sb = new StringBuilder();
        for (String line : numbers.getText().toString().split("[\\n,;]")) {
            String n = line.trim();
            if (n.length() == 0) continue;
            String nm = Prefs.nameFor(this, n);
            if (sb.length() > 0) sb.append("\n");
            sb.append(nm.equals(n) ? n : nm + " - " + n);
        }
        names.setText(sb.toString());
    }

    void pickContact() {
        startActivityForResult(new Intent(Intent.ACTION_PICK,
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI), 1);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != 1 || res != RESULT_OK || data == null) return;
        Cursor c = null;
        try {
            c = getContentResolver().query(data.getData(), new String[]{
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME}, null, null, null);
            if (c != null && c.moveToFirst()) {
                String number = c.getString(0);
                String name = c.getString(1);
                Prefs.setName(this, number, name);
                String cur = numbers.getText().toString().trim();
                if (!Prefs.digits(cur).contains(Prefs.last9(Prefs.digits(number)))) {
                    numbers.setText(cur.length() == 0 ? number : cur + "\n" + number);
                }
                refreshNames();
                save();
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
    }

    void save() {
        Prefs.sp(this).edit()
                .putBoolean("enabled", enabled.isChecked())
                .putBoolean("all", all.isChecked())
                .putString("numbers", numbers.getText().toString())
                .putInt("d1", parse(d1, 1500))
                .putInt("d2", parse(d2, 1000))
                .commit();
        refreshNames();
        if (enabled.isChecked()) startService(new Intent(this, TzintukService.class));
        else stopService(new Intent(this, TzintukService.class));
        Toast.makeText(this, "נשמר", Toast.LENGTH_SHORT).show();
    }

    void checkRoot() {
        new Thread(new Runnable() {
            public void run() {
                String out = "אין רוט";
                try {
                    Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", "id"});
                    BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
                    String line = r.readLine();
                    if (line != null && line.contains("uid=0")) out = "רוט עובד";
                } catch (Exception ignored) {}
                final String m = out;
                runOnUiThread(new Runnable() { public void run() { Toast.makeText(MainActivity.this, m, Toast.LENGTH_LONG).show(); } });
            }
        }).start();
    }
}