package com.aiask;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.SeekBar;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class SettingsActivity extends Activity {
    private static class AppItem {
        String pkg;
        String label;
        Drawable icon;
    }

    private final List<AppItem> items = new ArrayList<AppItem>();
    private final Set<String> selected = new HashSet<String>();
    private int mode;
    private Adapter adapter;
    private TextView preview;
    private TextView sizeLabel;
    private TextView appsTitle;
    private float d;

    private int dp(int i) {
        return (int) ((i * this.d) + 0.5f);
    }

    private GradientDrawable rr(int color, float r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(r);
        return g;
    }

    private void applyService() {
        PageService s = PageService.instance;
        if (s != null) {
            s.refreshFab();
        }
    }

    private void updatePreview(int size) {
        ViewGroup.LayoutParams lp = this.preview.getLayoutParams();
        lp.width = dp(size);
        lp.height = dp(size);
        this.preview.setLayoutParams(lp);
        this.preview.setTextSize(size * 0.33f);
        this.sizeLabel.setText("גודל: " + size + "dp");
    }

    private void updateAppsVisibility() {
        this.appsTitle.setVisibility(this.mode == Cfg.MODE_SELECTED ? View.VISIBLE : View.GONE);
        this.adapter.notifyDataSetChanged();
    }

    private TextView title(String t) {
        TextView tv = new TextView(this);
        tv.setText(t);
        tv.setTextColor(ChatUi.TXT);
        tv.setTextSize(16.0f);
        tv.setTypeface(null, 1);
        tv.setPadding(dp(4), dp(18), dp(4), dp(8));
        return tv;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        this.d = getResources().getDisplayMetrics().density;
        this.mode = Cfg.mode(this);
        this.selected.addAll(Cfg.apps(this));
        if (Build.VERSION.SDK_INT >= 21) {
            getWindow().setStatusBarColor(ChatUi.A1);
            getWindow().setNavigationBarColor(ChatUi.BG);
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(ChatUi.BG);
        if (Build.VERSION.SDK_INT >= 17) {
            root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        }

        // top bar
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(16), dp(12), dp(10), dp(12));
        bar.setBackgroundDrawable(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{ChatUi.A1, ChatUi.A2}));
        TextView t = new TextView(this);
        t.setText("הגדרות הכפתור");
        t.setTextColor(-1);
        t.setTextSize(18.0f);
        t.setTypeface(null, 1);
        bar.addView(t, new LinearLayout.LayoutParams(0, -2, 1.0f));
        TextView back = new TextView(this);
        back.setText("חזרה");
        back.setTextColor(-1);
        back.setTextSize(13.0f);
        back.setPadding(dp(14), dp(7), dp(14), dp(7));
        back.setBackgroundDrawable(rr(872415231, dp(16)));
        back.setClickable(true);
        back.setFocusable(true);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        bar.addView(back, new LinearLayout.LayoutParams(-2, -2));
        root.addView(bar, new LinearLayout.LayoutParams(-1, -2));

        // header (inside ListView)
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(dp(14), 0, dp(14), 0);

        header.addView(title("גודל הכפתור"));
        FrameLayout box = new FrameLayout(this);
        box.setBackgroundDrawable(rr(ChatUi.SURF, dp(14)));
        this.preview = new TextView(this);
        this.preview.setText("AI");
        this.preview.setGravity(Gravity.CENTER);
        this.preview.setTextColor(-1);
        this.preview.setTypeface(null, 1);
        GradientDrawable pg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{ChatUi.A1, ChatUi.A2});
        pg.setShape(GradientDrawable.OVAL);
        pg.setStroke(dp(2), 1728053247);
        this.preview.setBackgroundDrawable(pg);
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(dp(52), dp(52));
        plp.gravity = Gravity.CENTER;
        box.addView(this.preview, plp);
        header.addView(box, new LinearLayout.LayoutParams(-1, dp(130)));

        this.sizeLabel = new TextView(this);
        this.sizeLabel.setTextColor(ChatUi.MUTED);
        this.sizeLabel.setTextSize(13.0f);
        this.sizeLabel.setGravity(Gravity.CENTER);
        this.sizeLabel.setPadding(0, dp(10), 0, dp(4));
        header.addView(this.sizeLabel);

        SeekBar sb = new SeekBar(this);
        sb.setMax(Cfg.SIZE_MAX - Cfg.SIZE_MIN);
        int cur = Cfg.size(this);
        sb.setProgress(cur - Cfg.SIZE_MIN);
        sb.setPadding(dp(20), dp(6), dp(20), dp(6));
        updatePreview(cur);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                int size = p + Cfg.SIZE_MIN;
                updatePreview(size);
                if (fromUser) {
                    Cfg.setSize(SettingsActivity.this, size);
                    applyService();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                applyService();
            }
        });
        header.addView(sb, new LinearLayout.LayoutParams(-1, -2));

        TextView reset = new TextView(this);
        reset.setText("איפוס לגודל ברירת מחדל");
        reset.setTextColor(ChatUi.TXT);
        reset.setTextSize(13.0f);
        reset.setGravity(Gravity.CENTER);
        reset.setPadding(dp(14), dp(8), dp(14), dp(8));
        reset.setBackgroundDrawable(rr(ChatUi.SURF, dp(16)));
        reset.setClickable(true);
        reset.setFocusable(true);
        final SeekBar seek = sb;
        reset.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Cfg.setSize(SettingsActivity.this, Cfg.SIZE_DEF);
                seek.setProgress(Cfg.SIZE_DEF - Cfg.SIZE_MIN);
                updatePreview(Cfg.SIZE_DEF);
                applyService();
            }
        });
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-2, -2);
        rlp.gravity = Gravity.CENTER_HORIZONTAL;
        rlp.topMargin = dp(6);
        header.addView(reset, rlp);

        header.addView(title("איפה להציג את הכפתור"));
        RadioGroup rg = new RadioGroup(this);
        rg.setOrientation(RadioGroup.VERTICAL);
        String[] names = {"בדפדפנים בלבד (ברירת מחדל)", "בכל המכשיר, בכל אפליקציה", "רק באפליקציות שאבחר"};
        for (int i = 0; i < names.length; i++) {
            RadioButton rb = new RadioButton(this);
            rb.setId(100 + i);
            rb.setText(names[i]);
            rb.setTextColor(ChatUi.TXT);
            rb.setTextSize(15.0f);
            rb.setPadding(dp(8), dp(10), dp(8), dp(10));
            rg.addView(rb, new RadioGroup.LayoutParams(-1, -2));
        }
        rg.check(100 + this.mode);
        rg.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(RadioGroup g, int id) {
                SettingsActivity.this.mode = id - 100;
                Cfg.setMode(SettingsActivity.this, SettingsActivity.this.mode);
                updateAppsVisibility();
                applyService();
            }
        });
        header.addView(rg, new LinearLayout.LayoutParams(-1, -2));

        this.appsTitle = title("בחר אפליקציות");
        header.addView(this.appsTitle);

        // apps
        loadApps();
        this.adapter = new Adapter();
        ListView lv = new ListView(this);
        lv.setDivider(null);
        lv.setCacheColorHint(0);
        lv.setSelector(new android.graphics.drawable.ColorDrawable(0));
        lv.addHeaderView(header, null, false);
        lv.setAdapter(this.adapter);
        lv.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(android.widget.AdapterView<?> parent, View view, int position, long id) {
                int idx = position - 1;
                if (idx < 0 || idx >= items.size() || mode != Cfg.MODE_SELECTED) {
                    return;
                }
                String pkg = items.get(idx).pkg;
                if (selected.contains(pkg)) {
                    selected.remove(pkg);
                } else {
                    selected.add(pkg);
                }
                Cfg.setApps(SettingsActivity.this, selected);
                adapter.notifyDataSetChanged();
                applyService();
            }
        });
        root.addView(lv, new LinearLayout.LayoutParams(-1, 0, 1.0f));
        setContentView(root);
        updateAppsVisibility();
    }

    private void loadApps() {
        PackageManager pm = getPackageManager();
        Intent i = new Intent(Intent.ACTION_MAIN);
        i.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> list = pm.queryIntentActivities(i, 0);
        Set<String> seen = new HashSet<String>();
        for (ResolveInfo ri : list) {
            ApplicationInfo ai = ri.activityInfo.applicationInfo;
            if (ai.packageName.equals(getPackageName()) || !seen.add(ai.packageName)) {
                continue;
            }
            AppItem it = new AppItem();
            it.pkg = ai.packageName;
            CharSequence l = ri.loadLabel(pm);
            it.label = l == null ? ai.packageName : l.toString();
            it.icon = ri.loadIcon(pm);
            this.items.add(it);
        }
        Collections.sort(this.items, new Comparator<AppItem>() {
            @Override
            public int compare(AppItem a, AppItem b) {
                return a.label.compareToIgnoreCase(b.label);
            }
        });
    }

    private class Adapter extends BaseAdapter {
        @Override
        public int getCount() {
            return mode == Cfg.MODE_SELECTED ? items.size() : 0;
        }

        @Override
        public Object getItem(int p) {
            return items.get(p);
        }

        @Override
        public long getItemId(int p) {
            return p;
        }

        @Override
        public View getView(int p, View convert, ViewGroup parent) {
            LinearLayout row;
            ImageView iv;
            TextView tv;
            CheckBox cb;
            if (convert == null) {
                row = new LinearLayout(SettingsActivity.this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(18), dp(8), dp(18), dp(8));
                iv = new ImageView(SettingsActivity.this);
                iv.setId(1);
                row.addView(iv, new LinearLayout.LayoutParams(dp(36), dp(36)));
                tv = new TextView(SettingsActivity.this);
                tv.setId(2);
                tv.setTextColor(ChatUi.TXT);
                tv.setTextSize(15.0f);
                LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -2, 1.0f);
                tlp.leftMargin = dp(12);
                tlp.rightMargin = dp(12);
                row.addView(tv, tlp);
                cb = new CheckBox(SettingsActivity.this);
                cb.setId(3);
                cb.setClickable(false);
                cb.setFocusable(false);
                row.addView(cb, new LinearLayout.LayoutParams(-2, -2));
                convert = row;
            }
            iv = (ImageView) convert.findViewById(1);
            tv = (TextView) convert.findViewById(2);
            cb = (CheckBox) convert.findViewById(3);
            AppItem it = items.get(p);
            iv.setImageDrawable(it.icon);
            tv.setText(it.label);
            cb.setChecked(selected.contains(it.pkg));
            return convert;
        }
    }
}