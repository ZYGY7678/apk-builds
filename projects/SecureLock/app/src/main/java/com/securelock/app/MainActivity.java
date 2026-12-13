package com.securelock.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.admin.DevicePolicyManager;
import android.content.*;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.animation.*;
import android.widget.*;

public class MainActivity extends Activity {
    DevicePolicyManager dpm;
    ComponentName admin;
    TextView status;
    Button btnAdmin;
    ScrollView sv;
    LinearLayout root;
    int p;
    boolean built = false;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        dpm = (DevicePolicyManager) getSystemService(DEVICE_POLICY_SERVICE);
        admin = new ComponentName(this, AdminReceiver.class);
        p = Ui.dp(this, 18);
        sv = new ScrollView(this);
        sv.setBackgroundColor(Ui.BG);
        setContentView(sv);
        if (Ui.prefs(this).contains("pin")) gate(); else build();
    }

    EditText numField(String hint) {
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        e.setHint(hint);
        return e;
    }

    void gate() {
        final EditText e = numField("הזן קוד PIN");
        final AlertDialog d = new AlertDialog.Builder(this).setTitle("אימות").setView(e)
            .setCancelable(false)
            .setPositiveButton("אישור", null)
            .setNegativeButton("יציאה", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface x, int w) { finish(); }
            }).create();
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String saved = Ui.prefs(MainActivity.this).getString("pin", "");
                if (saved.equals(Ui.hash(e.getText().toString()))) { d.dismiss(); build(); }
                else {
                    e.setText("");
                    Ui.errorBuzz(MainActivity.this);
                    Toast.makeText(MainActivity.this, "קוד שגוי", Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    LinearLayout card() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackgroundDrawable(Ui.round(Ui.CARD, Ui.dp(this, 16)));
        l.setPadding(p, p / 4, p, p / 4);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, 0, 0, p / 2);
        root.addView(l, lp);
        return l;
    }

    void title(String t) {
        TextView v = Ui.text(this, t, 13, Ui.ACCENT);
        v.setGravity(Gravity.START);
        v.setPadding(p / 4, p / 2, 0, p / 4);
        root.addView(v);
    }

    LinearLayout row(LinearLayout parent, String label) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, p / 2, 0, p / 2);
        TextView t = Ui.text(this, label, 15, 0xFFFFFFFF);
        t.setGravity(Gravity.START);
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        parent.addView(r);
        return r;
    }

    void switchRow(LinearLayout parent, String label, final String key, boolean def) {
        LinearLayout r = row(parent, label);
        Switch sw = new Switch(this);
        sw.setChecked(Ui.prefs(this).getBoolean(key, def));
        sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton c, boolean on) {
                Ui.prefs(MainActivity.this).edit().putBoolean(key, on).commit();
                if (key.equals("vib") && on) Ui.errorBuzz(MainActivity.this);
            }
        });
        r.addView(sw);
    }

    void choiceRow(LinearLayout parent, final String label, final String key,
                   final String[] names, final int[] vals, int def) {
        LinearLayout r = row(parent, label);
        final TextView val = Ui.text(this, "", 14, Ui.ACCENT);
        int cur = Ui.prefs(this).getInt(key, def);
        val.setText(nameOf(cur, names, vals));
        r.addView(val);
        r.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this).setTitle(label)
                    .setItems(names, new DialogInterface.OnClickListener() {
                        public void onClick(DialogInterface d, int which) {
                            Ui.prefs(MainActivity.this).edit().putInt(key, vals[which]).commit();
                            val.setText(names[which]);
                        }
                    }).show();
            }
        });
    }

    String nameOf(int cur, String[] names, int[] vals) {
        for (int i = 0; i < vals.length; i++) if (vals[i] == cur) return names[i];
        return names[0];
    }

    void textRow(LinearLayout parent, final String label, final String key, final String hint) {
        LinearLayout r = row(parent, label);
        final TextView val = Ui.text(this, "", 14, Ui.ACCENT);
        String cur = Ui.prefs(this).getString(key, "");
        val.setText(cur.length() == 0 ? "ללא" : cur);
        r.addView(val, new LinearLayout.LayoutParams(Ui.dp(this, 130), -2));
        r.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                final EditText e = new EditText(MainActivity.this);
                e.setHint(hint);
                e.setText(Ui.prefs(MainActivity.this).getString(key, ""));
                new AlertDialog.Builder(MainActivity.this).setTitle(label).setView(e)
                    .setPositiveButton("שמור", new DialogInterface.OnClickListener() {
                        public void onClick(DialogInterface d, int w) {
                            String s = e.getText().toString().trim();
                            Ui.prefs(MainActivity.this).edit().putString(key, s).commit();
                            val.setText(s.length() == 0 ? "ללא" : s);
                        }
                    }).setNegativeButton("ביטול", null).show();
            }
        });
    }

    void build() {
        if (built) return;
        built = true;
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(p, p * 2, p, p);
        sv.addView(root);

        root.addView(Ui.text(this, "\uD83D\uDD12", 50, 0xFFFFFFFF));
        root.addView(Ui.text(this, "SecureLock", 26, 0xFFFFFFFF));
        status = Ui.text(this, "", 14, 0xFF9AA3C7);
        status.setPadding(0, p / 2, 0, p / 2);
        root.addView(status);

        title("אבטחה");
        LinearLayout sec = card();
        Button pin = Ui.button(this, "הגדרת / שינוי קוד PIN", Ui.ACCENT);
        pin.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { askPin(); } });
        btnAdmin = Ui.button(this, "הפעלת הרשאת מנהל מערכת", 0xFF8E5CF6);
        btnAdmin.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { toggleAdmin(); } });
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, -2);
        bl.setMargins(0, p / 2, 0, p / 4);
        sec.addView(pin, bl);
        sec.addView(btnAdmin, bl);
        switchRow(sec, "מקלדת מעורבבת (ספרות במקומות אקראיים)", "scramble", false);
        choiceRow(sec, "ניסיונות שגויים עד חסימה", "maxfail",
            new String[]{"3", "5", "10"}, new int[]{3, 5, 10}, 5);
        choiceRow(sec, "משך חסימה ראשונה", "lockbase",
            new String[]{"30 שניות", "דקה", "5 דקות"}, new int[]{30, 60, 300}, 30);

        title("נעילה אוטומטית");
        LinearLayout lk = card();
        choiceRow(lk, "זמן נעילה אחרי כיבוי מסך", "delay",
            new String[]{"מיד", "5 שניות", "15 שניות", "30 שניות", "דקה", "5 דקות"},
            new int[]{0, 5, 15, 30, 60, 300}, 0);
        switchRow(lk, "אישור אוטומטי כשהקוד שלם", "autook", true);
        switchRow(lk, "הפעלה אוטומטית עם הדלקת המכשיר", "boot", true);

        title("מסך הנעילה");
        LinearLayout ui = card();
        switchRow(ui, "הצג שעה ותאריך", "clock", true);
        textRow(ui, "הודעה על המסך", "ownermsg", "למשל: אם נמצא, התקשר ל...");
        switchRow(ui, "רטט בקוד שגוי ובלחיצה", "vib", true);

        Button start = Ui.button(this, "הפעל הגנה ונעל עכשיו", 0xFF2EBD85);
        start.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { startLock(); } });
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, Ui.dp(this, 52));
        sl.setMargins(0, p / 2, 0, p);
        root.addView(start, sl);

        TextView note = Ui.text(this, "טיפ: לחיצה ארוכה על אייקון הנעילה במסך הנעילה פותחת שחזור באמצעות קוד השחזור.", 12, 0xFF6F78A0);
        root.addView(note);

        if (Ui.prefs(this).contains("pin")) startService(new Intent(this, LockService.class));

        for (int i = 0; i < root.getChildCount(); i++) {
            View v = root.getChildAt(i);
            AnimationSet s = new AnimationSet(true);
            s.addAnimation(new TranslateAnimation(0, 0, 70, 0));
            s.addAnimation(new AlphaAnimation(0, 1));
            s.setDuration(450);
            s.setStartOffset(Math.min(i, 12) * 50L);
            s.setFillBefore(true);
            s.setInterpolator(new DecelerateInterpolator());
            v.startAnimation(s);
        }
        refresh();
    }

    @Override protected void onResume() {
        super.onResume();
        refresh();
    }

    void refresh() {
        if (!built) return;
        boolean a = dpm.isAdminActive(admin);
        boolean hasPin = Ui.prefs(this).contains("pin");
        btnAdmin.setText(a ? "ביטול הרשאת מנהל מערכת" : "הפעלת הרשאת מנהל מערכת");
        status.setText("קוד PIN: " + (hasPin ? "מוגדר ✓" : "לא מוגדר ✗")
            + "\nמנהל מערכת: " + (a ? "פעיל ✓" : "כבוי ✗"));
    }

    void toggleAdmin() {
        if (dpm.isAdminActive(admin)) {
            dpm.removeActiveAdmin(admin);
            refresh();
        } else {
            Intent i = new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
            i.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin);
            i.putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, "נדרש כדי למנוע הסרה של האפליקציה ולנעול את המסך.");
            startActivity(i);
        }
    }

    void askPin() {
        final EditText e = numField("לפחות 4 ספרות");
        new AlertDialog.Builder(this).setTitle("קוד PIN חדש").setView(e)
            .setPositiveButton("שמור", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int w) {
                    String s = e.getText().toString();
                    if (s.length() < 4) {
                        Toast.makeText(MainActivity.this, "קצר מדי (מינימום 4)", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String code = String.format(java.util.Locale.US, "%08d",
                        new java.security.SecureRandom().nextInt(100000000));
                    Ui.prefs(MainActivity.this).edit()
                        .putString("pin", Ui.hash(s))
                        .putInt("len", s.length())
                        .putString("rec", Ui.hash(code)).commit();
                    refresh();
                    startService(new Intent(MainActivity.this, LockService.class));
                    new AlertDialog.Builder(MainActivity.this).setTitle("קוד שחזור")
                        .setMessage(code + "\n\nשמור אותו במקום בטוח. הוא מוצג פעם אחת בלבד, ומאפשר לפתוח את המכשיר אם שכחת את ה-PIN (לחיצה ארוכה על אייקון הנעילה).")
                        .setCancelable(false)
                        .setPositiveButton("שמרתי", null).show();
                }
            }).setNegativeButton("ביטול", null).show();
    }

    void startLock() {
        if (!Ui.prefs(this).contains("pin")) {
            Toast.makeText(this, "הגדר קוד PIN קודם", Toast.LENGTH_SHORT).show();
            return;
        }
        startService(new Intent(this, LockService.class));
        LockService.show(this);
    }
}