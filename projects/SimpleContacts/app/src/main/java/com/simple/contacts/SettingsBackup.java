package com.simple.contacts;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Environment;
import android.util.Base64;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;

/** Export / import of the app's settings (SharedPreferences "settings" + custom default avatar). */
public class SettingsBackup {
    static final int REQ_IMPORT = 0x5e7;
    private static final String MARK = "contacts-settings";

    private static void toast(Context c, String s) { Toast.makeText(c, s, Toast.LENGTH_LONG).show(); }

    public static void exportSettings(Activity a) {
        try {
            SharedPreferences sp = a.getSharedPreferences("settings", 0);
            JSONObject root = new JSONObject();
            root.put("app", MARK);
            root.put("version", 1);
            JSONObject prefs = new JSONObject();
            for (Map.Entry<String, ?> e : sp.getAll().entrySet()) {
                Object v = e.getValue();
                JSONObject o = new JSONObject();
                if (v instanceof Boolean) o.put("t", "b");
                else if (v instanceof Integer) o.put("t", "i");
                else if (v instanceof Long) o.put("t", "l");
                else if (v instanceof Float) o.put("t", "f");
                else if (v instanceof String) o.put("t", "s");
                else continue;
                o.put("v", v);
                prefs.put(e.getKey(), o);
            }
            root.put("prefs", prefs);
            File av = new File(a.getFilesDir(), "def_avatar.png");
            if (av.exists() && av.length() < 4L * 1024 * 1024) {
                java.io.FileInputStream in = new java.io.FileInputStream(av);
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                in.close();
                root.put("avatar", Base64.encodeToString(bo.toByteArray(), Base64.NO_WRAP));
            }
            File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            if (!dir.exists()) dir.mkdirs();
            String ts = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
            File f = new File(dir, "contacts_settings_" + ts + ".json");
            Writer w = new OutputStreamWriter(new FileOutputStream(f), "UTF-8");
            try { w.write(root.toString(2)); } finally { w.close(); }
            try { MediaScannerConnection.scanFile(a.getApplicationContext(), new String[]{f.getAbsolutePath()}, null, null); } catch (Exception ignored) { }
            toast(a, "\u05d4\u05d4\u05d2\u05d3\u05e8\u05d5\u05ea \u05d9\u05d5\u05e6\u05d0\u05d5\n" + f.getAbsolutePath());   // ההגדרות יוצאו
        } catch (Exception e) {
            toast(a, "\u05d4\u05d9\u05d9\u05e6\u05d5\u05d0 \u05e0\u05db\u05e9\u05dc: " + e.getMessage());                   // הייצוא נכשל
        }
    }

    public static void importSettings(Activity a) {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("*/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            a.startActivityForResult(Intent.createChooser(i, "\u05d1\u05d7\u05d9\u05e8\u05ea \u05e7\u05d5\u05d1\u05e5 \u05d4\u05d2\u05d3\u05e8\u05d5\u05ea"), REQ_IMPORT); // בחירת קובץ הגדרות
        } catch (Exception e) {
            toast(a, "\u05dc\u05d0 \u05e0\u05d9\u05ea\u05df \u05dc\u05d1\u05e6\u05e2 \u05e4\u05e2\u05d5\u05dc\u05d4 \u05d6\u05d5");
        }
    }

    /** Called from SettingsActivity.onActivityResult. */
    public static void onResult(final Activity a, int req, int res, Intent data) {
        if (req != REQ_IMPORT || res != Activity.RESULT_OK || data == null || data.getData() == null) return;
        final JSONObject root;
        try {
            Uri u = data.getData();
            InputStream in = a.getContentResolver().openInputStream(u);
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            root = new JSONObject(new String(bo.toByteArray(), "UTF-8"));
            if (!MARK.equals(root.optString("app")) || root.optJSONObject("prefs") == null) throw new Exception("bad");
        } catch (Exception e) {
            toast(a, "\u05d4\u05e7\u05d5\u05d1\u05e5 \u05d0\u05d9\u05e0\u05d5 \u05e7\u05d5\u05d1\u05e5 \u05d4\u05d2\u05d3\u05e8\u05d5\u05ea \u05ea\u05e7\u05d9\u05df"); // הקובץ אינו קובץ הגדרות תקין
            return;
        }
        new AlertDialog.Builder(a)
            .setTitle("\u05d9\u05d9\u05d1\u05d5\u05d0 \u05d4\u05d2\u05d3\u05e8\u05d5\u05ea")                                           // ייבוא הגדרות
            .setMessage("\u05d4\u05d4\u05d2\u05d3\u05e8\u05d5\u05ea \u05d4\u05e0\u05d5\u05db\u05d7\u05d9\u05d5\u05ea \u05d9\u05d7\u05d5\u05dc\u05e4\u05d5. \u05dc\u05d4\u05de\u05e9\u05d9\u05da?") // ההגדרות הנוכחיות יוחלפו. להמשיך?
            .setPositiveButton("\u05d4\u05de\u05e9\u05da", new DialogInterface.OnClickListener() {                                       // המשך
                public void onClick(DialogInterface d, int w) { apply(a, root); }
            })
            .setNegativeButton("\u05d1\u05d9\u05d8\u05d5\u05dc", null)                                                                  // ביטול
            .show();
    }

    private static void apply(Activity a, JSONObject root) {
        try {
            SharedPreferences.Editor ed = a.getSharedPreferences("settings", 0).edit();
            ed.clear();
            JSONObject prefs = root.getJSONObject("prefs");
            Iterator<String> it = prefs.keys();
            while (it.hasNext()) {
                String k = it.next();
                JSONObject o = prefs.getJSONObject(k);
                String t = o.getString("t");
                if (t.equals("b")) ed.putBoolean(k, o.getBoolean("v"));
                else if (t.equals("i")) ed.putInt(k, o.getInt("v"));
                else if (t.equals("l")) ed.putLong(k, o.getLong("v"));
                else if (t.equals("f")) ed.putFloat(k, (float) o.getDouble("v"));
                else if (t.equals("s")) ed.putString(k, o.getString("v"));
            }
            ed.commit();
            File av = new File(a.getFilesDir(), "def_avatar.png");
            String b64 = root.optString("avatar", "");
            if (b64.length() > 0) {
                FileOutputStream fo = new FileOutputStream(av);
                try { fo.write(Base64.decode(b64, Base64.DEFAULT)); } finally { fo.close(); }
            } else if (av.exists()) {
                av.delete();
            }
            toast(a, "\u05d4\u05d4\u05d2\u05d3\u05e8\u05d5\u05ea \u05d9\u05d5\u05d1\u05d0\u05d5");   // ההגדרות יובאו
            a.recreate();
        } catch (Exception e) {
            toast(a, "\u05d4\u05d9\u05d9\u05d1\u05d5\u05d0 \u05e0\u05db\u05e9\u05dc: " + e.getMessage());   // הייבוא נכשל
        }
    }
}