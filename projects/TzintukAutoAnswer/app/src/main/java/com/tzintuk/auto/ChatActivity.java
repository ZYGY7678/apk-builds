package com.tzintuk.auto;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaMetadataRetriever;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;

public class ChatActivity extends Activity {
    private ListView lv;
    private BaseAdapter ad;
    private final ArrayList<File> files = new ArrayList<File>();
    private final HashMap<String, Integer> durs = new HashMap<String, Integer>();
    private final Handler h = new Handler();
    private MediaPlayer mp;
    private int playing = -1;
    private final SimpleDateFormat tf = new SimpleDateFormat("HH:mm", Locale.US);
    private final SimpleDateFormat df = new SimpleDateFormat("dd/MM/yyyy", Locale.US);

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setTitle("הודעות מוקלטות");
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFFECE5DD);
        lv = new ListView(this);
        lv.setDivider(null);
        lv.setDividerHeight(0);
        lv.setCacheColorHint(0);
        lv.setSelector(new ColorDrawable(0x3300796B));
        lv.setPadding(dp(8), dp(8), dp(8), dp(8));
        lv.setClipToPadding(false);
        TextView empty = new TextView(this);
        empty.setText("אין הודעות מוקלטות עדיין");
        empty.setGravity(Gravity.CENTER);
        root.addView(lv, new FrameLayout.LayoutParams(-1, -1));
        root.addView(empty, new FrameLayout.LayoutParams(-1, -1));
        lv.setEmptyView(empty);

        ad = new BaseAdapter() {
            public int getCount() { return files.size(); }
            public Object getItem(int p) { return files.get(p); }
            public long getItemId(int p) { return p; }
            public View getView(int p, View cv, ViewGroup parent) { return bubble(p); }
        };
        lv.setAdapter(ad);
        lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> a, View v, int p, long id) { toggle(p); }
        });
        lv.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            public boolean onItemLongClick(AdapterView<?> a, View v, int p, long id) { confirmDelete(p); return true; }
        });
        setContentView(root);
        load();
    }

    private void load() {
        files.clear();
        File[] fs = Recorder.dir(this).listFiles();
        if (fs != null) {
            for (File f : fs) if (f.getName().endsWith(".m4a")) files.add(f);
            Collections_sort();
        }
        ad.notifyDataSetChanged();
        if (files.size() > 0) lv.setSelection(files.size() - 1);
    }

    private void Collections_sort() {
        File[] arr = files.toArray(new File[0]);
        Arrays.sort(arr, new Comparator<File>() {
            public int compare(File a, File c) { return Long.valueOf(a.lastModified()).compareTo(c.lastModified()); }
        });
        files.clear();
        files.addAll(Arrays.asList(arr));
    }

    private int dur(File f) {
        Integer d = durs.get(f.getName());
        if (d == null) {
            try {
                MediaMetadataRetriever m = new MediaMetadataRetriever();
                m.setDataSource(f.getAbsolutePath());
                d = Integer.parseInt(m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
                m.release();
            } catch (Exception e) { d = 0; }
            durs.put(f.getName(), d);
        }
        return d;
    }

    private String mmss(int ms) {
        int s = ms / 1000;
        return String.format(Locale.US, "%d:%02d", s / 60, s % 60);
    }

    private GradientDrawable round(int color, int r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(r));
        return g;
    }

    private View bubble(int p) {
        File f = files.get(p);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);

        boolean showDate = p == 0 || !df.format(new Date(files.get(p - 1).lastModified()))
                .equals(df.format(new Date(f.lastModified())));
        if (showDate) {
            TextView d = new TextView(this);
            d.setText(df.format(new Date(f.lastModified())));
            d.setTextSize(12);
            d.setTextColor(0xFF555555);
            d.setPadding(dp(10), dp(3), dp(10), dp(3));
            d.setBackgroundDrawable(round(0xFFD9EEF7, 8));
            LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-2, -2);
            dl.gravity = Gravity.CENTER_HORIZONTAL;
            dl.topMargin = dp(8);
            dl.bottomMargin = dp(4);
            row.addView(d, dl);
        }

        LinearLayout bub = new LinearLayout(this);
        bub.setOrientation(LinearLayout.VERTICAL);
        bub.setPadding(dp(10), dp(6), dp(10), dp(4));
        bub.setBackgroundDrawable(round(0xFFFFFFFF, 12));

        TextView who = new TextView(this);
        who.setText(Recorder.senderName(this, f));
        who.setTypeface(Typeface.DEFAULT_BOLD);
        who.setTextColor(0xFF00796B);
        who.setTextSize(14);
        bub.addView(who);

        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_VERTICAL);
        TextView play = new TextView(this);
        play.setText(playing == p ? "⏸" : "▶");
        play.setTextSize(24);
        play.setTextColor(0xFF00796B);
        line.addView(play);
        ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100);
        int total = dur(f);
        int cur = 0;
        if (playing == p && mp != null) {
            try {
                cur = mp.getCurrentPosition();
                if (mp.getDuration() > 0) pb.setProgress(cur * 100 / mp.getDuration());
            } catch (Exception ignored) {}
        }
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(dp(130), dp(8));
        pl.leftMargin = dp(8);
        pl.rightMargin = dp(8);
        line.addView(pb, pl);
        TextView dt = new TextView(this);
        dt.setText(playing == p ? mmss(cur) + " / " + mmss(total) : mmss(total));
        dt.setTextSize(12);
        dt.setTextColor(0xFF555555);
        line.addView(dt);
        bub.addView(line);

        TextView tm = new TextView(this);
        tm.setText(tf.format(new Date(f.lastModified())));
        tm.setTextSize(11);
        tm.setTextColor(0xFF888888);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
        tl.gravity = Gravity.LEFT;
        bub.addView(tm, tl);

        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-2, -2);
        bl.gravity = Gravity.RIGHT;
        bl.topMargin = dp(3);
        bl.bottomMargin = dp(3);
        row.addView(bub, bl);
        return row;
    }

    private void toggle(int p) {
        boolean same = playing == p;
        stopPlayback();
        if (same) return;
        try {
            mp = new MediaPlayer();
            mp.setDataSource(files.get(p).getAbsolutePath());
            mp.prepare();
            mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                public void onCompletion(MediaPlayer m) { stopPlayback(); }
            });
            mp.start();
            playing = p;
            h.post(tick);
        } catch (Exception e) {
            stopPlayback();
        }
        ad.notifyDataSetChanged();
    }

    private final Runnable tick = new Runnable() {
        public void run() {
            if (mp != null && playing >= 0) {
                ad.notifyDataSetChanged();
                h.postDelayed(this, 300);
            }
        }
    };

    private void stopPlayback() {
        h.removeCallbacks(tick);
        if (mp != null) {
            try { mp.stop(); } catch (Exception ignored) {}
            try { mp.release(); } catch (Exception ignored) {}
            mp = null;
        }
        playing = -1;
        ad.notifyDataSetChanged();
    }

    private void confirmDelete(final int p) {
        new AlertDialog.Builder(this)
                .setMessage("למחוק את ההודעה?")
                .setPositiveButton("מחק", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        stopPlayback();
                        files.get(p).delete();
                        load();
                    }
                })
                .setNegativeButton("ביטול", null)
                .show();
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopPlayback();
    }
}