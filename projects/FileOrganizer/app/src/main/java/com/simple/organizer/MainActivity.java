package com.simple.organizer;

import android.animation.*;
import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.os.AsyncTask;
import android.os.Bundle;
import android.os.Environment;
import android.view.Gravity;
import android.view.View;
import android.view.animation.*;
import android.widget.*;
import java.io.*;
import java.util.*;

public class MainActivity extends Activity {
    static final String[] CATS = {"כל השירים", "כל הסרטונים", "כל התמונות", "כל המסמכים", "כל האפליקציות", "אחר"};
    static final String[] ICONS = {"🎵", "🎬", "🖼", "📄", "📦", "📁"};
    static final String[][] EXT = {
        {"mp3","wav","m4a","aac","ogg","flac","wma","amr","opus","mid"},
        {"mp4","3gp","mkv","avi","mov","wmv","flv","webm","mpg","mpeg"},
        {"jpg","jpeg","png","gif","bmp","webp"},
        {"pdf","doc","docx","xls","xlsx","ppt","pptx","txt","vcf","zip","rar","epub","csv"},
        {"apk"}};

    static class Item { File f; int cat; String sub;
        Item(File f, int cat, String sub) { this.f = f; this.cat = cat; this.sub = sub; } }

    TextView status, pathTv;
    Button scanBtn, goBtn;
    CheckBox moveBox;
    LinearLayout list, card;
    ProgressBar bar;
    ObjectAnimator pulse;
    List<Item> items = new ArrayList<Item>();
    int[] counts = new int[CATS.length];
    int folderCount;
    File dest;

    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    GradientDrawable shape(int c, int r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(c); g.setCornerRadius(dp(r)); return g;
    }

