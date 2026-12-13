package com.expert.tagger;

import android.accessibilityservice.AccessibilityService;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class TaggerService extends AccessibilityService {
    private static final String TARGET = "mitmachim.top";
    private static final String PREFIX = "מבקש עזרה מ: ";

    private WindowManager wm;
    private View fab, panel;
    private long lastRefreshTry;

    @Override protected void onServiceConnected() {
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
    }

    @Override public void onInterrupt() {}

    @Override public boolean onUnbind(android.content.Intent i) {
        hideAll();
        return super.onUnbind(i);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || e.getPackageName() == null) return;
        String p = e.getPackageName().toString();
        if (p.equals(getPackageName())) return;
        if (TARGET.equals(p)) {
            showFab();
            if (Store.stale(this) && System.currentTimeMillis() - lastRefreshTry > 30 * 60 * 1000L) {
                lastRefreshTry = System.currentTimeMillis();
                Fetcher.run(this, false, null);
            }
        } else if (!p.equals("com.android.systemui") && !isIme(e)) {
            hideAll();
        }
    }

    private boolean isIme(AccessibilityEvent e) {
        try {
            AccessibilityNodeInfo s = e.getSource();
            if (s == null) return false;
            AccessibilityWindowInfo w = s.getWindow();
            return w != null && w.getType() == AccessibilityWindowInfo.TYPE_INPUT_METHOD;
        } catch (Exception ex) {
            return false;
        }
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private WindowManager.LayoutParams lp(int w, int h, int gravity) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, h,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT);
        p.gravity = gravity;
        return p;
    }

    private void showFab() {
        if (fab != null || wm == null) return;
        TextView t = new TextView(this);
        t.setText("@");
        t.setTextColor(Color.WHITE);
        t.setTextSize(22);
        t.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(0xE61E88E5);
        t.setBackground(g);
        t.setOnClickListener(v -> openPanel());
        fab = t;
        try {
            WindowManager.LayoutParams p = lp(dp(48), dp(48), Gravity.LEFT | Gravity.CENTER_VERTICAL);
            p.x = dp(4);
            wm.addView(fab, p);
        } catch (Exception ex) {
            fab = null;
        }
    }

    private void hideAll() {
        closePanel();
        if (fab != null && wm != null) {
            try { wm.removeView(fab); } catch (Exception ignored) {}
        }
        fab = null;
    }

    private void closePanel() {
        if (panel != null && wm != null) {
            try { wm.removeView(panel); } catch (Exception ignored) {}
        }
        panel = null;
    }

    /* ---------------- עץ הנגישות ---------------- */

    private void walk(AccessibilityNodeInfo n, List<AccessibilityNodeInfo> out, int depth) {
        if (n == null || depth > 60) return;
        out.add(n);
        for (int i = 0; i < n.getChildCount(); i++) walk(n.getChild(i), out, depth + 1);
    }

    private AccessibilityNodeInfo targetRoot() {
        AccessibilityNodeInfo r = getRootInActiveWindow();
        return (r != null && r.getPackageName() != null && TARGET.contentEquals(r.getPackageName())) ? r : null;
    }

    private AccessibilityNodeInfo findBody(List<AccessibilityNodeInfo> nodes) {
        AccessibilityNodeInfo multi = null, focused = null, last = null;
        for (AccessibilityNodeInfo n : nodes) {
            if (!n.isEditable()) continue;
            last = n;
            if (n.isFocused()) focused = n;
            if (n.isMultiLine()) multi = n;
        }
        if (multi != null) return multi;
        return focused != null ? focused : last;
    }

    /* ---------------- חלון הבחירה ---------------- */

    private static final class Cat { int cid; String name; List<String> experts = new ArrayList<>(); }

    private void openPanel() {
        if (panel != null) { closePanel(); return; }
        AccessibilityNodeInfo root = targetRoot();
        if (root == null) { toast("פתח את חלון כתיבת הנושא באפליקציה"); return; }
        JSONObject cache = Store.get(this);
        if (cache == null) { toast("אין נתונים – פתח את אפליקציית התוסף והתחבר לפורום"); return; }

        final List<Cat> cats = new ArrayList<>();
        final Map<Integer, Integer> parentOf = new HashMap<>();
        final Map<String, Integer> byNorm = new HashMap<>();
        try {
            JSONArray all = cache.getJSONArray("cats");
            for (int i = 0; i < all.length(); i++) {
                JSONObject c = all.getJSONObject(i);
                parentOf.put(c.getInt("cid"), c.optInt("parentCid"));
                byNorm.put(Store.norm(c.optString("name")), c.getInt("cid"));
            }
            JSONObject by = cache.getJSONObject("byCid");
            JSONArray names = by.names();
            for (int i = 0; names != null && i < names.length(); i++) {
                String k = names.getString(i);
                JSONObject o = by.getJSONObject(k);
                JSONArray ex = o.getJSONArray("experts");
                if (ex.length() == 0) continue;
                Cat c = new Cat();
                c.cid = Integer.parseInt(k);
                c.name = Store.clean(o.optString("name"));
                for (int j = 0; j < ex.length(); j++) c.experts.add(ex.getString(j));
                cats.add(c);
            }
        } catch (Exception ex) {
            toast("שגיאה בנתונים – רענן באפליקציה");
            return;
        }
        if (cats.isEmpty()) { toast("אין מומחים בנתונים – רענן באפליקציה"); return; }
        Collections.sort(cats, new Comparator<Cat>() {
            @Override public int compare(Cat a, Cat b) { return a.name.compareTo(b.name); }
        });

        // זיהוי הקטגוריה שנבחרה: טקסט גלוי שזהה בדיוק לשם קטגוריה (רק אם חד-משמעי)
        List<AccessibilityNodeInfo> nodes = new ArrayList<>();
        walk(root, nodes, 0);
        java.util.Set<Integer> found = new java.util.HashSet<>();
        for (AccessibilityNodeInfo n : nodes) {
            CharSequence t = n.getText() != null ? n.getText() : n.getContentDescription();
            if (t == null || !n.isVisibleToUser()) continue;
            Integer cid = byNorm.get(Store.norm(t.toString()));
            if (cid != null) found.add(cid);
        }
        int preselect = 0;   // 0 = "בחר קטגוריה"
        if (found.size() == 1) {
            Integer c = found.iterator().next();
            while (c != null && c != 0) {
                for (int i = 0; i < cats.size(); i++) if (cats.get(i).cid == c) { preselect = i + 1; break; }
                if (preselect != 0) break;
                c = parentOf.get(c);
            }
        }

        final LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.setBackgroundColor(Color.WHITE);
        int pd = dp(12);
        box.setPadding(pd, pd, pd, pd);

        TextView title = new TextView(this);
        title.setText("תיוג מומחים");
        title.setTextSize(18);
        title.setTextColor(Color.BLACK);
        box.addView(title);

        List<String> labels = new ArrayList<>();
        labels.add("— בחר קטגוריה —");
        for (Cat c : cats) labels.add(c.name + " (" + c.experts.size() + ")");
        final Spinner sp = new Spinner(this);
        sp.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, labels));
        box.addView(sp);

        final TextView counter = new TextView(this);
        counter.setTextColor(Color.DKGRAY);
        box.addView(counter);

        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        ScrollView sv = new ScrollView(this);
        sv.addView(list);
        DisplayMetrics dm = getResources().getDisplayMetrics();
        box.addView(sv, new LinearLayout.LayoutParams(-1, (int) (dm.heightPixels * 0.38)));

        final List<CheckBox> checks = new ArrayList<>();
        final Runnable upd = new Runnable() {
            @Override public void run() {
                int n = 0;
                for (CheckBox c : checks) if (c.isChecked()) n++;
                counter.setText("נבחרו " + n + " מתוך " + checks.size());
            }
        };
        sp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                list.removeAllViews();
                checks.clear();
                if (pos > 0) {
                    for (String slug : cats.get(pos - 1).experts) {
                        CheckBox cb = new CheckBox(TaggerService.this);
                        cb.setText("@" + slug);
                        cb.setChecked(true);
                        cb.setTextDirection(View.TEXT_DIRECTION_RTL);
                        cb.setOnCheckedChangeListener((b, c) -> upd.run());
                        checks.add(cb);
                        list.addView(cb);
                    }
                }
                upd.run();
            }
            @Override public void onNothingSelected(AdapterView<?> p) {}
        });
        sp.setSelection(preselect);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Button add = new Button(this);
        add.setText("הוסף לפוסט");
        Button all = new Button(this);
        all.setText("הכל/כלום");
        Button close = new Button(this);
        close.setText("סגור");
        row.addView(add, new LinearLayout.LayoutParams(0, -2, 2f));
        row.addView(all, new LinearLayout.LayoutParams(0, -2, 1.3f));
        row.addView(close, new LinearLayout.LayoutParams(0, -2, 1f));
        box.addView(row);

        close.setOnClickListener(v -> closePanel());
        all.setOnClickListener(v -> {
            boolean any = false;
            for (CheckBox c : checks) if (c.isChecked()) any = true;
            for (CheckBox c : checks) c.setChecked(!any);
        });
        add.setOnClickListener(v -> {
            List<String> slugs = new ArrayList<>();
            for (CheckBox c : checks) if (c.isChecked()) slugs.add(c.getText().toString());
            if (slugs.isEmpty()) { toast("לא נבחרו מומחים"); return; }
            if (insert(slugs)) closePanel();
        });

        panel = box;
        try {
            wm.addView(panel, lp(-1, -2, Gravity.BOTTOM));
        } catch (Exception ex) {
            panel = null;
        }
    }

    /** מוסיף בסוף הפוסט:  שורה ריקה, ||מבקש עזרה מ: @a @b||, שורה ריקה */
    private boolean insert(List<String> mentions) {
        StringBuilder m = new StringBuilder();
        for (String s : mentions) { if (m.length() > 0) m.append(' '); m.append(s); }
        String block = "||" + PREFIX + m + "||\n\n";

        AccessibilityNodeInfo root = targetRoot();
        if (root == null) { toast("חזור לאפליקציית הפורום ונסה שוב"); return false; }
        List<AccessibilityNodeInfo> nodes = new ArrayList<>();
        walk(root, nodes, 0);
        AccessibilityNodeInfo body = findBody(nodes);
        if (body != null) {
            String base = "";
            CharSequence t = body.getText();
            boolean hint = Build.VERSION.SDK_INT >= 26 && body.isShowingHintText();
            if (t != null && !hint) base = t.toString().replaceAll("\\s+$", "");
            String full = (base.isEmpty() ? "" : base + "\n\n") + block;
            Bundle a = new Bundle();
            a.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, full);
            if (body.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, a)) {
                toast("התיוג נוסף ✓");
                return true;
            }
        }
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("tags", "\n\n" + block));
        toast("לא הצלחתי להכניס אוטומטית – הועתק ללוח, הדבק בסוף הפוסט");
        return true;
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}