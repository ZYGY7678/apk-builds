package com.offline.audiostudio.ui;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.offline.audiostudio.engine.Session;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** מסך פתיחה: פתיחת קובץ, המשך לפרויקט הפתוח והרשאות. */
public final class MainActivity extends Activity {
    private static final int REQ_PICK = 1, REQ_PERM = 2;
    private Session session;
    private Button continueBtn, permBtn;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        session = Session.get(this);

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setBackgroundColor(Ui.BG);
        LinearLayout root = Ui.column(this);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        int pad = Ui.dp(this, 16);
        root.setPadding(pad, pad, pad, pad);
        sv.addView(root);

        TextView title = Ui.text(this, "🎚 סטודיו אודיו אופליין", Ui.baseText(this) + 8, Ui.ACCENT);
        title.setGravity(Gravity.CENTER);
        root.addView(title);
        TextView sub = Ui.text(this, "פלייבקים, הפרדת ערוצים, סולם ומהירות, עריכה ואפקטים – הכל על המכשיר, בלי אינטרנט.",
                Ui.baseText(this), Ui.DIM);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 20));
        root.addView(sub);

        Button open = Ui.button(this, "📂  פתיחת קובץ שמע");
        Ui.setButtonBg(open, true);
        open.setTextSize(Ui.baseText(this) + 3);
        open.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pickFile(); }
        });
        root.addView(open, full());

        continueBtn = Ui.button(this, "▶  המשך לפרויקט הפתוח");
        continueBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, StudioActivity.class)); }
        });
        root.addView(continueBtn, full());

        permBtn = Ui.button(this, "🔓  אפשר גישה לקבצי המכשיר");
        permBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { requestStorage(true); }
        });
        root.addView(permBtn, full());

        TextView tips = Ui.text(this,
                "• \"צור פלייבק\" מסיר את השירה בלחיצה אחת.\n" +
                "• מערבל 4 ערוצים: שירה, ליווי, בס ותופים.\n" +
                "• שינוי סולם ומהירות בזמן אמת.\n" +
                "• חיתוך, מיזוג, Fade, ביטול וחזרה.\n" +
                "• לולאת A-B, מטרונום והקלטה על גבי הפלייבק.\n" +
                "• ייצוא ל-WAV או M4A.",
                Ui.baseText(this), Ui.TEXT);
        tips.setPadding(0, Ui.dp(this, 20), 0, 0);
        root.addView(tips);

        setContentView(sv);
        requestStorage(false);
        handleViewIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleViewIntent(intent);
    }

    private void handleViewIntent(Intent i) {
        if (i == null || !Intent.ACTION_VIEW.equals(i.getAction()) || i.getData() == null) return;
        String path = pathFromUri(i.getData());
        if (path != null) openPath(path);
        else Toast.makeText(this, "לא ניתן לפתוח קובץ זה ישירות – בחרו אותו מהדפדפן", Toast.LENGTH_LONG).show();
    }

    private String pathFromUri(Uri u) {
        if ("file".equals(u.getScheme())) return u.getPath();
        if ("content".equals(u.getScheme())) {
            Cursor c = null;
            try {
                c = getContentResolver().query(u, new String[]{MediaStore.MediaColumns.DATA}, null, null, null);
                if (c != null && c.moveToFirst()) {
                    String p = c.getString(0);
                    if (p != null && new File(p).canRead()) return p;
                }
            } catch (Exception ignored) {
            } finally {
                if (c != null) c.close();
            }
        }
        return null;
    }

    private LinearLayout.LayoutParams full() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        int m = Ui.dp(this, 6);
        p.setMargins(0, m, 0, m);
        return p;
    }

    @Override
    protected void onResume() {
        super.onResume();
        continueBtn.setVisibility(session.project != null ? View.VISIBLE : View.GONE);
        permBtn.setVisibility(hasStorage() ? View.GONE : View.VISIBLE);
    }

    private boolean hasStorage() {
        if (Build.VERSION.SDK_INT >= 30) return Environment.isExternalStorageManager();
        if (Build.VERSION.SDK_INT >= 23)
            return checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
        return true;
    }

    private void requestStorage(boolean explicit) {
        if (hasStorage()) return;
        if (Build.VERSION.SDK_INT >= 30) {
            if (!explicit) return; // נבקש רק כשהמשתמש לוחץ
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + getPackageName()));
                startActivity(i);
            } catch (Exception e) {
                startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
            }
        } else if (Build.VERSION.SDK_INT >= 23) {
            List<String> p = new ArrayList<String>();
            p.add(Manifest.permission.READ_EXTERNAL_STORAGE);
            if (Build.VERSION.SDK_INT <= 29) p.add(Manifest.permission.WRITE_EXTERNAL_STORAGE);
            requestPermissions(p.toArray(new String[0]), REQ_PERM);
        }
    }

    private void pickFile() {
        if (!hasStorage()) {
            Toast.makeText(this, "יש לאשר גישה לקבצים כדי לדפדף בתיקיות המכשיר", Toast.LENGTH_LONG).show();
            requestStorage(true);
            return;
        }
        Intent i = new Intent(this, FileBrowserActivity.class);
        i.putExtra(FileBrowserActivity.EXTRA_MODE, FileBrowserActivity.MODE_FILE);
        startActivityForResult(i, REQ_PICK);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_PICK && res == RESULT_OK && data != null) {
            openPath(data.getStringExtra(FileBrowserActivity.EXTRA_PATH));
        }
    }

    private void openPath(String path) {
        if (path == null) return;
        if (session.taskRunning) {
            Toast.makeText(this, "פעולה אחרת עדיין רצה", Toast.LENGTH_SHORT).show();
            startActivity(new Intent(this, StudioActivity.class));
            return;
        }
        session.openFile(path);
        startActivity(new Intent(this, StudioActivity.class));
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] results) {
        super.onRequestPermissionsResult(req, perms, results);
        permBtn.setVisibility(hasStorage() ? View.GONE : View.VISIBLE);
    }
}
