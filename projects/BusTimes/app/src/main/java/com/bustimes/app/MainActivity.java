package com.bustimes.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import com.bustimes.app.data.Card;
import com.bustimes.app.data.Dat;
import com.bustimes.app.data.Places;
import com.bustimes.app.data.Planner;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import static com.bustimes.app.S.L;

/** Israel Bus Times - offline public transport timetables and journey planner. */
public class MainActivity extends Activity implements Gps.Callback {

    interface Job {
        Scr run() throws Exception;
    }

    interface TextCb {
        void got(String text);
    }

    /** A deferred action attached to a row or a soft key. */
    final class Act implements Runnable {
        final int code, a, b, c, d, e;
        final Object o;

        Act(int code, int a, int b, int c, int d, int e, Object o) {
            this.code = code;
            this.a = a;
            this.b = b;
            this.c = c;
            this.d = d;
            this.e = e;
            this.o = o;
        }

        public void run() {
            dispatch(this);
        }
    }

    // action codes
    static final int A_PLAN = 1, A_NEARBY = 2, A_FINDLINE = 3, A_FINDSTOP = 4, A_SETTINGS = 5, A_HELP = 6,
            A_FAV = 7, A_STATION = 8, A_TRIP = 9, A_LINES = 10, A_LINE = 11, A_TIMES = 12, A_STOPS = 13,
            A_NEAR = 14, A_JOURNEYS = 15, A_JOURNEY = 16, A_PICK = 17, A_PICK_GPS = 18, A_PICK_STOP = 19,
            A_PICK_PLACE = 20, A_PICK_LAST = 21, A_PICK_FAV = 22, A_SET_FROM_FIELD = 23, A_SET_TO_FIELD = 24,
            A_WHEN_PLAN = 25, A_SWAP = 26, A_SEARCH = 27, A_STOP_CHOSEN = 28, A_PLACE_CHOSEN = 29,
            A_NEAR_GPS = 30, A_NEAR_LAST = 31, A_NEAR_STOP = 32, A_NEAR_PLACE = 33, A_NEAR_FAV = 34,
            A_NEAR_MENU = 35, A_OPT_FAV_STOP = 36, A_OPT_WHEN = 37, A_OPT_FROM = 38, A_OPT_TO = 39,
            A_OPT_NEAR = 40, A_OPT_FAV_LINE = 41, A_OPT_VARIANT = 42, A_OPT_TIMES = 43, A_OPT_LINE_STOPS = 44,
            A_SET_TRANSFERS = 45, A_SET_WALK = 46, A_SET_LANG = 47, A_SET_FILE = 48, A_BROWSE = 49,
            A_OPEN_FILE = 50, A_EXIT = 51, A_NEAR_OTHER = 52, A_REFRESH = 53;

    // ---- data ----
    private Card card, mapCard;
    private Dat dat;
    private Planner planner;
    private Places places;
    private Prefs prefs;
    private int firstDay;

    // ---- views ----
    private LinearLayout root, header, bar;
    private TextView tTitle, tSub, tNote, softL, softR, busyView;
    private ListView list;
    private RowAdapter adapter;

    // ---- state ----
    private final ArrayList<Scr> stack = new ArrayList<Scr>();
    private Scr cur;
    private boolean busy;
    private volatile boolean jobCancel;
    private int todayIx, nowMin;
    private boolean whenNow = true;
    private int whenDay, whenMin;
    private boolean fromSet, toSet;
    private String fromName = "", toName = "";
    private int fromLat, fromLon, fromStop = -1, toLat, toLon, toStop = -1;
    private int pickFor;
    private Gps gps;
    private boolean gpsOk;
    private int gLat, gLon;
    private String browseDir = "";

