package com.example.navmaps;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Environment;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/** דפדפן קבצים מודרני, מתאים גם למקשים (חצים + OK). מציג תיקיות וקבצי .map בלבד. */
public class FileBrowserActivity extends Activity {
    public static final String EXTRA_START_DIR = "start_dir";
    public static final String EXTRA_PATH = "path";

    private File current;
    private final List<File> entries = new ArrayList<File>();
    private final List<String> names = new ArrayList<String>();
    private BaseAdapter adapter;
    private TextView header;
    private ListView lv;
    private Ui.Pal pal;

    private int dp(float v) { return Ui.dp(this, v); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        pal = Ui.pal(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(pal.bg);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        Ui.Header hd = Ui.header(this, pal, "בחירת מפה");
        root.addView(hd.view, new LinearLayout.LayoutParams(-1, -2));

        header = new TextView(this);
        header.setTextSize(13);
        header.setTextColor(pal.accent);
        header.setTypeface(Typeface.DEFAULT_BOLD);
        header.setSingleLine(true);
        header.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        header.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackground(Ui.round(this, pal.chip, 14, 0));
        header.setPadding(dp(14), dp(8), dp(14), dp(8));
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(-1, -2);
        hl.setMargins(dp(12), dp(12), dp(12), dp(4));
        root.addView(header, hl);

        lv = new ListView(this);
        lv.setDivider(null);
        lv.setDividerHeight(0);
        lv.setCacheColorHint(0);
        lv.setSelector(Ui.round(this, Ui.alpha(pal.accent, 0x26), 14, 0));
        lv.setPadding(dp(8), dp(4), dp(8), dp(12));
        lv.setClipToPadding(false);
        adapter = new BaseAdapter() {
            public int getCount() { return entries.size(); }
            public Object getItem(int i) { return entries.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View v, ViewGroup parent) {
                return row(i);
            }
        };
        lv.setAdapter(adapter);
        root.addView(lv, new LinearLayout.LayoutParams(-1, 0, 1f));
        setContentView(root);

        lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> p, View v, int pos, long id) {
                File f = entries.get(pos);
                if (f.isDirectory()) show(f);
                else {
                    Intent i = new Intent();
                    i.putExtra(EXTRA_PATH, f.getAbsolutePath());
                    setResult(RESULT_OK, i);
                    finish();
                }
            }
        });

        File start = null;
        String s = getIntent().getStringExtra(EXTRA_START_DIR);
        if (s != null) start = new File(s);
        if (start == null || !start.isDirectory()) start = Environment.getExternalStorageDirectory();
        if (start == null || !start.isDirectory()) start = new File("/");
        show(start);
    }

    private View row(int i) {
        File f = entries.get(i);
        boolean up = i == 0 && current != null && f.equals(current.getParentFile());
        boolean dir = f.isDirectory();
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(10), dp(10), dp(12), dp(10));
        Ui.Icon ic = new Ui.Icon(this, up ? Ui.Icon.UP : dir ? Ui.Icon.FOLDER : Ui.Icon.FILE,
                dir ? pal.accent : 0xFFFFFFFF);
        ic.setBackground(Ui.round(this, dir ? pal.chip : pal.accent, 14, 0));
        r.addView(ic, new LinearLayout.LayoutParams(dp(44), dp(44)));
        TextView t = new TextView(this);
        t.setText(names.get(i));
        t.setTextSize(16);
        t.setTextColor(pal.text);
        t.setTypeface(dir ? Typeface.DEFAULT : Typeface.DEFAULT_BOLD);
        t.setPadding(dp(12), 0, dp(8), 0);
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        if (dir && !up) r.addView(new Ui.Icon(this, Ui.Icon.CHEV_L, pal.hint), new LinearLayout.LayoutParams(dp(24), dp(24)));
        return r;
    }

    private void show(File dir) {
        current = dir;
        header.setText(dir.getAbsolutePath());
        entries.clear();
        names.clear();
        File parent = dir.getParentFile();
        if (parent != null) { entries.add(parent); names.add("תיקייה למעלה"); }

        File[] list = dir.listFiles();
        if (list != null) {
            Arrays.sort(list, new Comparator<File>() {
                public int compare(File a, File c) {
                    if (a.isDirectory() != c.isDirectory()) return a.isDirectory() ? -1 : 1;
                    return a.getName().compareToIgnoreCase(c.getName());
                }
            });
            for (File f : list) {
                if (f.isDirectory()) { entries.add(f); names.add(f.getName()); }
                else if (f.getName().toLowerCase().endsWith(".map")) {
                    entries.add(f);
                    names.add(f.getName() + "  (" + (f.length() / (1024 * 1024)) + " MB)");
                }
            }
        } else {
            names.add("(אי אפשר לקרוא תיקייה זו)");
            entries.add(dir);
        }
        adapter.notifyDataSetChanged();
        lv.setSelection(0);
        Ui.slideIn(lv, 0, dp(26), 0);
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(R.anim.nav_back_in, R.anim.nav_back_out);
    }

    @Override
    public void onBackPressed() {
        File p = current == null ? null : current.getParentFile();
        if (p != null && p.canRead()) show(p);
        else super.onBackPressed();
    }
}