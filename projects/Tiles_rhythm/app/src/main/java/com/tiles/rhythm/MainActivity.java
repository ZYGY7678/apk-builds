package com.tiles.rhythm;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.view.animation.AnimationSet;
import android.view.animation.LayoutAnimationController;
import android.view.animation.TranslateAnimation;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;

public class MainActivity extends Activity {
    private static class Entry {
        String name;
        String path;
        int builtin = -1;
        String id;
        boolean scan;
    }

    private static ArrayList<File> scanned; // cached between visits

    private final ArrayList<Entry> entries = new ArrayList<Entry>();
    private float d;
    private ListView list;
    private SongAdapter adapter;
    private TextView sub;
    private ObjectAnimator pulse;
    private boolean scanning;

    private int dp(float v) {
        return (int) (v * d + 0.5f);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        d = getResources().getDisplayMetrics().density;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundDrawable(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF0A0F24, 0xFF1A1038, 0xFF0B1320}));

        TextView title = new TextView(this);
        title.setText(R.string.app_name);
        title.setTextSize(34);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(0xFF00E5FF);
        title.setShadowLayer(dp(10), 0, 0, 0xFF00E5FF);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dp(14), 0, 0);
        root.addView(title);

        sub = new TextView(this);
        sub.setText(R.string.subtitle);
        sub.setTextSize(14);
        sub.setTextColor(0xFF8899AA);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, 0, 0, dp(8));
        root.addView(sub);

        pulse = ObjectAnimator.ofFloat(title, "alpha", 1f, 0.6f);
        pulse.setDuration(1300);
        pulse.setRepeatCount(ValueAnimator.INFINITE);
        pulse.setRepeatMode(ValueAnimator.REVERSE);
        pulse.start();

        buildEntries();
        list = new ListView(this);
        adapter = new SongAdapter();
        list.setAdapter(adapter);
        list.setDivider(new ColorDrawable(0));
        list.setDividerHeight(dp(8));
        list.setSelector(new ColorDrawable(0));
        list.setPadding(dp(10), dp(4), dp(10), dp(10));
        list.setClipToPadding(false);
        list.setVerticalScrollBarEnabled(false);
        list.setCacheColorHint(0);

        AnimationSet set = new AnimationSet(true);
        set.addAnimation(new AlphaAnimation(0f, 1f));
        set.addAnimation(new TranslateAnimation(
                Animation.RELATIVE_TO_SELF, 0f, Animation.RELATIVE_TO_SELF, 0f,
                Animation.RELATIVE_TO_SELF, 0.5f, Animation.RELATIVE_TO_SELF, 0f));
        set.setDuration(380);
        list.setLayoutAnimation(new LayoutAnimationController(set, 0.2f));

        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int pos, long id) {
                Entry e = entries.get(pos);
                if (e.scan) {
                    startScan();
                    return;
                }
                Intent i = new Intent(MainActivity.this, GameActivity.class);
                if (e.path != null) i.putExtra("path", e.path);
                else i.putExtra("builtin", e.builtin);
                startActivity(i);
                overridePendingTransition(R.anim.slide_up, R.anim.fade_out);
            }
        });
        root.addView(list, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);
        list.requestFocus();

        if (scanned == null) startScan();
    }

    private void buildEntries() {
        entries.clear();
        Entry s = new Entry();
        s.scan = true;
        entries.add(s);
        for (int i = 0; i < SongLibrary.count(); i++) {
            Entry e = new Entry();
            e.name = SongLibrary.NAMES[i];
            e.builtin = i;
            e.id = String.valueOf(i);
            entries.add(e);
        }
        if (scanned != null) {
            for (File f : scanned) {
                Entry e = new Entry();
                String n = f.getName();
                int dot = n.lastIndexOf('.');
                e.name = dot > 0 ? n.substring(0, dot) : n;
                e.path = f.getAbsolutePath();
                e.id = "f" + e.path.hashCode();
                entries.add(e);
            }
        }
    }

    private void startScan() {
        if (scanning) return;
        scanning = true;
        sub.setText("סורק את הכרטיס...");
        adapter.notifyDataSetChanged();
        new Thread(new Runnable() {
            @Override
            public void run() {
                ArrayList<File> r;
                try {
                    r = SongScanner.scan();
                } catch (Exception e) {
                    r = new ArrayList<File>();
                }
                final ArrayList<File> res = r;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        scanned = res;
                        scanning = false;
                        sub.setText(R.string.subtitle);
                        buildEntries();
                        adapter.notifyDataSetChanged();
                    }
                });
            }
        }).start();
    }

    @Override
    protected void onResume() {
        super.onResume();
        adapter.notifyDataSetChanged();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (pulse != null) pulse.cancel();
    }

    private StateListDrawable rowBackground() {
        GradientDrawable normal = new GradientDrawable();
        normal.setColor(0xFF141B34);
        normal.setCornerRadius(dp(14));
        normal.setStroke(dp(1), 0xFF26304F);

        GradientDrawable active = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xFF1B4A6E, 0xFF3A1F6E});
        active.setCornerRadius(dp(14));
        active.setStroke(dp(2), 0xFF00E5FF);

        StateListDrawable sl = new StateListDrawable();
        sl.addState(new int[]{android.R.attr.state_pressed}, active);
        sl.addState(new int[]{android.R.attr.state_selected}, active);
        sl.addState(new int[]{android.R.attr.state_focused}, active);
        sl.addState(new int[]{}, normal);
        return sl;
    }

    private static class Holder {
        TextView name;
        TextView sub;
        StarsView stars;
    }

    private class SongAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return entries.size();
        }

        @Override
        public Object getItem(int position) {
            return null;
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            Holder h;
            View row = convertView;
            if (row == null) {
                LinearLayout r = new LinearLayout(MainActivity.this);
                r.setOrientation(LinearLayout.HORIZONTAL);
                r.setGravity(Gravity.CENTER_VERTICAL);
                r.setPadding(dp(14), dp(12), dp(14), dp(12));
                r.setBackgroundDrawable(rowBackground());

                LinearLayout texts = new LinearLayout(MainActivity.this);
                texts.setOrientation(LinearLayout.VERTICAL);
                h = new Holder();
                h.name = new TextView(MainActivity.this);
                h.name.setTextSize(18);
                h.name.setTypeface(Typeface.DEFAULT_BOLD);
                h.sub = new TextView(MainActivity.this);
                h.sub.setTextSize(12);
                h.sub.setTextColor(0xFF8899AA);
                texts.addView(h.name);
                texts.addView(h.sub);
                r.addView(texts, new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

                h.stars = new StarsView(MainActivity.this, d);
                r.addView(h.stars, new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT));
                r.setTag(h);
                row = r;
            } else {
                h = (Holder) row.getTag();
            }
            Entry e = entries.get(position);
            if (e.scan) {
                h.name.setTextColor(0xFF00E5FF);
                h.name.setText(scanning ? "סורק..." : "סרוק את הכרטיס מחדש");
                h.sub.setText(scanned == null ? "" : "נמצאו " + scanned.size() + " קבצי MIDI");
                h.stars.setVisibility(View.GONE);
            } else {
                int best = Prefs.best(MainActivity.this, e.id);
                h.name.setTextColor(Color.WHITE);
                h.name.setText(e.name);
                h.sub.setText(best > 0 ? "שיא " + best : (e.path != null ? "מהכרטיס" : "מובנה"));
                h.stars.setVisibility(View.VISIBLE);
                h.stars.setStars(Prefs.stars(MainActivity.this, e.id));
            }
            return row;
        }
    }

    /** Three small stars (filled = earned). */
    static class StarsView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final float r;
        private int stars;

        StarsView(Context c, float density) {
            super(c);
            r = 9 * density;
        }

        void setStars(int s) {
            stars = s;
            invalidate();
        }

        @Override
        protected void onMeasure(int w, int h) {
            setMeasuredDimension((int) (r * 6 + r * 1.2f), (int) (r * 2));
        }

        @Override
        protected void onDraw(Canvas c) {
            p.setStyle(Paint.Style.FILL);
            for (int i = 0; i < 3; i++) {
                Fx.star(path, r + i * (r * 2.2f), r, r);
                p.setColor(i < stars ? 0xFFFFD740 : 0xFF2A3350);
                c.drawPath(path, p);
            }
        }
    }
}