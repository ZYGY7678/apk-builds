package com.offline.audiostudio.ui;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Environment;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** דפדפן קבצים פנימי: ניווט בתיקיות, סינון מיידי וחיפוש בכל המכשיר. */
public final class FileBrowserActivity extends Activity {
    public static final String EXTRA_MODE = "mode";
    public static final String EXTRA_PATH = "path";
    public static final String EXTRA_TITLE = "title";
    public static final int MODE_FILE = 0, MODE_FOLDER = 1;

    private static final String[] EXT = {".mp3", ".wav", ".m4a", ".aac", ".flac", ".ogg", ".oga", ".opus", ".mp4", ".3gp", ".amr", ".wma"};

    private int mode;
    private File dir;
    private final List<File> all = new ArrayList<File>();
    private final List<File> shown = new ArrayList<File>();
    private TextView pathText;
    private EditText search;
    private Adapter adapter;
    private volatile boolean deepSearching;
    private Button deepBtn;
    private boolean inSearchResults;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        mode = getIntent().getIntExtra(EXTRA_MODE, MODE_FILE);
        String title = getIntent().getStringExtra(EXTRA_TITLE);
        if (title == null) title = mode == MODE_FOLDER ? "בחירת תיקייה" : "בחירת קובץ שמע";

        LinearLayout root = Ui.column(this);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackgroundColor(Ui.BG);
        int pad = Ui.dp(this, 8);
        root.setPadding(pad, pad, pad, pad);

        TextView t = Ui.title(this, title);
        root.addView(t);
        pathText = Ui.text(this, "", Ui.baseText(this) - 2, Ui.DIM);
        pathText.setSingleLine(true);
        pathText.setTextDirection(View.TEXT_DIRECTION_LTR);
        root.addView(pathText);