    Button makeBtn(String t, int c) {
        Button b = new Button(this);
        b.setText(t); b.setTextColor(Color.WHITE); b.setTextSize(18);
        b.setTypeface(Typeface.DEFAULT_BOLD); b.setAllCaps(false);
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed}, shape(c & 0xFFBBBBBB | 0xFF000000, 16));
        GradientDrawable f = shape(c, 16); f.setStroke(dp(3), Color.WHITE);
        s.addState(new int[]{android.R.attr.state_focused}, f);
        s.addState(new int[]{}, shape(c, 16));
        b.setBackgroundDrawable(s);
        b.setOnTouchListener(new View.OnTouchListener() {
            public boolean onTouch(View v, android.view.MotionEvent e) {
                if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) v.animate().scaleX(0.95f).scaleY(0.95f).setDuration(80).start();
                else if (e.getAction() == android.view.MotionEvent.ACTION_UP || e.getAction() == android.view.MotionEvent.ACTION_CANCEL)
                    v.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
                return false;
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(54));
        lp.topMargin = dp(10); b.setLayoutParams(lp);
        return b;
    }

    TextView tv(String t, int size, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(t); v.setTextSize(size); v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }

    void popIn(View v, long delay) {
        v.setAlpha(0f); v.setTranslationY(dp(28));
        v.animate().alpha(1f).translationY(0).setStartDelay(delay).setDuration(380)
            .setInterpolator(new DecelerateInterpolator()).start();
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0xFF1A237E, 0xFF4527A0, 0xFF00897B});
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundDrawable(bg); sv.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(24), dp(18), dp(24));
        sv.addView(root);

        TextView title = tv("🗂 מסדר קבצים", 30, Color.WHITE, true);
        title.setGravity(Gravity.CENTER);
        TextView sub = tv("כל קובץ במקום שלו", 15, 0xCCFFFFFF, false);
        sub.setGravity(Gravity.CENTER);
        root.addView(title); root.addView(sub);

        card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundDrawable(shape(0xEEFFFFFF, 20));
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1, -2);
        cl.topMargin = dp(18); card.setLayoutParams(cl);
        status = tv("לחץ על \"סרוק\" כדי להתחיל", 17, 0xFF263238, true);
        list = new LinearLayout(this); list.setOrientation(LinearLayout.VERTICAL);
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(1000); bar.setVisibility(View.GONE);
        pathTv = tv("", 12, 0xFF607D8B, false);
        card.addView(status); card.addView(list);
        card.addView(bar, new LinearLayout.LayoutParams(-1, dp(14)));
        card.addView(pathTv);
        root.addView(card);

        moveBox = new CheckBox(this);
        moveBox.setText("העבר במקום להעתיק"); moveBox.setTextColor(Color.WHITE);
        LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(-2, -2);
        ml.topMargin = dp(14); moveBox.setLayoutParams(ml);
        scanBtn = makeBtn("🔍  סרוק", 0xFFFF7043);
        goBtn = makeBtn("🚀  אשר והתחל", 0xFF26A69A);
        goBtn.setEnabled(false); goBtn.setAlpha(0.45f);
        root.addView(moveBox); root.addView(scanBtn); root.addView(goBtn);
        setContentView(sv);

        popIn(title, 0); popIn(sub, 100); popIn(card, 200);
        popIn(moveBox, 300); popIn(scanBtn, 380); popIn(goBtn, 460);
        scanBtn.requestFocus();

        scanBtn.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { new ScanTask().execute(); } });
        goBtn.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { new RunTask().execute(moveBox.isChecked()); } });
    }

    void startPulse() {
        pulse = ObjectAnimator.ofFloat(status, "alpha", 1f, 0.3f);
        pulse.setDuration(600); pulse.setRepeatCount(ValueAnimator.INFINITE);
        pulse.setRepeatMode(ValueAnimator.REVERSE); pulse.start();
    }
    void stopPulse() { if (pulse != null) pulse.cancel(); status.setAlpha(1f); }

    void setGo(boolean on) { goBtn.setEnabled(on); goBtn.animate().alpha(on ? 1f : 0.45f).setDuration(250).start(); }

    View row(int i) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL); r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(7), 0, dp(7));
        TextView ic = tv(ICONS[i], 24, Color.BLACK, false);
        TextView nm = tv("  " + CATS[i], 17, 0xFF37474F, false);
        nm.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        TextView ct = tv("0", 17, 0xFF00897B, true);
        r.addView(ic); r.addView(nm); r.addView(ct);
        final TextView target = ct; final int end = counts[i];
        ValueAnimator va = ValueAnimator.ofInt(0, end);
        va.setDuration(700); va.setStartDelay(i * 90L);
        va.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator a) { target.setText(String.valueOf(a.getAnimatedValue())); } });
        va.start();
        popIn(r, i * 90L);
        return r;
    }

    List<File> roots() {
        Set<File> s = new LinkedHashSet<File>();
        s.add(Environment.getExternalStorageDirectory());
        for (File x : getExternalFilesDirs(null)) {
            if (x == null) continue;
            String p = x.getAbsolutePath();
            int i = p.indexOf("/Android/data");
            if (i > 0) s.add(new File(p.substring(0, i)));
        }
        return new ArrayList<File>(s);
    }

    int category(String name) {
        int d = name.lastIndexOf('.');
        if (d < 0) return CATS.length - 1;
        String e = name.substring(d + 1).toLowerCase();
        for (int i = 0; i < EXT.length; i++) for (String x : EXT[i]) if (x.equals(e)) return i;
        return CATS.length - 1;
    }

    void walk(File dir, File root) {
        File[] fs = dir.listFiles();
        if (fs == null) return;
        for (File f : fs) {
            String n = f.getName();
            if (n.startsWith(".")) continue;
            if (f.isDirectory()) {
                if (n.equals("Android") || f.equals(dest)) continue;
                walk(f, root);
            } else if (f.isFile()) {
                items.add(new Item(f, category(n), dir.equals(root) ? null : dir.getName()));
            }
        }
    }

    File unique(File dir, String name) {
        File t = new File(dir, name);
        if (!t.exists()) return t;
        int d = name.lastIndexOf('.');
        String base = d > 0 ? name.substring(0, d) : name, ext = d > 0 ? name.substring(d) : "";
        for (int i = 2; ; i++) { t = new File(dir, base + " (" + i + ")" + ext); if (!t.exists()) return t; }
    }

    boolean copy(File a, File b) {
        try {
            InputStream in = new FileInputStream(a); OutputStream o = new FileOutputStream(b);
            byte[] buf = new byte[65536]; int n;
            while ((n = in.read(buf)) > 0) o.write(buf, 0, n);
            in.close(); o.close(); return true;
        } catch (Exception e) { return false; }
    }

    class ScanTask extends AsyncTask<Void, Void, Void> {
        protected void onPreExecute() {
            list.removeAllViews(); bar.setVisibility(View.GONE); pathTv.setText("");
            status.setText("סורק את הקבצים..."); startPulse();
            setGo(false); scanBtn.setEnabled(false);
        }
        protected Void doInBackground(Void... p) {
            List<File> r = roots();
            dest = new File(r.get(r.size() - 1), "מסודר");
            items.clear(); Arrays.fill(counts, 0);
            for (File f : r) walk(f, f);
            Set<String> folders = new HashSet<String>();
            for (Item i : items) { counts[i.cat]++; if (i.sub != null) folders.add(CATS[i.cat] + "/" + i.sub); }
            folderCount = folders.size();
            return null;
        }
        protected void onPostExecute(Void v) {
            stopPulse(); scanBtn.setEnabled(true);
            status.setText("נמצאו " + items.size() + " קבצים • " + folderCount + " תיקיות");
            for (int i = 0; i < CATS.length; i++) list.addView(row(i));
            pathTv.setText("יעד: " + dest.getAbsolutePath());
            setGo(!items.isEmpty());
        }
    }

    class RunTask extends AsyncTask<Boolean, Integer, String> {
        int cur = 0;
        protected void onPreExecute() {
            setGo(false); scanBtn.setEnabled(false);
            bar.setProgress(0); bar.setVisibility(View.VISIBLE);
            status.setText("מסדר..."); startPulse();
        }
        protected String doInBackground(Boolean... p) {
            boolean move = p[0]; int ok = 0, fail = 0, k = 0, total = Math.max(1, items.size());
            for (Item i : items) {
                File td = new File(dest, CATS[i.cat]);
                if (i.sub != null) td = new File(td, i.sub);
                td.mkdirs();
                File t = unique(td, i.f.getName());
                boolean done = move ? (i.f.renameTo(t) || (copy(i.f, t) && i.f.delete())) : copy(i.f, t);
                if (done) ok++; else fail++;
                if (++k % 5 == 0 || k == total) publishProgress(k * 1000 / total, k);
            }
            return ok + "|" + fail;
        }
        protected void onProgressUpdate(Integer... v) {
            ObjectAnimator.ofInt(bar, "progress", bar.getProgress(), v[0]).setDuration(250).start();
            status.setText("מסדר " + v[1] + " / " + items.size());
        }
        protected void onPostExecute(String r) {
            stopPulse(); scanBtn.setEnabled(true);
            String[] a = r.split("\\|");
            ObjectAnimator.ofInt(bar, "progress", bar.getProgress(), 1000).setDuration(250).start();
            list.removeAllViews();
            TextView ok = tv("✅", 64, Color.BLACK, false);
            ok.setGravity(Gravity.CENTER);
            ok.setScaleX(0f); ok.setScaleY(0f);
            ok.animate().scaleX(1f).scaleY(1f).setDuration(600).setInterpolator(new OvershootInterpolator(2f)).start();
            list.addView(ok);
            status.setText("הסתיים! הצליחו: " + a[0] + " • נכשלו: " + a[1]);
        }
    }
}