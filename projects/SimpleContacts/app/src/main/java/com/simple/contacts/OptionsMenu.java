package com.simple.contacts;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Environment;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ListAdapter;
import android.widget.ListView;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Options menu (import / export / settings / add / select) for the contacts list screen. */
public class OptionsMenu {
    private static final int REQ_IMPORT = 0x4d;
    private static final String PKG = "com.simple.contacts";
    private static final Uri CONTACTS = Uri.parse("content://com.simple.contacts.provider/contacts");
    private static final Uri DATA = Uri.parse("content://com.simple.contacts.provider/data");

    static boolean selMode = false;
    static final Set<Long> selected = new HashSet<Long>();
    private static LinearLayout bar;
    private static TextView countView;
    private static int nameId = 0;

    private static int rid(Context c, String type, String name) {
        return c.getResources().getIdentifier(name, type, PKG);
    }

    /** Called from MainActivity.onCreate. */
    public static void attach(final Activity a) {
        selMode = false;
        selected.clear();
        View b = a.findViewById(rid(a, "id", "btn_options"));
        if (b != null) {
            b.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { show(a); }
            });
        }
        buildBar(a);
    }

    /** Opens the popup menu (also used by the hardware Menu key). */
    public static void show(final Activity a) {
        View anchor = a.findViewById(rid(a, "id", "btn_options"));
        if (anchor == null) anchor = a.findViewById(android.R.id.content);
        PopupMenu pm = new PopupMenu(a, anchor);
        Menu m = pm.getMenu();
        m.add(0, 1, 0, "\u05d9\u05d9\u05d1\u05d5\u05d0");                       // ייבוא
        m.add(0, 2, 1, "\u05d9\u05d9\u05e6\u05d5\u05d0");                       // ייצוא
        m.add(0, 3, 2, "\u05d4\u05d2\u05d3\u05e8\u05d5\u05ea");                 // הגדרות
        m.add(0, 4, 3, "\u05d4\u05d5\u05e1\u05e4\u05ea \u05d0\u05d9\u05e9 \u05e7\u05e9\u05e8"); // הוספת איש קשר
        m.add(0, 5, 4, selMode ? "\u05d1\u05d9\u05d8\u05d5\u05dc \u05e1\u05d9\u05de\u05d5\u05df" // ביטול סימון
                               : "\u05e1\u05d9\u05de\u05d5\u05df");             // סימון
        pm.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
            public boolean onMenuItemClick(MenuItem item) {
                switch (item.getItemId()) {
                    case 1: doImport(a); break;
                    case 2: export(a, null); break;
                    case 3: a.startActivity(new Intent().setClassName(a, PKG + ".SettingsActivity")); break;
                    case 4: a.startActivity(new Intent().setClassName(a, PKG + ".EditContactActivity")); break;
                    case 5: if (selMode) exitSel(a); else enterSel(a); break;
                }
                return true;
            }
        });
        pm.show();
    }

    private static void doImport(Activity a) {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("*/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            a.startActivityForResult(Intent.createChooser(i, a.getString(rid(a, "string", "import_choose"))), REQ_IMPORT);
        } catch (Exception e) {
            Toast.makeText(a, a.getString(rid(a, "string", "cant_do")), Toast.LENGTH_SHORT).show();
        }
    }

    // ---------------------------------------------------------------- selection mode

    private static TextView barButton(final Activity a, String text, View.OnClickListener l) {
        TextView t = new TextView(a);
        t.setText(text);
        t.setTextSize(15);
        t.setTextColor(Color.parseColor("#1B2733"));
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        t.setGravity(Gravity.CENTER);
        int p = (int) (10 * a.getResources().getDisplayMetrics().density);
        t.setPadding(p, p, p, p);
        t.setFocusable(true);
        t.setClickable(true);
        int bg = rid(a, "drawable", "btn_neutral");
        if (bg != 0) t.setBackgroundResource(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        int mg = (int) (3 * a.getResources().getDisplayMetrics().density);
        lp.setMargins(mg, 0, mg, 0);
        t.setLayoutParams(lp);
        t.setOnClickListener(l);
        return t;
    }

    private static void buildBar(final Activity a) {
        float d = a.getResources().getDisplayMetrics().density;
        bar = new LinearLayout(a);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setBackgroundColor(Color.parseColor("#E9EEF4"));
        int p = (int) (6 * d);
        bar.setPadding(p, p, p, p);
        bar.setVisibility(View.GONE);

        countView = new TextView(a);
        countView.setTextSize(16);
        countView.setTextColor(Color.parseColor("#1B2733"));
        countView.setGravity(Gravity.CENTER);
        countView.setPadding(0, 0, 0, (int) (4 * d));
        bar.addView(countView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(barButton(a, "\u05d1\u05d7\u05e8 \u05d4\u05db\u05dc", new View.OnClickListener() {   // בחר הכל
            public void onClick(View v) { selectAll(a); }
        }));
        row.addView(barButton(a, "\u05d9\u05d9\u05e6\u05d5\u05d0", new View.OnClickListener() {         // ייצוא
            public void onClick(View v) {
                if (selected.isEmpty()) { toast(a, "\u05dc\u05d0 \u05e1\u05d5\u05de\u05e0\u05d5 \u05d0\u05e0\u05e9\u05d9 \u05e7\u05e9\u05e8"); return; }
                export(a, new HashSet<Long>(selected));
            }
        }));
        row.addView(barButton(a, "\u05de\u05d7\u05d9\u05e7\u05d4", new View.OnClickListener() {         // מחיקה
            public void onClick(View v) { confirmDelete(a); }
        }));
        row.addView(barButton(a, "\u05d1\u05d9\u05d8\u05d5\u05dc", new View.OnClickListener() {         // ביטול
            public void onClick(View v) { exitSel(a); }
        }));
        bar.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ViewGroup content = (ViewGroup) a.findViewById(android.R.id.content);
        View root = content.getChildAt(0);
        if (root instanceof LinearLayout) {
            ((LinearLayout) root).addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
    }

    private static ListView list(Activity a) {
        return (ListView) a.findViewById(rid(a, "id", "list"));
    }

    private static void refresh(Activity a) {
        ListView l = list(a);
        if (l != null && l.getAdapter() instanceof android.widget.BaseAdapter) {
            ((android.widget.BaseAdapter) l.getAdapter()).notifyDataSetChanged();
        }
        updateCount();
    }

    private static void updateCount() {
        if (countView != null) {
            countView.setText("\u05e0\u05d1\u05d7\u05e8\u05d5 " + selected.size());   // נבחרו N
        }
    }

    private static void enterSel(Activity a) {
        selMode = true;
        selected.clear();
        if (bar != null) bar.setVisibility(View.VISIBLE);
        refresh(a);
    }

    static void exitSel(Activity a) {
        selMode = false;
        selected.clear();
        if (bar != null) bar.setVisibility(View.GONE);
        refresh(a);
    }

    private static void selectAll(Activity a) {
        ListView l = list(a);
        if (l == null) return;
        ListAdapter ad = l.getAdapter();
        boolean all = ad.getCount() == selected.size();
        selected.clear();
        if (!all) {
            for (int i = 0; i < ad.getCount(); i++) selected.add(ad.getItemId(i));
        }
        refresh(a);
    }

    /** Called from the list's item click. Returns true when the click was consumed by selection mode. */
    public static boolean onItemClick(Activity a, long id) {
        if (!selMode) return false;
        if (!selected.remove(Long.valueOf(id))) selected.add(Long.valueOf(id));
        refresh(a);
        return true;
    }

    /** Called from the hardware Back key. Returns true when selection mode was closed. */
    public static boolean onBack(Activity a) {
        if (selMode) { exitSel(a); return true; }
        return false;
    }

    /** Called from ContactsAdapter.bindView for every row. */
    public static void decorate(View row, Cursor c) {
        try {
            if (nameId == 0) nameId = rid(row.getContext(), "id", "name");
            if (!selMode) {
                row.setBackgroundColor(0);
                return;
            }
            boolean s = selected.contains(Long.valueOf(c.getLong(0)));
            row.setBackgroundColor(s ? 0x88BBDEFB : 0);
            if (s) {
                TextView nv = (TextView) row.findViewById(nameId);
                if (nv != null) nv.setText("\u2714  " + nv.getText());
            }
        } catch (Exception ignored) { }
    }

    private static void confirmDelete(final Activity a) {
        if (selected.isEmpty()) { toast(a, "\u05dc\u05d0 \u05e1\u05d5\u05de\u05e0\u05d5 \u05d0\u05e0\u05e9\u05d9 \u05e7\u05e9\u05e8"); return; }
        final int n = selected.size();
        new AlertDialog.Builder(a)
            .setTitle("\u05de\u05d7\u05d9\u05e7\u05ea \u05d0\u05e0\u05e9\u05d9 \u05e7\u05e9\u05e8")     // מחיקת אנשי קשר
            .setMessage("\u05dc\u05de\u05d7\u05d5\u05e7 " + n + " \u05d0\u05e0\u05e9\u05d9 \u05e7\u05e9\u05e8?") // למחוק N אנשי קשר?
            .setPositiveButton("\u05de\u05d7\u05d9\u05e7\u05d4", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface dialog, int which) {
                    final List<Long> ids = new ArrayList<Long>(selected);
                    new Thread(new Runnable() {
                        public void run() {
                            ContentResolver cr = a.getContentResolver();
                            int ok = 0;
                            for (Long id : ids) {
                                try {
                                    cr.delete(ContentUris.withAppendedId(CONTACTS, id.longValue()), null, null);
                                    ok++;
                                } catch (Exception ignored) { }
                            }
                            final int done = ok;
                            a.runOnUiThread(new Runnable() {
                                public void run() {
                                    exitSel(a);
                                    toast(a, "\u05e0\u05de\u05d7\u05e7\u05d5 " + done);   // נמחקו N
                                }
                            });
                        }
                    }).start();
                }
            })
            .setNegativeButton("\u05d1\u05d9\u05d8\u05d5\u05dc", null)
            .show();
    }

    // ---------------------------------------------------------------- export

    private static void toast(Activity a, String s) {
        Toast.makeText(a, s, Toast.LENGTH_LONG).show();
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,")
                .replace("\r\n", "\\n").replace("\n", "\\n").replace("\r", "\\n");
    }

    private static String telType(int t) {
        switch (t) {
            case 1: return "HOME";
            case 3: return "WORK";
            case 4: return "WORK,FAX";
            case 5: return "HOME,FAX";
            case 7: return "OTHER";
            default: return "CELL";
        }
    }

    private static void appendCard(ContentResolver cr, long id, String display, StringBuilder sb) {
        String given = null, family = null;
        StringBuilder body = new StringBuilder();
        Cursor c = cr.query(DATA, new String[]{"mimetype", "data1", "data2", "data3", "data4"},
                "contact_id=?", new String[]{String.valueOf(id)}, null);
        if (c != null) {
            try {
                while (c.moveToNext()) {
                    String mt = c.getString(0);
                    String d1 = c.getString(1);
                    if (mt == null) continue;
                    if (mt.endsWith("/name")) {
                        given = c.getString(2);
                        family = c.getString(3);
                    } else if (mt.endsWith("/phone_v2")) {
                        if (d1 != null && d1.length() > 0) {
                            int t = 2;
                            try { t = Integer.parseInt(c.getString(2)); } catch (Exception ignored) { }
                            body.append("TEL;TYPE=").append(telType(t)).append(":").append(esc(d1)).append("\r\n");
                        }
                    } else if (mt.endsWith("/email_v2")) {
                        if (d1 != null && d1.length() > 0) body.append("EMAIL:").append(esc(d1)).append("\r\n");
                    } else if (mt.endsWith("/organization")) {
                        if (d1 != null && d1.length() > 0) body.append("ORG:").append(esc(d1)).append("\r\n");
                        String title = c.getString(4);
                        if (title != null && title.length() > 0) body.append("TITLE:").append(esc(title)).append("\r\n");
                    } else if (mt.endsWith("/note")) {
                        if (d1 != null && d1.length() > 0) body.append("NOTE:").append(esc(d1)).append("\r\n");
                    } else if (mt.endsWith("/nickname")) {
                        if (d1 != null && d1.length() > 0) body.append("NICKNAME:").append(esc(d1)).append("\r\n");
                    } else if (mt.endsWith("/website")) {
                        if (d1 != null && d1.length() > 0) body.append("URL:").append(esc(d1)).append("\r\n");
                    } else if (mt.endsWith("/postal-address_v2")) {
                        if (d1 != null && d1.length() > 0) body.append("ADR:;;").append(esc(d1)).append(";;;;\r\n");
                    } else if (mt.endsWith("/contact_event")) {
                        if ("3".equals(c.getString(2)) && d1 != null && d1.length() > 0) body.append("BDAY:").append(esc(d1)).append("\r\n");
                    }
                }
            } finally {
                c.close();
            }
        }
        if (display == null) display = "";
        sb.append("BEGIN:VCARD\r\nVERSION:3.0\r\n");
        sb.append("FN:").append(esc(display)).append("\r\n");
        boolean hasParts = (given != null && given.length() > 0) || (family != null && family.length() > 0);
        if (hasParts) {
            sb.append("N:").append(esc(family)).append(";").append(esc(given)).append(";;;\r\n");
        } else {
            sb.append("N:;").append(esc(display)).append(";;;\r\n");
        }
        sb.append(body);
        sb.append("END:VCARD\r\n");
    }

    /** Exports all contacts (only == null) or just the given ids to a VCF file in Downloads. */
    public static void export(final Activity a, final Set<Long> only) {
        toast(a, "\u05de\u05d9\u05d9\u05e6\u05d0...");   // מייצא...
        final Context app = a.getApplicationContext();
        new Thread(new Runnable() {
            public void run() {
                String msg;
                try {
                    ContentResolver cr = a.getContentResolver();
                    Cursor c = cr.query(CONTACTS, new String[]{"_id", "display_name"}, null, null,
                            "display_name COLLATE LOCALIZED ASC");
                    StringBuilder sb = new StringBuilder();
                    int n = 0;
                    if (c != null) {
                        try {
                            while (c.moveToNext()) {
                                long id = c.getLong(0);
                                if (only != null && !only.contains(Long.valueOf(id))) continue;
                                appendCard(cr, id, c.getString(1), sb);
                                n++;
                            }
                        } finally {
                            c.close();
                        }
                    }
                    if (n == 0) {
                        msg = "\u05d0\u05d9\u05df \u05d0\u05e0\u05e9\u05d9 \u05e7\u05e9\u05e8 \u05dc\u05d9\u05d9\u05e6\u05d5\u05d0";   // אין אנשי קשר לייצוא
                    } else {
                        File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                        if (!dir.exists()) dir.mkdirs();
                        String ts = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
                        File f = new File(dir, "contacts_" + ts + ".vcf");
                        Writer w = new OutputStreamWriter(new FileOutputStream(f), "UTF-8");
                        try { w.write(sb.toString()); } finally { w.close(); }
                        try { MediaScannerConnection.scanFile(app, new String[]{f.getAbsolutePath()}, null, null); } catch (Exception ignored) { }
                        msg = "\u05d9\u05d5\u05e6\u05d0\u05d5 " + n + " \u05d0\u05e0\u05e9\u05d9 \u05e7\u05e9\u05e8\n" + f.getAbsolutePath();  // יוצאו N אנשי קשר
                    }
                } catch (Exception e) {
                    msg = "\u05d4\u05d9\u05d9\u05e6\u05d5\u05d0 \u05e0\u05db\u05e9\u05dc: " + e.getMessage();   // הייצוא נכשל
                }
                final String m = msg;
                a.runOnUiThread(new Runnable() {
                    public void run() { toast(a, m); }
                });
            }
        }).start();
    }
}