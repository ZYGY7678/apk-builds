package com.example.navmaps;

import android.app.Activity;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** מסך הקלטת הוראות הניווט הבסיסיות. נבנה בקוד, מתאים גם למקשים. */
public class RecordVoicesActivity extends Activity {
    private static final int[] MAX_SEC = {2, 3, 4, 6, 8};
    private static final int LOUD = 2500;      // סף עוצמה שנחשב דיבור
    private static final int QUIET_MS = 700;   // שתיקה אחרי דיבור שעוצרת את ההקלטה
    private boolean chain;                     // רצף "שמור והבא"

    private Ui.Pal pal;
    private ScrollView sv;
    private LinearLayout list;
    private final VoicePack.Player player = new VoicePack.Player();
    private final VoicePack.Recorder recorder = new VoicePack.Recorder();
    private final Handler handler = new Handler();
    private Ui.Dlg recDialog;
    private Runnable autoStop;
    private boolean intro = true;   // אנימציית כניסה רק בפעם הראשונה (לא אחרי כל הקלטה)

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        build();
    }

    @Override
    protected void onPause() {
        super.onPause();
        player.stop();
        stopTimer();
        recorder.cancel();
        if (recDialog != null && recDialog.isShowing()) recDialog.dismiss();
    }

    @Override
    public void finish() {
        super.finish();
        Ui.Anim.close(this);
    }

    private int dp(float v) { return Ui.dp(this, v); }

    private void refresh() {
        final int y = sv == null ? 0 : sv.getScrollY();
        intro = false;
        build();
        sv.post(new Runnable() { public void run() { sv.scrollTo(0, y); } });
    }

    private Ui.Dlg.Builder dialog() {
        return new Ui.Dlg.Builder(this, pal);
    }

    private void build() {
        pal = Ui.pal(this);
        getWindow().setBackgroundDrawable(new ColorDrawable(pal.bg));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(pal.bg);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout head = Ui.header(this, pal, "הקלטת הוראות קוליות");
        root.addView(head, new LinearLayout.LayoutParams(-1, -2));

        sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(12), dp(12), dp(12), dp(28));
        sv.addView(list, new ScrollView.LayoutParams(-1, -2));
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));

        // ----- כרטיס סיכום עם פס התקדמות -----
        int done = VoicePack.countRecorded(this), all = VoicePack.ALL.length;
        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setBackground(Ui.lifted(this, pal.card, 20, pal.stroke));
        info.setPadding(dp(16), dp(14), dp(16), dp(17));
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        Ui.Icon mic = new Ui.Icon(this, Ui.Icon.MIC, pal.accent);
        mic.setBackground(Ui.round(this, pal.chip, 20, 0));
        top.addView(mic, new LinearLayout.LayoutParams(dp(40), dp(40)));
        TextView cnt = new TextView(this);
        cnt.setText("הוקלטו " + done + " מתוך " + all);
        cnt.setTextSize(17.5f);
        cnt.setTypeface(Typeface.DEFAULT_BOLD);
        cnt.setTextColor(pal.text);
        cnt.setPadding(dp(12), 0, 0, 0);
        top.addView(cnt, new LinearLayout.LayoutParams(0, -2, 1f));
        info.addView(top, new LinearLayout.LayoutParams(-1, -2));
        Ui.Progress bar = new Ui.Progress(this, pal);
        bar.set(all == 0 ? 0f : done / (float) all, intro);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
        bp.topMargin = dp(12);
        info.addView(bar, bp);
        TextView hint = new TextView(this);
        hint.setText("לחץ על הוראה כדי להקליט, להשמיע או למחוק.\nאם חסרה הקלטה להוראה מסוימת, היא תוקרא בקול הרגיל של המכשיר.");
        hint.setTextSize(13.5f);
        hint.setTextColor(pal.sub);
        hint.setLineSpacing(0f, 1.1f);
        hint.setPadding(0, dp(10), 0, 0);
        info.addView(hint);
        list.addView(info, new LinearLayout.LayoutParams(-1, -2));

        String lastGroup = null;
        LinearLayout section = null;
        for (final VoicePack.Phrase p : VoicePack.ALL) {
            if (!p.group.equals(lastGroup)) {
                lastGroup = p.group;
                TextView h = new TextView(this);
                h.setText(p.group);
                h.setTextSize(13.5f);
                h.setTypeface(Typeface.DEFAULT_BOLD);
                h.setTextColor(pal.accent);
                h.setPadding(dp(10), dp(20), dp(10), dp(8));
                list.addView(h);
                section = new LinearLayout(this);
                section.setOrientation(LinearLayout.VERTICAL);
                section.setBackground(Ui.lifted(this, pal.card, 20, pal.stroke));
                section.setPadding(0, dp(4), 0, dp(7));
                list.addView(section, new LinearLayout.LayoutParams(-1, -2));
            }
            if (section.getChildCount() > 0) {
                View d = new View(this);
                d.setBackgroundColor(pal.stroke);
                LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-1, 1);
                dl.leftMargin = dp(16); dl.rightMargin = dp(16);
                section.addView(d, dl);
            }
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.HORIZONTAL);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(16), dp(13), dp(16), dp(13));
            r.setFocusable(true);
            r.setClickable(true);
            r.setBackground(Ui.stateBg(this, 0, pal.press, 16, 0));
            r.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { phraseMenu(p); } });
            Ui.Anim.press(r, 0.985f);
            TextView t = new TextView(this);
            t.setText(p.text);
            t.setTextSize(16.5f);
            t.setTextColor(pal.text);
            r.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
            boolean has = VoicePack.find(this, p.key) != null;
            LinearLayout chip = new LinearLayout(this);
            chip.setOrientation(LinearLayout.HORIZONTAL);
            chip.setGravity(Gravity.CENTER_VERTICAL);
            chip.setPadding(dp(has ? 8 : 12), dp(4), dp(12), dp(4));
            chip.setBackground(Ui.round(this, has ? Ui.alpha(pal.good, pal.dark ? 0x30 : 0x20) : pal.chip, 14, 0));
            if (has) {
                Ui.Icon ck = new Ui.Icon(this, Ui.Icon.CHECK, pal.good);
                chip.addView(ck, new LinearLayout.LayoutParams(dp(18), dp(18)));
            }
            TextView st = new TextView(this);
            st.setText(has ? "הוקלט" : "לא הוקלט");
            st.setTextSize(13);
            st.setTypeface(has ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            st.setTextColor(has ? pal.good : pal.sub);
            chip.addView(st);
            r.addView(chip);
            section.addView(r, new LinearLayout.LayoutParams(-1, -2));
        }
        setContentView(root);
        if (intro) {
            intro = false;
            Ui.Anim.enter(head, 0);
            Ui.Anim.enter(info, 60);
            if (list.getChildCount() > 2) Ui.Anim.enter(list.getChildAt(2), 110);
            if (list.getChildCount() > 3) Ui.Anim.enter(list.getChildAt(3), 160);
        }
    }

    private void phraseMenu(final VoicePack.Phrase p) {
        final boolean has = VoicePack.find(this, p.key) != null;
        final List<String> items = new ArrayList<String>();
        items.add("הקלט");
        if (has) { items.add("השמע"); items.add("מחק"); }
        dialog().setTitle(p.text)
                .setItems(items.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int i) {
                        if (i == 0) { chain = false; record(p, indexOf(p)); }
                        else if (i == 1) {
                            List<String> k = new ArrayList<String>();
                            k.add(p.key);
                            player.play(RecordVoicesActivity.this, k);
                        } else {
                            VoicePack.delete(RecordVoicesActivity.this, p.key);
                            refresh();
                        }
                    }
                }).show();
    }

    private int indexOf(VoicePack.Phrase p) {
        for (int i = 0; i < VoicePack.ALL.length; i++) if (VoicePack.ALL[i] == p) return i;
        return 0;
    }

    private void stopTimer() {
        if (autoStop != null) handler.removeCallbacks(autoStop);
        autoStop = null;
    }

    /** חלון הקלטה: ההקלטה מתחילה מיד; "שמור והבא" עובר להוראה הבאה בלי לחזור לרשימה. */
    private void record(final VoicePack.Phrase p, final int index) {
        player.stop();
        if (!recorder.start(this, p.key)) {
            Ui.snack(this, "לא ניתן להתחיל הקלטה (בדוק הרשאת מיקרופון)");
            return;
        }
        final boolean hasNext = index + 1 < VoicePack.ALL.length;
        final boolean auto = Prefs.b(this, Prefs.REC_AUTO, true);
        int mi = Prefs.i(this, Prefs.REC_MAX, 2);
        final int maxMs = MAX_SEC[mi < 0 || mi >= MAX_SEC.length ? 2 : mi] * 1000;

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(18), dp(4), dp(18), dp(6));
        final Ui.Wave wave = new Ui.Wave(this, pal);
        box.addView(wave, new LinearLayout.LayoutParams(-1, -2));
        TextView say = new TextView(this);
        say.setText("«" + p.text + "»");
        say.setTextSize(21);
        say.setTypeface(Typeface.DEFAULT_BOLD);
        say.setTextColor(pal.text);
        say.setGravity(Gravity.CENTER);
        box.addView(say, new LinearLayout.LayoutParams(-1, -2));
        TextView sub = new TextView(this);
        sub.setText((auto ? "ההקלטה נשמרת לבד כשתסיים לדבר (עד " : "ההקלטה נעצרת אחרי ") + (maxMs / 1000) + " שניות"
                + (auto ? ")." : "."));
        sub.setTextSize(13.5f);
        sub.setTextColor(pal.sub);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, dp(8), 0, dp(6));
        box.addView(sub, new LinearLayout.LayoutParams(-1, -2));

        Ui.Dlg.Builder b = dialog().setTitle("מקליט, דבר עכשיו").setView(box)
                .setCancelable(false)
                .setPositiveButton("שמור", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) { finishRecording(p, -1); }
                })
                .setNegativeButton("ביטול", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) { stopTimer(); recorder.cancel(); }
                });
        if (hasNext) {
            b.setNeutralButton("שמור והבא", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int w) { chain = true; finishRecording(p, index + 1); }
            });
        }
        recDialog = b.create();
        final Ui.Dlg dlgRef = recDialog;
        recDialog.show();
        final long t0 = SystemClock.uptimeMillis();
        autoStop = new Runnable() {
            boolean heard;
            long lastLoud;
            public void run() {
                if (recDialog != dlgRef || !dlgRef.isShowing()) return;
                long now = SystemClock.uptimeMillis();
                int amp = recorder.amplitude();
                wave.level(amp);
                wave.setProgress((now - t0) / (float) maxMs);
                if (amp > LOUD) { heard = true; lastLoud = now; }
                boolean quiet = auto && heard && now - lastLoud > QUIET_MS;
                if (quiet || now - t0 >= maxMs) {
                    dlgRef.dismiss();
                    finishRecording(p, chain && hasNext ? index + 1 : -1);
                    return;
                }
                handler.postDelayed(this, 80);
            }
        };
        handler.postDelayed(autoStop, 80);
    }

    private void finishRecording(VoicePack.Phrase p, int nextIndex) {
        stopTimer();
        boolean ok = recorder.stopAndSave(this, p.key);
        if (!ok) Ui.snack(this, "ההקלטה קצרה מדי או נכשלה, נסה שוב");
        refresh();
        if (ok && nextIndex >= 0 && nextIndex < VoicePack.ALL.length) record(VoicePack.ALL[nextIndex], nextIndex);
    }
}