    // =====================================================================
    // lifecycle
    // =====================================================================

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        S.EN = prefs.english;
        gps = new Gps(this, this);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
        buildUi();
        if (Build.VERSION.SDK_INT >= 23) {
            try {
                if (checkSelfPermission("android.permission.READ_EXTERNAL_STORAGE") != 0) {
                    requestPermissions(new String[]{"android.permission.READ_EXTERNAL_STORAGE"}, 1);
                }
            } catch (RuntimeException e) {
                // ignore
            }
        }
        startLoading();
    }

    @Override
    protected void onPause() {
        super.onPause();
        prefs.save();
        gps.stop();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (gpsWanted) gps.start();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        gps.stop();
        if (planner != null) planner.cancel = true;
        if (card != null) card.close();
        if (mapCard != null) mapCard.close();
    }

    private boolean gpsWanted;

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        if (code == 2 && results.length > 0 && results[0] == 0) {
            gpsWanted = true;
            gps.start();
        }
    }

    // =====================================================================
    // UI construction
    // =====================================================================

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void buildUi() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(RowAdapter.BG);
        applyDirection();

        header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setBackgroundColor(0xFF111A22);
        header.setPadding(dp(10), dp(6), dp(10), dp(6));
        tTitle = new TextView(this);
        tTitle.setTextSize(19);
        tTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tTitle.setTextColor(RowAdapter.TEXT);
        tTitle.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        tTitle.setSingleLine(true);
        tTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        tSub = new TextView(this);
        tSub.setTextSize(12);
        tSub.setTextColor(RowAdapter.SUB);
        tSub.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        tNote = new TextView(this);
        tNote.setTextSize(12);
        tNote.setTextColor(RowAdapter.NOTE);
        tNote.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        header.addView(tTitle);
        header.addView(tSub);
        header.addView(tNote);
        root.addView(header, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        FrameLayout mid = new FrameLayout(this);
        adapter = new RowAdapter(this);
        list = new ListView(this);
        list.setAdapter(adapter);
        list.setSelector(new ColorDrawable(RowAdapter.SELECT));
        list.setDivider(new ColorDrawable(0xFF1B232B));
        list.setDividerHeight(1);
        list.setCacheColorHint(Color.TRANSPARENT);
        list.setItemsCanFocus(false);
        list.setFocusable(true);
        list.setFocusableInTouchMode(true);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> p, View v, int pos, long id) {
                if (busy || cur == null || pos < 0 || pos >= cur.rows.size()) return;
                Row r = cur.rows.get(pos);
                if (r.click != null) r.click.run();
            }
        });
        mid.addView(list, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        busyView = new TextView(this);
        busyView.setTextSize(18);
        busyView.setTextColor(RowAdapter.TEXT);
        busyView.setGravity(Gravity.CENTER);
        busyView.setBackgroundColor(0xCC000000);
        busyView.setClickable(true);
        busyView.setVisibility(View.GONE);
        mid.addView(busyView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(mid, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        bar.setBackgroundColor(0xFF111A22);
        bar.setPadding(dp(10), dp(6), dp(10), dp(6));
        softL = new TextView(this);
        softR = new TextView(this);
        for (int i = 0; i < 2; i++) {
            TextView t = i == 0 ? softL : softR;
            t.setTextSize(15);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            t.setTextColor(RowAdapter.ACCENT);
            t.setSingleLine(true);
            t.setGravity(i == 0 ? Gravity.LEFT : Gravity.RIGHT);
            t.setPadding(0, dp(4), 0, dp(4));
            bar.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        softL.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                leftKey();
            }
        });
        softR.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                rightKey();
            }
        });
        root.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(root);
    }

    private void applyDirection() {
        root.setLayoutDirection(S.EN ? View.LAYOUT_DIRECTION_LTR : View.LAYOUT_DIRECTION_RTL);
    }

    private void showBusy(String text) {
        busyView.setText(text == null ? "" : text);
        busyView.setVisibility(text == null ? View.GONE : View.VISIBLE);
    }

    // =====================================================================
    // screen stack
    // =====================================================================

    private void render(Scr s) {
        cur = s;
        tTitle.setText(s.title == null ? "" : s.title);
        tSub.setText(s.sub == null ? "" : s.sub);
        tSub.setVisibility(s.sub == null ? View.GONE : View.VISIBLE);
        tNote.setText(s.note == null ? "" : s.note);
        tNote.setVisibility(s.note == null ? View.GONE : View.VISIBLE);
        softL.setText(s.softL != null ? s.softL : L("בחר", "Select"));
        softR.setText(s.softR != null ? s.softR : L("חזרה", "Back"));
        adapter.setRows(s.rows);
        int sel = Math.max(0, Math.min(s.sel, s.rows.size() - 1));
        while (sel < s.rows.size() - 1 && s.rows.get(sel).kind == Row.SECTION) sel++;
        list.requestFocus();
        list.setSelection(sel);
    }

    private void saveSel() {
        if (cur != null && list != null) {
            int p = list.getSelectedItemPosition();
            if (p >= 0) cur.sel = p;
        }
    }

    private void show(Scr s) {
        saveSel();
        stack.add(s);
        render(s);
    }

    private void replace(Scr s) {
        if (!stack.isEmpty()) stack.remove(stack.size() - 1);
        stack.add(s);
        render(s);
    }

    private void back() {
        if (stack.size() <= 1) {
            finish();
            return;
        }
        stack.remove(stack.size() - 1);
        render(stack.get(stack.size() - 1));
    }

    private void leftKey() {
        if (busy || cur == null) return;
        if (cur.left != null) {
            cur.left.run();
            return;
        }
        int p = list.getSelectedItemPosition();
        if (p >= 0 && p < cur.rows.size()) {
            Row r = cur.rows.get(p);
            if (r.click != null) r.click.run();
        }
    }

    private void rightKey() {
        if (busy) {
            jobCancel = true;
            if (planner != null) planner.cancel = true;
            if (places != null) places.cancel = true;
            return;
        }
        back();
    }

    @Override
    public void onBackPressed() {
        rightKey();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent ev) {
        if (ev.getAction() == KeyEvent.ACTION_DOWN && ev.getRepeatCount() == 0) {
            int k = ev.getKeyCode();
            if (k == KeyEvent.KEYCODE_SOFT_LEFT || k == KeyEvent.KEYCODE_MENU) {
                leftKey();
                return true;
            }
            if (k == KeyEvent.KEYCODE_SOFT_RIGHT) {
                rightKey();
                return true;
            }
            if (!busy && cur != null) {
                if (cur.kind == Scr.TIMES) {
                    boolean prev = false, next = false;
                    if (k == KeyEvent.KEYCODE_4 || k == KeyEvent.KEYCODE_DPAD_LEFT) {
                        next = !S.EN;
                        prev = S.EN;
                    } else if (k == KeyEvent.KEYCODE_6 || k == KeyEvent.KEYCODE_DPAD_RIGHT) {
                        next = S.EN;
                        prev = !S.EN;
                    }
                    if (prev || next) {
                        int d = cur.day + (next ? 1 : -1);
                        if (d >= todayIx - 1 && d <= todayIx + 30) {
                            final Scr c = cur;
                            final int nd = d;
                            runJob(new Job() {
                                public Scr run() throws Exception {
                                    return times(c.pat, c.pos, nd);
                                }
                            }, true);
                        }
                        return true;
                    }
                }
                if (cur.kind == Scr.HOME && k == KeyEvent.KEYCODE_0) {
                    clock();
                    replace(home());
                    return true;
                }
            }
        }
        return super.dispatchKeyEvent(ev);
    }

    // =====================================================================
    // background jobs
    // =====================================================================

    private void runJob(final Job job, final boolean replaceTop) {
        if (busy) return;
        busy = true;
        jobCancel = false;
        showBusy(L("רגע...", "One moment..."));
        new Thread(new Runnable() {
            public void run() {
                Scr res = null;
                String err = null;
                try {
                    res = job.run();
                } catch (OutOfMemoryError e) {
                    err = L("אין מספיק זיכרון.", "Not enough memory.");
                    if (dat != null) dat.dropCaches();
                    if (planner != null) planner.free();
                } catch (Throwable e) {
                    err = L("קריאת הנתונים נכשלה.", "Reading the data failed.");
                }
                final Scr fres = res;
                final String ferr = err;
                runOnUiThread(new Runnable() {
                    public void run() {
                        busy = false;
                        showBusy(null);
                        if (isFinishing()) return;
                        if (jobCancel) return;
                        if (ferr != null) {
                            msg(L("שגיאה", "Error"), ferr);
                        } else if (fres != null) {
                            if (replaceTop) replace(fres);
                            else show(fres);
                        }
                    }
                });
            }
        }).start();
    }

    private void go(Job j) {
        runJob(j, false);
    }

    // =====================================================================
    // dialogs
    // =====================================================================

    private void msg(String title, String text) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(text)
                .setPositiveButton(L("אישור", "OK"), null).show();
    }

    private void toast(String t) {
        android.widget.Toast.makeText(this, t, android.widget.Toast.LENGTH_SHORT).show();
    }

    private void input(String title, String initial, final TextCb cb) {
        final EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT);
        e.setText(initial);
        e.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        final AlertDialog d = new AlertDialog.Builder(this).setTitle(title).setView(e)
                .setPositiveButton(L("חפש", "Search"), new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface di, int w) {
                        String t = e.getText().toString().trim();
                        if (t.length() > 0) cb.got(t);
                    }
                }).setNegativeButton(L("ביטול", "Cancel"), null).create();
        d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        d.show();
    }

    private int wDay, wMin;
    private boolean wNow;

    /** Day (and time) picker. what: 6 = day for the times screen, 9 = journey planner, 2 = station. */
    private void when(final int what) {
        clock();
        final boolean dayOnly = what == 6;
        wDay = dayOnly ? cur.day : whenDay;
        wMin = (whenMin / 5) * 5;
        wNow = whenNow;
        final Dialog d = new Dialog(this);
        d.setTitle(dayOnly ? L("איזה יום?", "Which day?") : L("מתי?", "When?"));
        LinearLayout lay = new LinearLayout(this);
        lay.setOrientation(LinearLayout.VERTICAL);
        lay.setPadding(dp(12), dp(8), dp(12), dp(8));
        lay.setLayoutDirection(S.EN ? View.LAYOUT_DIRECTION_LTR : View.LAYOUT_DIRECTION_RTL);
        final TextView dayT = new TextView(this);
        final TextView timeT = new TextView(this);
        for (int i = 0; i < 2; i++) {
            TextView t = i == 0 ? dayT : timeT;
            t.setTextSize(20);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, dp(8), 0, dp(8));
            t.setTextColor(RowAdapter.TEXT);
        }
        final Runnable upd = new Runnable() {
            public void run() {
                dayT.setText("<  " + dayName(wDay) + "  >");
                timeT.setText(wNow ? L("עכשיו", "Now") : "\u25B2  " + S.hm(wMin) + "  \u25BC");
            }
        };
        upd.run();
        final Runnable dayPrev = new Runnable() {
            public void run() {
                wDay = Math.max(todayIx - 1, wDay - 1);
                upd.run();
            }
        };
        final Runnable dayNext = new Runnable() {
            public void run() {
                wDay = Math.min(todayIx + 30, wDay + 1);
                upd.run();
            }
        };
        final Runnable timeUp = new Runnable() {
            public void run() {
                if (wNow) wNow = false;
                else wMin = (wMin + 15) % 1440;
                upd.run();
            }
        };
        final Runnable timeDown = new Runnable() {
            public void run() {
                if (wNow) wNow = false;
                else wMin = (wMin + 1440 - 15) % 1440;
                upd.run();
            }
        };
        lay.addView(dayT);
        if (!dayOnly) lay.addView(timeT);
        TextView hint = new TextView(this);
        hint.setTextSize(11);
        hint.setTextColor(RowAdapter.SUB);
        hint.setGravity(Gravity.CENTER);
        hint.setText(dayOnly ? L("4/6 או חצים: יום", "4/6 or arrows: day")
                : L("4/6: יום \u00B7 2/8: שעה \u00B7 0: עכשיו", "4/6: day \u00B7 2/8: time \u00B7 0: now"));
        lay.addView(hint);
        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        Button ok = new Button(this);
        ok.setText(L("אישור", "OK"));
        Button cancel = new Button(this);
        cancel.setText(L("ביטול", "Cancel"));
        btns.addView(ok, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        btns.addView(cancel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        lay.addView(btns);
        final Runnable apply = new Runnable() {
            public void run() {
                d.dismiss();
                if (dayOnly) {
                    final Scr c = cur;
                    final int nd = wDay;
                    runJob(new Job() {
                        public Scr run() throws Exception {
                            return times(c.pat, c.pos, nd);
                        }
                    }, true);
                    return;
                }
                whenNow = wNow && wDay == todayIx;
                whenDay = wDay;
                if (!wNow) whenMin = wMin;
                clock();
                if (what == 2) {
                    final int st = cur.stop;
                    runJob(new Job() {
                        public Scr run() throws Exception {
                            return station(st);
                        }
                    }, true);
                } else if (what == 9) {
                    replace(planForm());
                }
            }
        };
        ok.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                apply.run();
            }
        });
        cancel.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                d.dismiss();
            }
        });
        d.setContentView(lay);
        d.setOnKeyListener(new DialogInterface.OnKeyListener() {
            public boolean onKey(DialogInterface di, int key, KeyEvent ev) {
                if (ev.getAction() != KeyEvent.ACTION_DOWN) return false;
                boolean heLeftIsNext = !S.EN;
                if (key == KeyEvent.KEYCODE_4 || key == KeyEvent.KEYCODE_DPAD_LEFT) {
                    (heLeftIsNext ? dayNext : dayPrev).run();
                    return true;
                }
                if (key == KeyEvent.KEYCODE_6 || key == KeyEvent.KEYCODE_DPAD_RIGHT) {
                    (heLeftIsNext ? dayPrev : dayNext).run();
                    return true;
                }
                if (!dayOnly && (key == KeyEvent.KEYCODE_2 || key == KeyEvent.KEYCODE_DPAD_UP)) {
                    timeUp.run();
                    return true;
                }
                if (!dayOnly && (key == KeyEvent.KEYCODE_8 || key == KeyEvent.KEYCODE_DPAD_DOWN)) {
                    timeDown.run();
                    return true;
                }
                if (!dayOnly && key == KeyEvent.KEYCODE_0) {
                    wNow = true;
                    wDay = todayIx;
                    upd.run();
                    return true;
                }
                if (key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER) {
                    apply.run();
                    return true;
                }
                return false;
            }
        });
        d.show();
    }

    // =====================================================================
    // data loading
    // =====================================================================

    private void startLoading() {
        showBusy(L("מחפש את קובץ הנתונים...", "Looking for the data file..."));
        busy = true;
        new Thread(new Runnable() {
            public void run() {
                final String p = DataFiles.find(MainActivity.this, "bus.dat", prefs.url, "bus.dat");
                final String m = DataFiles.find(MainActivity.this, "israel.map", prefs.mapUrl, null);
                runOnUiThread(new Runnable() {
                    public void run() {
                        busy = false;
                        showBusy(null);
                        if (isFinishing()) return;
                        if (p == null || !openData(p)) {
                            noFile(null);
                            return;
                        }
                        openMap(m);
                    }
                });
            }
        }).start();
    }

    private void openMap(String path) {
        if (path == null) return;
        try {
            Card c = new Card(path, "ILMP");
            if (mapCard != null) mapCard.close();
            mapCard = c;
            places = new Places(c);
            prefs.mapUrl = path;
            prefs.save();
        } catch (IOException e) {
            mapCard = null;
            places = null;
        }
    }

    private boolean openData(String path) {
        try {
            Card c = new Card(path, "ILBS");
            Dat d = new Dat(c);
            if (card != null) card.close();
            card = c;
            dat = d;
            planner = new Planner(d);
            int fd = d.firstDate;
            firstDay = S.civil(fd / 10000, (fd / 100) % 100, fd % 100);
            prefs.url = path;
            prefs.save();
            clock();
            stack.clear();
            cur = null;
            show(home());
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    private void noFile(String why) {
        Scr s = new Scr(Scr.HOME);
        s.title = L("תחבורה ציבורית", "Public Transport");
        s.sub = L("לא נמצא קובץ הנתונים", "The data file was not found");
        s.add(L("הקובץ bus.dat לא נמצא או שאינו תקין. העתיקו אותו לכרטיס הזיכרון (לתיקייה הראשית או ל-Download) ובחרו אותו.",
                "bus.dat was not found or is damaged. Copy it to the memory card (main folder or Download) and choose it.") , null, null);
        if (why != null) s.add(why, null, null);
        s.add(L("בחירת קובץ הנתונים", "Choose the data file"), null, new Act(A_BROWSE, 0, 0, 0, 0, 0, ""));
        s.softR = L("יציאה", "Exit");
        stack.clear();
        cur = null;
        show(s);
    }

    // =====================================================================
    // time helpers
    // =====================================================================

    private void clock() {
        Calendar c = Calendar.getInstance();
        int civil = S.civil(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
        todayIx = civil - firstDay;
        nowMin = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
        if (whenNow) {
            whenDay = todayIx;
            whenMin = nowMin;
        }
    }

    /** Maps any day to a day covered by the data (the same weekday). */
    private int dataDay(int d) {
        if (dat == null || (d >= 0 && d < dat.days)) return d;
        int wd = S.weekday(firstDay + d);
        for (int i = 0; i < 7 && i < dat.days; i++) {
            if (S.weekday(firstDay + i) == wd) {
                return i + (d >= 0 ? Math.max(0, ((dat.days - 1 - i) / 7) * 7) : 0);
            }
        }
        return 0;
    }

    private boolean outOfData(int d) {
        return dat != null && (d < 0 || d >= dat.days);
    }

    private String dayName(int d) {
        if (d == todayIx) return L("היום", "Today");
        if (d == todayIx + 1) return L("מחר", "Tomorrow");
        int z = firstDay + d;
        int[] dt = S.date(z);
        int wd = S.weekday(z);
        return (S.EN ? "" : "יום ") + (S.EN ? S.WD_EN[wd] : S.WD_HE[wd]) + " " + dt[2] + "." + dt[1];
    }

    private String agency(int i) {
        if (dat == null || i < 0 || i >= dat.agencies.length) return "";
        return dat.agencies[i];
    }

    static int agencyColor(String a, int type) {
        if (type == 0) return 13111342;
        if (type == 2) return 2046568;
        if (a == null) return 3815994;
        if (a.startsWith("אגד") || a.startsWith("דרך אגד")) return 3055183;
        if (a.startsWith("דן")) return 1989557;
        if (a.startsWith("מטרופולין")) return 38566;
        if (a.startsWith("סופרבוס")) return 14100014;
        if (a.startsWith("קווים")) return 8077208;
        if (a.indexOf("אפיקים") >= 0) return 12085760;
        if (a.startsWith("נתיב")) return 6048416;
        if (a.startsWith("אקסטרה")) return 12720219;
        if (a.startsWith("תנופה")) return 33679;
        if (a.startsWith("גלים")) return 29372;
        if (a.startsWith("בית שמש")) return 3706428;
        if (a.startsWith("כרמלית") || a.startsWith("כבל")) return 6111287;
        if (a.startsWith("רכבת")) return 2046568;
        return 3815994;
    }

    // =====================================================================
    // action dispatch
    // =====================================================================

    private Act act(int code) {
        return new Act(code, 0, 0, 0, 0, 0, null);
    }

    private Act act(int code, int a) {
        return new Act(code, a, 0, 0, 0, 0, null);
    }

    private Act act(int code, int a, int b) {
        return new Act(code, a, b, 0, 0, 0, null);
    }

    private void dispatch(final Act x) {
        if (busy) return;
        switch (x.code) {
            case A_PLAN:
                show(planForm());
                break;
            case A_NEARBY:
                if (prefs.myKnown) {
                    final int la = prefs.myLat, lo = prefs.myLon;
                    final String nm = prefs.myName;
                    go(new Job() {
                        public Scr run() throws Exception {
                            return near(la, lo, nm);
                        }
                    });
                } else {
                    show(nearMenu());
                }
                break;
            case A_NEAR_OTHER:
                show(nearMenu());
                break;
            case A_FINDLINE:
                input(L("חיפוש קו (מספר)", "Find a line (number)"), "", new TextCb() {
                    public void got(final String t) {
                        go(new Job() {
                            public Scr run() throws Exception {
                                return lines(t);
                            }
                        });
                    }
                });
                break;
            case A_FINDSTOP:
                askStop(0);
                break;
            case A_SETTINGS:
                show(settings());
                break;
            case A_HELP:
                show(help());
                break;
            case A_FAV:
                openFav(x.a);
                break;
            case A_STATION:
                go(new Job() {
                    public Scr run() throws Exception {
                        return station(x.a);
                    }
                });
                break;
            case A_TRIP:
                go(new Job() {
                    public Scr run() throws Exception {
                        return trip(x.a, x.b, x.c, x.d, x.e);
                    }
                });
                break;
            case A_LINES:
                break;
            case A_LINE:
                go(new Job() {
                    public Scr run() throws Exception {
                        return line(x.a, x.b);
                    }
                });
                break;
            case A_TIMES:
                go(new Job() {
                    public Scr run() throws Exception {
                        return times(x.a, x.b, x.c);
                    }
                });
                break;
            case A_JOURNEYS:
                go(new Job() {
                    public Scr run() throws Exception {
                        return journeys();
                    }
                });
                break;
            case A_JOURNEY:
                go(new Job() {
                    public Scr run() throws Exception {
                        return journey((Planner.Journey) x.o);
                    }
                });
                break;
            case A_PICK:
                show(pick(x.a));
                break;
            case A_PICK_GPS:
                if (gpsOk) {
                    setEnd(pickFor, L("המיקום שלי", "My location"), gLat, gLon, -1);
                } else {
                    startGps();
                    msg("GPS", L("מחפש מיקום... נסו שוב בעוד רגע.", "Finding your location... try again in a moment."));
                }
                break;
            case A_PICK_STOP:
                askStop(x.a);
                break;
            case A_PICK_PLACE:
                askPlace(x.a);
                break;
            case A_PICK_LAST:
                setEnd(pickFor, prefs.myName, prefs.myLat, prefs.myLon, -1);
                break;
            case A_PICK_FAV: {
                int i = x.a;
                setEnd(pickFor, prefs.favName[i], prefs.favLat[i], prefs.favLon[i],
                        prefs.favKind[i] == Prefs.FAV_STATION ? prefs.favA[i] : -1);
                break;
            }
            case A_SET_FROM_FIELD:
                show(pick(1));
                break;
            case A_SET_TO_FIELD:
                show(pick(2));
                break;
            case A_WHEN_PLAN:
                when(9);
                break;
            case A_SWAP: {
                String n = fromName;
                int la = fromLat, lo = fromLon, st = fromStop;
                fromName = toName;
                fromLat = toLat;
                fromLon = toLon;
                fromStop = toStop;
                toName = n;
                toLat = la;
                toLon = lo;
                toStop = st;
                replace(planForm());
                break;
            }
            case A_SEARCH:
                if (!fromSet || !toSet) {
                    msg(L("תכנון מסלול", "Journey planner"), L("צריך לבחור מוצא ויעד.", "Choose where from and where to."));
                } else {
                    runJob(new Job() {
                        public Scr run() throws Exception {
                            return journeys();
                        }
                    }, false);
                }
                break;
            case A_STOP_CHOSEN:
                stopChosen(x.a, x.b);
                break;
            case A_PLACE_CHOSEN: {
                Places.Hit h = (Places.Hit) x.o;
                String nm = h.name + (h.house != null && h.house.length() > 0 ? " " + h.house : "");
                if (x.a == 3) {
                    // near a place
                    final int la = h.lat, lo = h.lon;
                    prefs.setMy(nm, la, lo);
                    final String name = nm;
                    popTo(Scr.HOME);
                    go(new Job() {
                        public Scr run() throws Exception {
                            return near(la, lo, name);
                        }
                    });
                } else {
                    prefs.setMy(nm, h.lat, h.lon);
                    setEnd(pickFor, nm, h.lat, h.lon, -1);
                }
                break;
            }
            case A_NEAR_GPS:
                if (gpsOk) {
                    nearAt(gLat, gLon, L("המיקום שלי", "My location"));
                } else {
                    startGps();
                    msg("GPS", L("מחפש מיקום... נסו שוב בעוד רגע.", "Finding your location... try again in a moment."));
                }
                break;
            case A_NEAR_LAST:
                nearAt(prefs.myLat, prefs.myLon, prefs.myName);
                break;
            case A_NEAR_STOP:
                askStop(2);
                break;
            case A_NEAR_PLACE:
                askPlace(3);
                break;
            case A_NEAR_FAV: {
                int i = x.a;
                nearAt(prefs.favLat[i], prefs.favLon[i], prefs.favName[i]);
                break;
            }
            case A_OPT_FAV_STOP: {
                final Scr src = (Scr) x.o;
                back();
                try {
                    Dat.Stop st = dat.stop(src.stop);
                    boolean added = prefs.toggleFav(Prefs.FAV_STATION, src.stop, st.lat, st.lon, src.title);
                    toast(added ? L("נוסף למועדפים", "Added to favourites") : L("הוסר מהמועדפים", "Removed from favourites"));
                } catch (IOException e) {
                    msg(L("שגיאה", "Error"), L("קריאת הנתונים נכשלה.", "Reading the data failed."));
                }
                break;
            }
            case A_OPT_WHEN:
                back();
                when(2);
                break;
            case A_OPT_FROM:
            case A_OPT_TO: {
                final Scr src = (Scr) x.o;
                back();
                try {
                    Dat.Stop st = dat.stop(src.stop);
                    show(planForm());
                    setEnd(x.code == A_OPT_FROM ? 1 : 2, st.name, st.lat, st.lon, st.id);
                } catch (IOException e) {
                    msg(L("שגיאה", "Error"), L("קריאת הנתונים נכשלה.", "Reading the data failed."));
                }
                break;
            }
            case A_OPT_NEAR: {
                final Scr src = (Scr) x.o;
                back();
                try {
                    final Dat.Stop st = dat.stop(src.stop);
                    nearAt(st.lat, st.lon, st.name);
                } catch (IOException e) {
                    msg(L("שגיאה", "Error"), L("קריאת הנתונים נכשלה.", "Reading the data failed."));
                }
                break;
            }
            case A_OPT_FAV_LINE: {
                final Scr src = (Scr) x.o;
                back();
                try {
                    Dat.Line ln = dat.line(src.line);
                    Dat.Pat p = dat.pat(src.pat);
                    String dest = p.head.length() > 0 ? p.head : ln.to;
                    boolean added = prefs.toggleFav(Prefs.FAV_LINE, src.pat, agencyColor(agency(ln.agency), ln.type), ln.id,
                            ln.num + " " + L("אל ", "to ") + dest);
                    toast(added ? L("נוסף למועדפים", "Added to favourites") : L("הוסר מהמועדפים", "Removed from favourites"));
                } catch (IOException e) {
                    msg(L("שגיאה", "Error"), L("קריאת הנתונים נכשלה.", "Reading the data failed."));
                }
                break;
            }
            case A_OPT_VARIANT: {
                final Scr src = (Scr) x.o;
                back();
                go(new Job() {
                    public Scr run() throws Exception {
                        return variants(src.line, src.pat);
                    }
                });
                break;
            }
            case A_OPT_TIMES: {
                final Scr src = (Scr) x.o;
                back();
                final int pos = src.kind == Scr.TRIP || src.kind == Scr.LINE ? selectedStopPos(src) : 0;
                final int day = whenDay;
                go(new Job() {
                    public Scr run() throws Exception {
                        return times(src.pat, pos, day);
                    }
                });
                break;
            }
            case A_OPT_LINE_STOPS: {
                final Scr src = (Scr) x.o;
                back();
                go(new Job() {
                    public Scr run() throws Exception {
                        return line(src.line, src.pat);
                    }
                });
                break;
            }
            case A_SET_TRANSFERS:
                prefs.maxTransfers = (prefs.maxTransfers + 1) % 3;
                prefs.save();
                refreshSettings();
                break;
            case A_SET_WALK:
                prefs.maxWalk = prefs.maxWalk == 400 ? 700 : (prefs.maxWalk == 700 ? 1000 : 400);
                prefs.save();
                refreshSettings();
                break;
            case A_SET_LANG:
                prefs.english = !prefs.english;
                S.EN = prefs.english;
                prefs.save();
                applyDirection();
                clock();
                stack.clear();
                cur = null;
                show(home());
                break;
            case A_SET_FILE:
                browse("");
                break;
            case A_BROWSE:
                browse((String) x.o);
                break;
            case A_OPEN_FILE: {
                String path = (String) x.o;
                if (!openData(path)) {
                    msg(L("קובץ הנתונים", "Data file"), L("לא ניתן לפתוח את הקובץ. ודאו שזה קובץ bus.dat שלם.",
                            "The file cannot be opened. Make sure it is a complete bus.dat."));
                }
                break;
            }
            case A_EXIT:
                finish();
                break;
            case A_REFRESH:
                clock();
                replace(home());
                break;
            default:
                break;
        }
    }

    private int selectedStopPos(Scr s) {
        int p = list.getSelectedItemPosition();
        if (p < 0 || p >= s.rows.size()) return Math.max(0, s.pos);
        // stop rows are in route order, one per position
        return Math.max(0, Math.min(p, s.rows.size() - 1));
    }

    private void popTo(int kind) {
        while (stack.size() > 1 && stack.get(stack.size() - 1).kind != kind) stack.remove(stack.size() - 1);
        if (!stack.isEmpty()) {
            cur = stack.get(stack.size() - 1);
        }
    }

    // =====================================================================
    // GPS
    // =====================================================================

    private void startGps() {
        gpsWanted = true;
        if (Build.VERSION.SDK_INT >= 23) {
            try {
                if (checkSelfPermission("android.permission.ACCESS_FINE_LOCATION") != 0) {
                    requestPermissions(new String[]{"android.permission.ACCESS_FINE_LOCATION"}, 2);
                    return;
                }
            } catch (RuntimeException e) {
                return;
            }
        }
        gps.start();
    }

    @Override
    public void gpsFix(int lat, int lon, int acc) {
        gLat = lat;
        gLon = lon;
        gpsOk = true;
    }

    // =====================================================================
    // screens
    // =====================================================================

    private Scr home() {
        Scr s = new Scr(Scr.HOME);
        s.title = L("תחבורה ציבורית", "Public Transport");
        s.sub = dayName(whenDay) + ", " + S.hm(whenMin);
        if (outOfData(todayIx)) {
            s.note = L("הנתונים לא בתוקף להיום: מוצגים לוחות של יום דומה. כדאי לעדכן את bus.dat.",
                    "The data does not cover today: times of a similar day are shown. Update bus.dat.");
        } else if (dat.days - todayIx <= 5) {
            s.note = L("תוקף הנתונים מסתיים בעוד כמה ימים. כדאי לעדכן את bus.dat.",
                    "The data expires in a few days. Update bus.dat.");
        }
        s.add(L("תכנון מסלול", "Plan a journey"), L("מנקודה לנקודה, עם החלפות", "From place to place, with transfers"), act(A_PLAN));
        s.add(L("תחנות קרובות", "Nearby stations"),
                prefs.myKnown ? L("ליד ", "Near ") + prefs.myName : L("לפי GPS או מקום שתבחרו", "By GPS or a place you choose"), act(A_NEARBY));
        s.add(L("חיפוש קו", "Find a line"), L("לפי מספר הקו", "By line number"), act(A_FINDLINE));
        s.add(L("חיפוש תחנה", "Find a station"), L("לפי שם או מספר התחנה שעל השלט", "By name or the number on the sign"), act(A_FINDSTOP));
        if (prefs.favN > 0) {
            s.section(L("מועדפים", "Favourites"));
            for (int i = 0; i < prefs.favN; i++) {
                Row r = new Row();
                r.a = prefs.favName[i];
                r.b = prefs.favKind[i] == Prefs.FAV_LINE ? L("קו", "Line") : (prefs.favKind[i] == Prefs.FAV_PLACE ? L("מקום", "Place") : L("תחנה", "Station"));
                r.click = act(A_FAV, i);
                if (prefs.favKind[i] == Prefs.FAV_LINE) {
                    int sp = prefs.favName[i].indexOf(' ');
                    r.badge = sp <= 0 ? prefs.favName[i] : prefs.favName[i].substring(0, sp);
                    r.badgeCol = prefs.favLat[i];
                    r.a = sp <= 0 ? prefs.favName[i] : prefs.favName[i].substring(sp + 1);
                }
                s.rows.add(r);
            }
        }
        s.section("");
        s.add(L("הגדרות", "Settings"), null, act(A_SETTINGS));
        s.add(L("עזרה ומידע", "Help and information"), null, act(A_HELP));
        s.softR = L("יציאה", "Exit");
        return s;
    }

    private void openFav(int i) {
        final int kind = prefs.favKind[i];
        final int a = prefs.favA[i], lat = prefs.favLat[i], lon = prefs.favLon[i];
        final String name = prefs.favName[i];
        if (kind == Prefs.FAV_STATION) {
            go(new Job() {
                public Scr run() throws Exception {
                    return station(a);
                }
            });
        } else if (kind == Prefs.FAV_LINE) {
            go(new Job() {
                public Scr run() throws Exception {
                    return line(lon, a);
                }
            });
        } else {
            prefs.setMy(name, lat, lon);
            go(new Job() {
                public Scr run() throws Exception {
                    return near(lat, lon, name);
                }
            });
        }
    }

    // ---- station ----

    private int next(Dat.Pat p, int pos, int dd, int min, int[] t, int[] gg, int[] tt, int[] sh) {
        int cnt = 0;
        for (int g = 0; g < p.cum.length; g++) {
            int cum = p.cum[g][pos];
            int[] starts = p.start[g];
            int[] ds = p.ds[g];
            for (int i = 0; i < starts.length; i++) {
                int base = starts[i] + cum;
                for (int shift = -1; shift <= 1; shift++) {
                    int di = dd + shift;
                    int time = base + shift * 1440;
                    if (time < min || time > min + 1440) continue;
                    if (!dat.on(ds[i], (di >= 0 && di < dat.days) ? di : dataDay(di))) continue;
                    int k = cnt;
                    while (k > 0 && t[k - 1] > time) k--;
                    if (k >= t.length) continue;
                    for (int m = Math.min(cnt, t.length - 1); m > k; m--) {
                        t[m] = t[m - 1];
                        gg[m] = gg[m - 1];
                        tt[m] = tt[m - 1];
                        sh[m] = sh[m - 1];
                    }
                    t[k] = time;
                    gg[k] = g;
                    tt[k] = i;
                    sh[k] = shift;
                    if (cnt < t.length) cnt++;
                }
            }
        }
        return cnt;
    }

    private Scr station(int id) throws IOException {
        clock();
        Dat.Stop st = dat.stop(id);
        Scr s = new Scr(Scr.STATION);
        s.stop = id;
        s.title = st.name;
        StringBuilder sub = new StringBuilder();
        if (st.code > 0) sub.append(L("תחנה ", "Station ")).append(st.code);
        if (st.city.length() > 0) {
            if (sub.length() > 0) sub.append(" \u00B7 ");
            sub.append(st.city);
        }
        s.sub = sub.toString();
        int day = whenDay, min = whenMin;
        if (!whenNow || outOfData(day)) {
            s.note = L("זמנים ל", "Times for ") + dayName(day) + ", " + S.hm(min) + (outOfData(day) ? L(" (לפי יום דומה)", " (a similar day)") : "");
        }
        int dd = dataDay(day);
        ArrayList<Row> sorted = new ArrayList<Row>();
        ArrayList<Row> later = new ArrayList<Row>();
        for (int i = 0; i < st.refP.length; i++) {
            Dat.Pat p = dat.pat(st.refP[i]);
            int pos = st.refPos[i];
            if (pos >= p.stops.length - 1) continue;
            int[] t = new int[3], g = new int[3], tr = new int[3], sh = new int[3];
            int cnt = next(p, pos, dd, min, t, g, tr, sh);
            Dat.Line ln = dat.line(p.line);
            Row r = new Row();
            r.badge = ln.num;
            r.badgeCol = agencyColor(agency(ln.agency), ln.type);
            r.a = p.head.length() > 0 ? p.head : ln.to;
            if (cnt == 0) {
                r.b = agency(ln.agency) + L(" \u00B7 אין עוד נסיעות היום", " \u00B7 no more trips today");
                r.end = "\u2014";
                r.sortKey = Integer.MAX_VALUE;
                r.click = new Act(A_TIMES, p.id, pos, day, 0, 0, null);
                later.add(r);
            } else {
                r.sortKey = t[0];
                r.end = S.inMin(t[0], min);
                r.endSub = S.hm(t[0]);
                StringBuilder b = new StringBuilder(agency(ln.agency));
                for (int k = 1; k < cnt; k++) b.append(k == 1 ? " \u00B7 " : ", ").append(S.hm(t[k]));
                r.b = b.toString();
                r.click = new Act(A_TRIP, p.id, g[0], tr[0], sh[0], pos, null);
                int k = 0;
                while (k < sorted.size() && sorted.get(k).sortKey <= r.sortKey) k++;
                sorted.add(k, r);
            }
        }
        s.rows.addAll(sorted);
        s.rows.addAll(later);
        if (s.rows.isEmpty()) s.section(L("אין קווים בתחנה הזו", "No lines at this station"));
        s.softL = L("אפשרויות", "Options");
        final Scr self = s;
        s.left = new Runnable() {
            public void run() {
                show(optionsStation(self));
            }
        };
        prefs.setMy(st.name, st.lat, st.lon);
        return s;
    }

    private Scr menu(String title) {
        Scr m = new Scr(Scr.MENU);
        m.title = title;
        return m;
    }

    private Scr optionsStation(Scr src) {
        Scr m = menu(src.title);
        m.add(prefs.favIndex(Prefs.FAV_STATION, src.stop, 0, 0) < 0 ? L("הוסף למועדפים", "Add to favourites") : L("הסר מהמועדפים", "Remove from favourites"),
                null, new Act(A_OPT_FAV_STOP, 0, 0, 0, 0, 0, src));
        m.add(L("שינוי יום ושעה", "Change day and time"), whenNow ? L("עכשיו", "Now") : dayName(whenDay) + ", " + S.hm(whenMin), new Act(A_OPT_WHEN, 0, 0, 0, 0, 0, src));
        m.add(L("מסלול מכאן", "Journey from here"), null, new Act(A_OPT_FROM, 0, 0, 0, 0, 0, src));
        m.add(L("מסלול לכאן", "Journey to here"), null, new Act(A_OPT_TO, 0, 0, 0, 0, 0, src));
        m.add(L("תחנות קרובות", "Nearby stations"), null, new Act(A_OPT_NEAR, 0, 0, 0, 0, 0, src));
        m.softL = L("בחר", "Select");
        return m;
    }

    private Scr optionsLine(Scr src) throws IOException {
        Dat.Line ln = dat.line(src.line);
        Scr m = menu(L("קו ", "Line ") + ln.num);
        m.add(prefs.favIndex(Prefs.FAV_LINE, src.pat, 0, 0) < 0 ? L("הוסף למועדפים", "Add to favourites") : L("הסר מהמועדפים", "Remove from favourites"),
                null, new Act(A_OPT_FAV_LINE, 0, 0, 0, 0, 0, src));
        m.add(L("כיוון / חלופה אחרת", "Other direction / variant"), null, new Act(A_OPT_VARIANT, 0, 0, 0, 0, 0, src));
        m.add(L("כל השעות בתחנה הזו", "All times at this stop"), null, new Act(A_OPT_TIMES, 0, 0, 0, 0, 0, src));
        if (src.kind == Scr.TRIP) m.add(L("כל התחנות של הקו", "All stops of the line"), null, new Act(A_OPT_LINE_STOPS, 0, 0, 0, 0, 0, src));
        return m;
    }

    private Scr variants(int lineId, int curPat) throws IOException {
        Dat.Line ln = dat.line(lineId);
        Scr s = new Scr(Scr.OTHER);
        s.title = L("כיוון / חלופה", "Direction / variant");
        for (int i = 0; i < ln.pats.length; i++) {
            Dat.Pat p = dat.pat(ln.pats[i]);
            Row r = s.add(L("אל ", "To ") + p.head, dat.stop(p.stops[0]).name + " \u00B7 " + p.stops.length + L(" תחנות", " stops"),
                    new Act(A_LINE, lineId, p.id, 0, 0, 0, null));
            if (p.id == curPat) s.sel = i;
        }
        return s;
    }

    // ---- trip / line / times ----

    private Scr trip(int patId, int g, int tr, int shift, int pos) throws IOException {
        Dat.Pat p = dat.pat(patId);
        Dat.Line ln = dat.line(p.line);
        Scr s = new Scr(Scr.TRIP);
        s.pat = patId;
        s.line = ln.id;
        s.g = g;
        s.tr = tr;
        s.pos = pos;
        s.title = p.head.length() > 0 ? p.head : ln.to;
        s.data = ln;
        int base = p.start[g][tr] + shift * 1440;
        s.sub = agency(ln.agency) + L(" \u00B7 יציאה ", " \u00B7 leaves ") + S.hm(base);
        for (int i = 0; i < p.stops.length; i++) {
            Dat.Stop st = dat.stop(p.stops[i]);
            Row r = new Row(st.name, st.city, new Act(A_STATION, st.id, 0, 0, 0, 0, null));
            r.kind = Row.STOP;
            r.end = S.hm(base + p.cum[g][i]);
            r.on = i == pos;
            r.pos = i == 0 ? 0 : (i == p.stops.length - 1 ? 2 : 1);
            s.rows.add(r);
        }
        s.sel = Math.max(0, pos);
        s.softL = L("אפשרויות", "Options");
        final Scr self = s;
        s.left = new Runnable() {
            public void run() {
                try {
                    show(optionsLine(self));
                } catch (IOException e) {
                    msg(L("שגיאה", "Error"), L("קריאת הנתונים נכשלה.", "Reading the data failed."));
                }
            }
        };
        return s;
    }

    private Scr lines(String q) throws IOException {
        List<Dat.Line> found = dat.findLines(q, true);
        Scr s = new Scr(Scr.LINES);
        s.title = L("קו ", "Line ") + q;
        if (found.isEmpty()) s.sub = L("לא נמצאו קווים", "No lines found");
        for (int i = 0; i < found.size(); i++) {
            Dat.Line l = found.get(i);
            Row r = s.add(L("אל ", "To ") + l.to, agency(l.agency) + L(" \u00B7 מ", " \u00B7 from ") + l.from, new Act(A_LINE, l.id, -1, 0, 0, 0, null));
            r.badge = l.num;
            r.badgeCol = agencyColor(agency(l.agency), l.type);
        }
        return s;
    }

    private Scr line(int lineId, int patId) throws IOException {
        Dat.Line ln = dat.line(lineId);
        if (patId < 0) patId = ln.pats[0];
        Dat.Pat p = dat.pat(patId);
        Scr s = new Scr(Scr.LINE);
        s.line = lineId;
        s.pat = patId;
        s.title = L("קו ", "Line ") + ln.num + " \u00B7 " + agency(ln.agency);
        s.sub = L("אל ", "To ") + (p.head.length() > 0 ? p.head : ln.to);
        for (int i = 0; i < p.stops.length; i++) {
            Dat.Stop st = dat.stop(p.stops[i]);
            Row r = new Row(st.name, st.city, new Act(A_STATION, st.id, 0, 0, 0, 0, null));
            r.kind = Row.STOP;
            r.pos = i == 0 ? 0 : (i == p.stops.length - 1 ? 2 : 1);
            s.rows.add(r);
        }
        s.softL = L("אפשרויות", "Options");
        final Scr self = s;
        s.left = new Runnable() {
            public void run() {
                try {
                    show(optionsLine(self));
                } catch (IOException e) {
                    msg(L("שגיאה", "Error"), L("קריאת הנתונים נכשלה.", "Reading the data failed."));
                }
            }
        };
        return s;
    }

    private Scr times(int patId, int pos, int day) throws IOException {
        Dat.Pat p = dat.pat(patId);
        Dat.Line ln = dat.line(p.line);
        Dat.Stop st = dat.stop(p.stops[pos]);
        Scr s = new Scr(Scr.TIMES);
        s.pat = patId;
        s.pos = pos;
        s.day = day;
        s.line = ln.id;
        s.title = L("קו ", "Line ") + ln.num + " \u00B7 " + st.name;
        s.sub = dayName(day) + L(" \u00B7 אל ", " \u00B7 to ") + p.head;
        if (outOfData(day)) {
            s.note = L("לפי יום דומה (הנתונים לא מכסים את היום הזה)", "A similar day (the data does not cover this day)");
        }
        int dd = dataDay(day);
        int n = 0;
        int[] tm = new int[64], gg = new int[64], tt = new int[64];
        for (int g = 0; g < p.cum.length; g++) {
            int cum = p.cum[g][pos];
            for (int i = 0; i < p.start[g].length; i++) {
                if (!dat.on(p.ds[g][i], dd)) continue;
                int t = p.start[g][i] + cum;
                if (n == tm.length) {
                    tm = java.util.Arrays.copyOf(tm, n * 2);
                    gg = java.util.Arrays.copyOf(gg, n * 2);
                    tt = java.util.Arrays.copyOf(tt, n * 2);
                }
                int k = n;
                while (k > 0 && tm[k - 1] > t) {
                    tm[k] = tm[k - 1];
                    gg[k] = gg[k - 1];
                    tt[k] = tt[k - 1];
                    k--;
                }
                tm[k] = t;
                gg[k] = g;
                tt[k] = i;
                n++;
            }
        }
        int firstUpcoming = -1;
        int i = 0;
        while (i < n) {
            int hour = tm[i] / 60;
            StringBuilder mins = new StringBuilder();
            Row r = new Row();
            final int fg = gg[i], ft = tt[i];
            while (i < n && tm[i] / 60 == hour) {
                if (mins.length() > 0) mins.append("  ");
                if (tm[i] % 60 < 10) mins.append('0');
                mins.append(tm[i] % 60);
                if (firstUpcoming < 0 && day == todayIx && tm[i] >= nowMin) firstUpcoming = s.rows.size();
                i++;
            }
            r.end = (hour % 24 < 10 ? "0" : "") + (hour % 24) + ":00";
            r.a = mins.toString();
            r.click = new Act(A_TRIP, patId, fg, ft, 0, pos, null);
            s.rows.add(r);
        }
        if (n == 0) s.section(L("אין נסיעות ביום הזה", "No trips on this day"));
        s.sel = Math.max(0, firstUpcoming);
        s.softL = L("יום אחר", "Other day");
        s.left = new Runnable() {
            public void run() {
                when(6);
            }
        };
        return s;
    }

    // ---- stops / near ----

    private Row stopRow(Dat.Stop st, int dist) throws IOException {
        Row r = new Row();
        r.a = st.name;
        StringBuilder b = new StringBuilder(st.city);
        if (st.code > 0) {
            if (b.length() > 0) b.append(" \u00B7 ");
            b.append(st.code);
        }
        StringBuilder ls = new StringBuilder();
        ArrayList<String> seen = new ArrayList<String>();
        for (int i = 0; i < st.refP.length && seen.size() < 8; i++) {
            String num = dat.line(dat.pat(st.refP[i]).line).num;
            if (seen.contains(num)) continue;
            seen.add(num);
            if (ls.length() > 0) ls.append(',');
            ls.append(num);
        }
        if (ls.length() > 0) {
            if (b.length() > 0) b.append(" \u00B7 ");
            b.append(L("קווים ", "lines ")).append(ls);
        }
        r.b = b.toString();
        if (dist >= 0) r.end = S.meters(dist);
        return r;
    }

    /** mode 0 = open the station, 1 = use as an end of a journey, 2 = stations near it */
    private void askStop(final int mode) {
        input(L("שם או מספר התחנה", "Station name or number"), "", new TextCb() {
            public void got(final String t) {
                final boolean one = true;
                go(new Job() {
                    public Scr run() throws Exception {
                        Scr s = stops(t, mode);
                        if (s.rows.size() == 1 && mode >= 0 && one) {
                            // a single hit: continue directly
                            return s;
                        }
                        return s;
                    }
                });
            }
        });
    }

    private Scr stops(String q, final int mode) throws IOException {
        Scr s = new Scr(Scr.STOPS);
        s.title = q;
        boolean digits = q.length() > 0;
        for (int i = 0; i < q.length(); i++) {
            if (q.charAt(i) < '0' || q.charAt(i) > '9') digits = false;
        }
        List<Integer> ids = new ArrayList<Integer>();
        if (digits && q.length() < 10) {
            int id = dat.byCode(Integer.parseInt(q));
            if (id >= 0) ids.add(Integer.valueOf(id));
        } else {
            ids = dat.findStops(Places.norm(q), 60);
        }
        for (int i = 0; i < ids.size(); i++) {
            Dat.Stop st = dat.stop(ids.get(i).intValue());
            Row r = stopRow(st, prefs.myKnown ? Dat.dist(prefs.myLat, prefs.myLon, st.lat, st.lon) : -1);
            r.sortKey = prefs.myKnown ? Dat.dist(prefs.myLat, prefs.myLon, st.lat, st.lon) : 0;
            r.click = new Act(A_STOP_CHOSEN, mode, st.id, 0, 0, 0, null);
            int k = s.rows.size();
            while (k > 0 && s.rows.get(k - 1).sortKey > r.sortKey) k--;
            s.rows.add(k, r);
        }
        if (s.rows.isEmpty()) s.sub = L("לא נמצאו תחנות", "No stations found");
        return s;
    }

    private void stopChosen(int mode, final int id) {
        try {
            final Dat.Stop st = dat.stop(id);
            if (mode == 1) {
                prefs.setMy(st.name, st.lat, st.lon);
                setEnd(pickFor, st.name, st.lat, st.lon, st.id);
            } else if (mode == 2) {
                prefs.setMy(st.name, st.lat, st.lon);
                nearAt(st.lat, st.lon, st.name);
            } else {
                go(new Job() {
                    public Scr run() throws Exception {
                        return station(id);
                    }
                });
            }
        } catch (IOException e) {
            msg(L("שגיאה", "Error"), L("קריאת הנתונים נכשלה.", "Reading the data failed."));
        }
    }

    private void nearAt(final int lat, final int lon, final String name) {
        prefs.setMy(name, lat, lon);
        popTo(Scr.HOME);
        go(new Job() {
            public Scr run() throws Exception {
                return near(lat, lon, name);
            }
        });
    }

    private Scr near(int lat, int lon, String name) throws IOException {
        List<Integer> ids = dat.near(lat, lon, 800, 30);
        Scr s = new Scr(Scr.NEAR);
        s.title = L("תחנות קרובות", "Nearby stations");
        s.sub = L("ליד ", "Near ") + name;
        for (int i = 0; i < ids.size(); i++) {
            Dat.Stop st = dat.stop(ids.get(i).intValue());
            Row r = stopRow(st, Dat.dist(lat, lon, st.lat, st.lon));
            r.click = new Act(A_STATION, st.id, 0, 0, 0, 0, null);
            s.rows.add(r);
        }
        if (ids.isEmpty()) s.sub = L("אין תחנות בטווח 800 מטר", "No stations within 800 metres");
        s.softL = L("מקום אחר", "Other place");
        s.left = act(A_NEAR_OTHER);
        return s;
    }

    private Scr nearMenu() {
        Scr m = menu(L("תחנות קרובות ל...", "Stations near..."));
        m.add(L("המיקום שלי (GPS)", "My location (GPS)"), null, act(A_NEAR_GPS));
        if (prefs.myKnown) m.add(prefs.myName, L("המקום האחרון", "The last place"), act(A_NEAR_LAST));
        m.add(L("תחנה", "A station"), L("חיפוש לפי שם או מספר", "Search by name or number"), act(A_NEAR_STOP));
        if (places != null) m.add(L("כתובת או מקום", "An address or place"), null, act(A_NEAR_PLACE));
        for (int i = 0; i < prefs.favN; i++) {
            m.add(prefs.favName[i], L("מועדף", "Favourite"), act(A_NEAR_FAV, i));
        }
        return m;
    }

    // ---- places (israel.map) ----

    private void askPlace(final int mode) {
        input(L("כתובת או מקום", "Address or place"), "", new TextCb() {
            public void got(final String t) {
                go(new Job() {
                    public Scr run() throws Exception {
                        int la = prefs.myKnown ? prefs.myLat : 31780000;
                        int lo = prefs.myKnown ? prefs.myLon : 35220000;
                        List<Places.Hit> hits = places.search(t, la, lo);
                        Scr s = new Scr(Scr.PLACES);
                        s.title = t;
                        for (int i = 0; i < hits.size(); i++) {
                            Places.Hit h = hits.get(i);
                            StringBuilder b = new StringBuilder(h.name);
                            if (h.house != null && h.house.length() > 0) b.append(' ').append(h.house);
                            if (h.city != null && h.city.length() > 0 && !h.city.equals(h.name)) b.append(", ").append(h.city);
                            s.rows.add(new Row(b.toString(), null, new Act(A_PLACE_CHOSEN, mode, 0, 0, 0, 0, h)));
                        }
                        if (hits.isEmpty()) s.sub = L("לא נמצאו תוצאות", "No results");
                        return s;
                    }
                });
            }
        });
    }

    // ---- planner ----

    private Scr planForm() {
        clock();
        Scr s = new Scr(Scr.PLAN);
        s.title = L("תכנון מסלול", "Plan a journey");
        Row r = s.add(!fromSet ? L("בחרו נקודת מוצא", "Choose where from") : fromName, L("מ:", "From:"), act(A_SET_FROM_FIELD));
        r.kind = Row.FIELD;
        r = s.add(!toSet ? L("בחרו יעד", "Choose where to") : toName, L("אל:", "To:"), act(A_SET_TO_FIELD));
        r.kind = Row.FIELD;
        r = s.add(!whenNow ? L("יציאה ב-", "Leave at ") + S.hm(whenMin) + ", " + dayName(whenDay) : L("יציאה עכשיו", "Leave now"),
                L("מתי:", "When:"), act(A_WHEN_PLAN));
        r.kind = Row.FIELD;
        if (fromSet && toSet) s.add(L("החלף כיוון", "Swap"), null, act(A_SWAP));
        r = s.add(L("חפש מסלולים", "Find journeys"), null, act(A_SEARCH));
        r.kind = Row.BUTTON;
        s.sel = !fromSet ? 0 : (!toSet ? 1 : s.rows.size() - 1);
        s.softL = L("בחר", "Select");
        return s;
    }

    private void setEnd(int which, String name, int lat, int lon, int stop) {
        if (which == 1) {
            fromName = name;
            fromLat = lat;
            fromLon = lon;
            fromStop = stop;
            fromSet = true;
        } else {
            toName = name;
            toLat = lat;
            toLon = lon;
            toStop = stop;
            toSet = true;
        }
        boolean hasPlan = false;
        for (int i = 0; i < stack.size(); i++) if (stack.get(i).kind == Scr.PLAN) hasPlan = true;
        if (hasPlan) {
            while (!stack.isEmpty() && stack.get(stack.size() - 1).kind != Scr.PLAN) stack.remove(stack.size() - 1);
            if (!stack.isEmpty()) stack.remove(stack.size() - 1);
            cur = stack.isEmpty() ? null : stack.get(stack.size() - 1);
        }
        show(planForm());
    }

    private Scr pick(int which) {
        pickFor = which;
        Scr s = new Scr(Scr.PICK);
        s.title = which == 1 ? L("מאיפה?", "Where from?") : L("לאן?", "Where to?");
        s.add(L("המיקום שלי (GPS)", "My location (GPS)"), gpsOk ? L("מיקום ידוע", "Location known") : null, act(A_PICK_GPS));
        s.add(L("חיפוש תחנה", "Find a station"), L("לפי שם או מספר", "By name or number"), act(A_PICK_STOP, 1));
        if (places != null) s.add(L("חיפוש כתובת או מקום", "Find an address or place"), L("מקובץ המפה israel.map", "From the map file israel.map"), act(A_PICK_PLACE, 1));
        if (prefs.myKnown) s.add(prefs.myName, L("המקום האחרון", "The last place"), act(A_PICK_LAST));
        for (int i = 0; i < prefs.favN; i++) {
            if (prefs.favKind[i] == Prefs.FAV_LINE) continue;
            s.add(prefs.favName[i], prefs.favKind[i] == Prefs.FAV_PLACE ? L("מקום מועדף", "Favourite place") : L("תחנה מועדפת", "Favourite station"), act(A_PICK_FAV, i));
        }
        if (!gpsOk) startGps();
        return s;
    }

    private void ends(int lat, int lon, int stop, ArrayList<Integer> ids, ArrayList<Integer> walks) throws IOException {
        List<Integer> nb = dat.near(lat, lon, prefs.maxWalk, 40);
        for (int i = 0; i < nb.size(); i++) {
            Dat.Stop st = dat.stop(nb.get(i).intValue());
            ids.add(Integer.valueOf(st.id));
            walks.add(Integer.valueOf(st.id != stop ? Planner.walkMin(Dat.dist(lat, lon, st.lat, st.lon)) : 0));
        }
        if (stop >= 0 && !ids.contains(Integer.valueOf(stop))) {
            ids.add(Integer.valueOf(stop));
            walks.add(Integer.valueOf(0));
        }
    }

    private static int[] ints(ArrayList<Integer> v) {
        int[] r = new int[v.size()];
        for (int i = 0; i < r.length; i++) r[i] = v.get(i).intValue();
        return r;
    }

    private static int firstRide(Planner.Journey j) {
        for (int i = 0; i < j.legs.length; i++) if (!j.legs[i].walk) return j.legs[i].dep;
        return Integer.MAX_VALUE;
    }

    private static int firstWalk(List<Planner.Journey> v) {
        if (v.isEmpty()) return 0;
        Planner.Journey j = v.get(0);
        if (j.legs.length > 0 && j.legs[0].walk) return j.legs[0].arr - j.legs[0].dep;
        return 0;
    }

    private Scr journeys() throws IOException {
        clock();
        ArrayList<Integer> oIds = new ArrayList<Integer>(), oWalk = new ArrayList<Integer>();
        ArrayList<Integer> dIds = new ArrayList<Integer>(), dWalk = new ArrayList<Integer>();
        ends(fromLat, fromLon, fromStop, oIds, oWalk);
        ends(toLat, toLon, toStop, dIds, dWalk);
        Scr s = new Scr(Scr.JOURNEYS);
        s.title = fromName + (S.EN ? " \u2192 " : " \u2190 ") + toName;
        s.sub = whenNow ? L("יציאה עכשיו, ", "Leaving now, ") + S.hm(whenMin) : dayName(whenDay) + ", " + S.hm(whenMin);
        int direct = Dat.dist(fromLat, fromLon, toLat, toLon);
        ArrayList<Planner.Journey> found = new ArrayList<Planner.Journey>();
        if (oIds.isEmpty() || dIds.isEmpty()) {
            s.note = L("אין תחנות בטווח הליכה מאחת הנקודות. אפשר להגדיל את מרחק ההליכה בהגדרות.",
                    "No stations within walking distance of one of the points. You can allow longer walks in the settings.");
        } else {
            planner.maxRounds = prefs.maxTransfers + 1;
            planner.destLat = toLat;
            planner.destLon = toLon;
            int day = dataDay(whenDay);
            int t = whenMin;
            int[] os = ints(oIds), ow = ints(oWalk), ds = ints(dIds), dw = ints(dWalk);
            for (int pass = 0; pass < 2 && !jobCancel; pass++) {
                List<Planner.Journey> res;
                try {
                    res = planner.plan(os, ow, ds, dw, day, dataDay(whenDay - 1), dataDay(whenDay + 1), t);
                } catch (OutOfMemoryError e) {
                    planner.free();
                    dat.dropCaches();
                    System.gc();
                    if (pass > 0 || planner.maxRounds <= 1) throw e;
                    planner.maxRounds--;
                    s.note = L("הטלפון בלי מספיק זיכרון, ולכן החיפוש הוא עם פחות החלפות.",
                            "The phone is short of memory, so fewer transfers were searched.");
                    res = planner.plan(os, ow, ds, dw, day, dataDay(whenDay - 1), dataDay(whenDay + 1), t);
                }
                int earliestRide = Integer.MAX_VALUE;
                for (int i = 0; i < res.size(); i++) {
                    Planner.Journey j = res.get(i);
                    boolean dup = false;
                    for (int k = 0; k < found.size(); k++) {
                        Planner.Journey o = found.get(k);
                        if (o.dep == j.dep && o.arr == j.arr && o.rides == j.rides) dup = true;
                    }
                    if (!dup) found.add(j);
                    int fr = firstRide(j);
                    if (fr < earliestRide) earliestRide = fr;
                }
                if (earliestRide == Integer.MAX_VALUE) break;
                t = earliestRide + 1 - firstWalk(res);
            }
            planner.free();
        }
        Collections.sort(found, new Comparator<Planner.Journey>() {
            public int compare(Planner.Journey a, Planner.Journey b) {
                if (a.arr != b.arr) return a.arr < b.arr ? -1 : 1;
                return a.rides - b.rides;
            }
        });
        if (direct < 1500) {
            Row r = s.add(L("הליכה בלבד \u00B7 ", "Walk only \u00B7 ") + S.duration(Planner.walkMin(direct)), S.meters((direct * 5) / 4), null);
            r.kind = Row.NORMAL;
        }
        for (int i = 0; i < found.size(); i++) {
            Planner.Journey j = found.get(i);
            Row r = new Row();
            r.kind = Row.JOURNEY;
            r.a = S.hm(j.dep) + "\u2013" + S.hm(j.arr);
            r.end = S.duration(j.arr - j.dep);
            int rides = 0;
            for (int k = 0; k < j.legs.length; k++) if (!j.legs[k].walk) rides++;
            r.names = new String[rides];
            r.badges = new int[rides];
            int m = 0;
            for (int k = 0; k < j.legs.length; k++) {
                if (j.legs[k].walk) continue;
                Dat.Line ln = dat.line(j.legs[k].line);
                r.names[m] = ln.num;
                r.badges[m] = agencyColor(agency(ln.agency), ln.type);
                m++;
            }
            StringBuilder b = new StringBuilder();
            if (j.rides > 1) b.append(j.rides == 2 ? L("החלפה אחת", "1 transfer") : L("2 החלפות", "2 transfers")).append(' ');
            b.append(L("\u00B7 הליכה ", "\u00B7 walk ")).append(j.walkMin).append(L(" דק'", " min"));
            r.b = b.toString();
            r.click = new Act(A_JOURNEY, 0, 0, 0, 0, 0, j);
            s.rows.add(r);
        }
        if (s.rows.isEmpty() && s.note == null) {
            s.note = L("לא נמצא מסלול בשעות הקרובות. נסו שעה אחרת, יותר החלפות או מרחק הליכה גדול יותר.",
                    "No journey found soon. Try another time, more transfers or longer walks.");
        }
        dat.dropCaches();
        return s;
    }

    private Scr journey(Planner.Journey j) throws IOException {
        Scr s = new Scr(Scr.JOURNEY);
        s.title = S.hm(j.dep) + "\u2013" + S.hm(j.arr);
        s.sub = S.duration(j.arr - j.dep) + " \u00B7 " + toName;
        s.data = j;
        for (int i = 0; i < j.legs.length; i++) {
            Planner.Leg l = j.legs[i];
            if (l.walk) {
                int d = l.arr - l.dep;
                if (d <= 0 && i > 0 && i < j.legs.length - 1) continue;
                String to = l.toStop < 0 ? toName : dat.stop(l.toStop).name;
                Row r = s.add(L("הליכה ", "Walk ") + Math.max(1, d) + L(" דק'", " min"), L("אל ", "to ") + to, null);
                r.end = S.hm(l.dep);
                r.kind = Row.WALK;
            } else {
                Dat.Line ln = dat.line(l.line);
                Dat.Stop from = dat.stop(l.fromStop);
                Dat.Stop to = dat.stop(l.toStop);
                Row r = s.add(L("עלייה ב", "Board at ") + from.name,
                        L("לכיוון ", "towards ") + l.head + " \u00B7 " + (l.alightPos - l.boardPos) + L(" תחנות", " stops"),
                        new Act(A_TRIP, l.pat, l.g, l.tr, l.shift, l.boardPos, null));
                r.badge = ln.num;
                r.badgeCol = agencyColor(agency(ln.agency), ln.type);
                r.end = S.hm(l.dep);
                Row r2 = s.add(L("ירידה ב", "Get off at ") + to.name, to.city,
                        new Act(A_TRIP, l.pat, l.g, l.tr, l.shift, l.alightPos, null));
                r2.end = S.hm(l.arr);
                r2.kind = Row.STOP_END;
                r2.pos = 2;
            }
        }
        Row r = s.add(L("הגעה ל", "Arrive at ") + toName, null, null);
        r.end = S.hm(j.arr);
        r.kind = Row.WALK;
        return s;
    }

    // ---- settings / help / file browser ----

    private Scr settings() {
        Scr s = new Scr(Scr.SETTINGS);
        s.title = L("הגדרות", "Settings");
        String[] tr = {L("בלי החלפות", "No transfers"), L("עד החלפה אחת", "Up to 1 transfer"), L("עד 2 החלפות", "Up to 2 transfers")};
        s.add(tr[prefs.maxTransfers], L("בתכנון מסלול (פחות = מהיר יותר)", "In journey planning (fewer = faster)"), act(A_SET_TRANSFERS));
        s.add(L("הליכה עד ", "Walk up to ") + S.meters(prefs.maxWalk), L("מהמוצא ומהיעד לתחנה", "From and to the stations"), act(A_SET_WALK));
        s.add(S.EN ? "\u05E2\u05D1\u05E8\u05D9\u05EA" : "English", L("שפת הממשק", "Interface language"), act(A_SET_LANG));
        s.add(L("קובץ הנתונים", "Data file"), prefs.url, act(A_SET_FILE));
        return s;
    }

    private void refreshSettings() {
        int sel = list.getSelectedItemPosition();
        Scr s = settings();
        s.sel = Math.max(0, sel);
        replace(s);
    }

    private Scr help() {
        Scr s = new Scr(Scr.HELP);
        s.title = L("עזרה ומידע", "Help and information");
        String t = S.EN
                ? "Station|Each line at the station shows its destination, the minutes to its next trip and the trips after it. Selecting a line opens the trip with all its stops and times.\n"
                + "Line|Search by number. A line shows all its stops; selecting a stop shows the station. 'Options' switches direction and shows all the day's times at a stop.\n"
                + "Journey planner|Choose where from and to: a station, an address (with israel.map on the card), a favourite or GPS. Several journeys are shown, with lines, transfers and walks.\n"
                + "Keys|Up/down and OK select, left soft key for options, right soft key (or Back) goes back. In the times screen: 4/6 previous / next day. On the home screen 0 refreshes the time.\n"
                + "Times|Times are the planned timetable, without real-time delays.\n"
                + "Updating|The data is valid for a month. Update it by replacing bus.dat on the memory card with a new version."
                : "תחנה|בתחנה מופיע כל קו עם היעד שלו, בעוד כמה דקות הוא יוצא ומתי הנסיעות הבאות. בחירה בקו פותחת את הנסיעה עם כל התחנות והשעות.\n"
                + "קו|חיפוש לפי מספר. בקו רואים את כל התחנות; בחירה בתחנה פותחת אותה. ב'אפשרויות' מחליפים כיוון ורואים את כל השעות בתחנה.\n"
                + "תכנון מסלול|בוחרים מוצא ויעד: תחנה, כתובת (אם יש בכרטיס את israel.map), מועדף או GPS. מוצגים כמה מסלולים, עם קווים, החלפות והליכה.\n"
                + "מקשים|למעלה ולמטה ואישור לבחירה, מקש שמאלי לאפשרויות, ימני (או חזרה) לחזרה. במסך שעות: 4/6 יום קודם / הבא. במסך הראשי 0 מרענן את השעה.\n"
                + "זמנים|הזמנים הם לפי לוח הזמנים המתוכנן, בלי מידע על עיכובים בזמן אמת.\n"
                + "עדכון|הנתונים בתוקף לחודש. מעדכנים על ידי החלפת הקובץ bus.dat בכרטיס הזיכרון בגרסה חדשה.";
        String[] parts = t.split("\n");
        for (int i = 0; i < parts.length; i++) {
            int bar = parts[i].indexOf('|');
            s.section(parts[i].substring(0, bar));
            s.add(parts[i].substring(bar + 1), null, null);
        }
        s.section(L("הנתונים", "The data"));
        if (dat != null) {
            int[] a = S.date(firstDay);
            int[] z = S.date(firstDay + dat.days - 1);
            s.add(L("לוחות הזמנים של משרד התחבורה, בתוקף מ-", "Ministry of Transport timetables, valid ") + a[2] + "." + a[1] + "." + a[0]
                    + L(" עד ", " to ") + z[2] + "." + z[1] + "." + z[0] + ".", null, null);
        }
        s.softL = "";
        s.left = new Runnable() {
            public void run() {
            }
        };
        return s;
    }

    private void browse(String dir) {
        browseDir = dir;
        Scr s = new Scr(Scr.BROWSE);
        s.title = dir.length() == 0 ? L("בחירת קובץ הנתונים", "Choose the data file") : dir;
        ArrayList<File> items = new ArrayList<File>();
        if (dir.length() == 0) {
            ArrayList<File> roots = DataFiles.roots(this);
            for (int i = 0; i < roots.size(); i++) {
                File f = roots.get(i);
                if (f.isDirectory() && !items.contains(f)) items.add(f);
            }
        } else {
            File d = new File(dir);
            File parent = d.getParentFile();
            Row up = new Row("..", L("תיקייה למעלה", "Up"), new Act(A_BROWSE, 0, 0, 0, 0, 0, parent == null ? "" : parent.getPath()));
            s.rows.add(up);
            File[] kids = d.listFiles();
            if (kids != null) {
                java.util.Arrays.sort(kids);
                for (int i = 0; i < kids.length; i++) {
                    if (kids[i].isDirectory() || kids[i].getName().toLowerCase().endsWith(".dat")) items.add(kids[i]);
                }
            }
        }
        for (int i = 0; i < items.size(); i++) {
            File f = items.get(i);
            if (f.isDirectory()) {
                s.rows.add(new Row(f.getName().length() == 0 ? f.getPath() : (dir.length() == 0 ? f.getPath() : f.getName()),
                        L("תיקייה", "Folder"), new Act(A_BROWSE, 0, 0, 0, 0, 0, f.getPath())));
            } else {
                s.rows.add(new Row(f.getName(), L("קובץ נתונים", "Data file"), new Act(A_OPEN_FILE, 0, 0, 0, 0, 0, f.getPath())));
            }
        }
        if (cur != null && cur.kind == Scr.BROWSE) replace(s);
        else show(s);
    }
}