        List<Button> roots = new ArrayList<Button>();
        Button up = Ui.button(this, "⬆ למעלה");
        up.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { goUp(); }
        });
        roots.add(up);
        for (final File r : storageRoots()) {
            boolean internal = r.equals(Environment.getExternalStorageDirectory());
            Button rb = Ui.button(this, internal ? "אחסון פנימי" : "כרטיס " + r.getName());
            rb.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { open(r); }
            });
            roots.add(rb);
        }
        root.addView(Ui.buttonGrid(this, roots.toArray(new Button[0])));

        LinearLayout sr = Ui.row(this);
        search = new EditText(this);
        search.setHint(mode == MODE_FOLDER ? "סינון תיקיות…" : "חיפוש / סינון…");
        search.setHintTextColor(Ui.DIM);
        search.setTextColor(Ui.TEXT);
        search.setSingleLine(true);
        search.setTextSize(TypedValue.COMPLEX_UNIT_SP, Ui.baseText(this));
        search.setBackgroundDrawable(Ui.round(Ui.PANEL2, Ui.dp(this, 8)));
        search.setPadding(pad, pad, pad, pad);
        sr.addView(search, Ui.weightMargins(this, 1, 3));
        if (mode == MODE_FILE) {
            deepBtn = Ui.button(this, "🔍 בכל המכשיר");
            deepBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { deepSearch(); }
            });
            sr.addView(deepBtn, Ui.wrapMargins(this, 3));
        }
        root.addView(sr);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b2, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b2, int c) { }
            @Override public void afterTextChanged(Editable s) { if (!inSearchResults) applyFilter(); }
        });

        ListView lv = new ListView(this);
        lv.setDivider(null);
        adapter = new Adapter();
        lv.setAdapter(adapter);
        lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> p, View v, int pos, long id) {
                File f = shown.get(pos);
                if (f.isDirectory()) open(f); else pick(f);
            }
        });
        root.addView(lv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        if (mode == MODE_FOLDER) {
            Button choose = Ui.button(this, "✔ בחר תיקייה זו");
            Ui.setButtonBg(choose, true);
            choose.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (dir != null && dir.canWrite()) pick(dir);
                    else Toast.makeText(FileBrowserActivity.this, "אין הרשאת כתיבה לתיקייה זו", Toast.LENGTH_SHORT).show();
                }
            });
            root.addView(choose, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        }
        setContentView(root);

        String start = getIntent().getStringExtra(EXTRA_PATH);
        if (b != null) start = b.getString("dir", start);
        File sd = start != null ? new File(start) : Environment.getExternalStorageDirectory();
        if (!sd.isDirectory()) sd = Environment.getExternalStorageDirectory();
        open(sd);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (dir != null) out.putString("dir", dir.getAbsolutePath());
    }

    @Override
    protected void onDestroy() {
        deepSearching = false;
        super.onDestroy();
    }

    private List<File> storageRoots() {
        List<File> r = new ArrayList<File>();
        File internal = Environment.getExternalStorageDirectory();
        r.add(internal);
        File[] ext = getExternalFilesDirs(null);
        if (ext != null) {
            for (File f : ext) {
                if (f == null) continue;
                String p = f.getAbsolutePath();
                int i = p.indexOf("/Android/data/");
                if (i > 0) {
                    File base = new File(p.substring(0, i));
                    if (!base.equals(internal) && !r.contains(base)) r.add(base);
                }
            }
        }
        return r;
    }

    private static boolean isAudio(File f) {
        String n = f.getName().toLowerCase(Locale.ROOT);
        for (String e : EXT) if (n.endsWith(e)) return true;
        return false;
    }

    private void open(File d) {
        deepSearching = false;
        inSearchResults = false;
        dir = d;
        pathText.setText(d.getAbsolutePath());
        all.clear();
        File[] list = d.listFiles();
        if (list == null) {
            Toast.makeText(this, "אין גישה לתיקייה – בדקו הרשאות קבצים", Toast.LENGTH_SHORT).show();
        } else {
            for (File f : list) {
                if (f.getName().startsWith(".")) continue;
                if (f.isDirectory() || (mode == MODE_FILE && isAudio(f))) all.add(f);
            }
        }
        Collections.sort(all, new Comparator<File>() {
            @Override public int compare(File a, File b) {
                if (a.isDirectory() != b.isDirectory()) return a.isDirectory() ? -1 : 1;
                return a.getName().compareToIgnoreCase(b.getName());
            }
        });
        applyFilter();
    }

    private void applyFilter() {
        String q = search.getText().toString().trim().toLowerCase(Locale.ROOT);
        shown.clear();
        for (File f : all) if (q.isEmpty() || f.getName().toLowerCase(Locale.ROOT).contains(q)) shown.add(f);
        adapter.notifyDataSetChanged();
    }

    private void goUp() {
        if (inSearchResults) { open(dir); return; }
        File p = dir != null ? dir.getParentFile() : null;
        if (p != null && p.canRead() && p.listFiles() != null) open(p);
        else Toast.makeText(this, "זו התיקייה העליונה", Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onBackPressed() {
        File p = dir != null ? dir.getParentFile() : null;
        if (inSearchResults) open(dir);
        else if (p != null && p.listFiles() != null) open(p);
        else super.onBackPressed();
    }

    private void deepSearch() {
        final String q = search.getText().toString().trim().toLowerCase(Locale.ROOT);
        if (deepSearching) { deepSearching = false; return; }
        deepSearching = true;
        inSearchResults = true;
        shown.clear();
        adapter.notifyDataSetChanged();
        deepBtn.setText("⏹ עצור");
        pathText.setText(q.isEmpty() ? "כל קבצי השמע במכשיר…" : "מחפש: " + q + "…");
        final List<File> roots = storageRoots();
        new Thread(new Runnable() {
            @Override public void run() {
                final List<File> batch = new ArrayList<File>();
                for (File r : roots) scan(r, q, batch, 0);
                flush(batch);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        deepSearching = false;
                        deepBtn.setText("🔍 בכל המכשיר");
                        pathText.setText("נמצאו " + shown.size() + " קבצים");
                    }
                });
            }

            void scan(File d, String q, List<File> batch, int depth) {
                if (!deepSearching || depth > 12) return;
                File[] l = d.listFiles();
                if (l == null) return;
                for (File f : l) {
                    if (!deepSearching) return;
                    String n = f.getName();
                    if (n.startsWith(".")) continue;
                    if (f.isDirectory()) {
                        if (depth == 1 && n.equals("data") && d.getName().equals("Android")) continue;
                        scan(f, q, batch, depth + 1);
                    } else if (isAudio(f) && (q.isEmpty() || n.toLowerCase(Locale.ROOT).contains(q))) {
                        batch.add(f);
                        if (batch.size() >= 25) flush(batch);
                    }
                }
            }

            void flush(List<File> batch) {
                final List<File> copy = new ArrayList<File>(batch);
                batch.clear();
                if (copy.isEmpty()) return;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (!inSearchResults) return;
                        shown.addAll(copy);
                        adapter.notifyDataSetChanged();
                    }
                });
            }
        }, "DeepSearch").start();
    }

    private void pick(File f) {
        Intent i = new Intent();
        i.putExtra(EXTRA_PATH, f.getAbsolutePath());
        setResult(RESULT_OK, i);
        finish();
    }

    private final class Adapter extends BaseAdapter {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int p) { return shown.get(p); }
        @Override public long getItemId(int p) { return p; }

        @Override public View getView(int p, View v, ViewGroup parent) {
            LinearLayout row;
            TextView name, info;
            if (v == null) {
                row = Ui.row(FileBrowserActivity.this);
                int pd = Ui.dp(FileBrowserActivity.this, 10);
                row.setPadding(pd, pd, pd, pd);
                LinearLayout col = Ui.column(FileBrowserActivity.this);
                name = Ui.text(FileBrowserActivity.this, "", Ui.baseText(FileBrowserActivity.this), Ui.TEXT);
                info = Ui.text(FileBrowserActivity.this, "", Ui.baseText(FileBrowserActivity.this) - 3, Ui.DIM);
                name.setGravity(Gravity.START);
                col.addView(name);
                col.addView(info);
                row.addView(col, Ui.weight(1));
                row.setTag(new TextView[]{name, info});
                v = row;
            }
            TextView[] tv = (TextView[]) v.getTag();
            File f = shown.get(p);
            boolean d = f.isDirectory();
            tv[0].setText((d ? "📁  " : "🎵  ") + f.getName());
            if (d) tv[1].setText("תיקייה");
            else if (inSearchResults) tv[1].setText(f.getParent());
            else tv[1].setText(String.format(Locale.ROOT, "%.1f MB", f.length() / 1048576.0));
            v.setBackgroundColor(p % 2 == 0 ? Ui.PANEL : Ui.BG);
            return v;
        }
    }
}
