package com.keyplayer.app.ui;

import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.keyplayer.app.data.Library;
import com.keyplayer.app.data.Song;
import com.keyplayer.app.service.PlaybackEngine;
import com.keyplayer.app.ui.widget.OverlayMenu;
import com.keyplayer.app.ui.widget.RowIcon;
import com.keyplayer.app.util.Dp;
import com.keyplayer.app.util.Fmt;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/**
 * סורק כפילויות (בתוך הגדרות, ספריית שירים ותגים).
 *
 * שלושה עמודים: SETUP (קריטריון וכלל שמירה), RESULT (פרטי סריקה + קבוצות + מחיקה), GROUP (עותקי קבוצה אחת).
 * כל עותק מסומן "נשאר" או "למחיקה". הסימון ההתחלתי נקבע לפי כלל השמירה (עותק אחד בכל קבוצה נשאר),
 * ואפשר לשנות ידנית (OK על עותק). אי אפשר לסמן את כל העותקים של קבוצה: תמיד נשאר אחד.
 * מחיקה: של המסומנים, או "מחק את כל הכפילויות" (סימון אוטומטי לפי הכלל ואז מחיקה). תמיד עם אישור.
 * הסריקה לפי נתוני הספרייה והקבצים (שם, אמן, משך, גודל), בלי קריאת תוכן הקבצים, ולכן מהירה.
 */
public class DuplicatesScreen extends BaseScreen {
    private static final int P_SETUP = 0, P_RESULT = 1, P_GROUP = 2;
    private static final int MAX_GROUP_ROWS = 300;
    private static final long DUR_TOL_MS = 3000L;

    private static final String[] MODES = {
            "שם שיר + אמן + משך (מומלץ)",
            "שם קובץ + גודל",
            "גודל + משך (כמעט בוודאות עותק זהה)",
            "שם שיר + אמן בלבד (פחות מדויק)"
    };
    private static final String[] MODE_SHORT = {
            "שם שיר + אמן + משך", "שם קובץ + גודל", "גודל + משך", "שם שיר + אמן"
    };
    private static final String[] KEEP = {
            "הקובץ הגדול ביותר (איכות)", "הקובץ הישן ביותר", "הקובץ החדש ביותר", "הנתיב הקצר ביותר"
    };

    /** נשמרים בזמן שהאפליקציה פתוחה. */
    private static int modeSel = 0, keepSel = 0;

    private static final class Copy {
        final Song song;
        long size, mod;

        Copy(Song s) { song = s; }
    }

    private static final class Group {
        final String name;
        final ArrayList<Copy> copies = new ArrayList<Copy>();

        Group(String name) { this.name = name; }
    }

    private final MainActivity host;
    private final ScrollView sv;
    private final LinearLayout col;
    private final ArrayList<View> rows = new ArrayList<View>();

    private int page = P_SETUP;
    private int scanId = 0;
    private boolean scanning;
    private TextView progressRow;

    private ArrayList<Group> groups = new ArrayList<Group>();
    private final HashSet<Long> marked = new HashSet<Long>();
    private Group curGroup;
    private int resultFocus = 0;
    private int scannedSongs, usedMode;
    private long scanMs;

    public DuplicatesScreen(MainActivity host) {
        super(host, Tab.MORE);
        this.host = host;
        sv = new ScrollView(host);
        sv.setFocusable(false);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        col = new LinearLayout(host);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(Dp.px(8), Dp.px(6), Dp.px(8), Dp.px(6));
        sv.addView(col, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        buildSetup(0);
    }

    // ---------------------------------------------------------------- חוזה

    @Override public String title() { return "סורק כפילויות"; }

    @Override public String softCenter() { return "בחר"; }

    @Override public String softRight() { return "חזרה"; }

    @Override
    public boolean onBack() {
        if (scanning) {
            scanId++;
            scanning = false;
            host.showHint("הסריקה בוטלה");
            buildSetup(1);
            return true;
        }
        if (page == P_GROUP) {
            buildResult(resultFocus);
            return true;
        }
        if (page == P_RESULT) {
            buildSetup(1);
            return true;
        }
        return false;
    }

    @Override
    public void onHide() {
        super.onHide();
    }

    // ---------------------------------------------------------------- עזרים

    private static CharSequence two(String title, String sub) {
        if (sub == null || sub.length() == 0) return title;
        SpannableStringBuilder sb = new SpannableStringBuilder(title);
        sb.append('\n');
        int s = sb.length();
        sb.append(sub);
        sb.setSpan(new ForegroundColorSpan(Theme.dim), s, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new RelativeSizeSpan(0.78f), s, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return sb;
    }

    private void reset(int p) {
        page = p;
        col.removeAllViews();
        rows.clear();
        progressRow = null;
        sv.scrollTo(0, 0);
    }

    private TextView addRow(CharSequence text, int icon, View.OnClickListener click) {
        TextView r = new TextView(host);
        r.setText(text);
        Theme.styleRow(r);
        if (icon >= 0) RowIcon.apply(r, icon, Theme.accent);
        if (click != null) r.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(Dp.px(2), Dp.px(3), Dp.px(2), Dp.px(3));
        col.addView(r, lp);
        rows.add(r);
        return r;
    }

    private void note(String text) {
        TextView t = new TextView(host);
        t.setText(text);
        t.setTextColor(Theme.dim);
        t.setTextSize(12);
        t.setPadding(Dp.px(8), Dp.px(3), Dp.px(8), Dp.px(3));
        col.addView(t);
    }

    private void header(String text) {
        TextView t = new TextView(host);
        t.setText(text);
        t.setTextColor(Theme.accent);
        t.setTextSize(13);
        t.setPadding(Dp.px(8), Dp.px(8), Dp.px(8), Dp.px(2));
        col.addView(t);
    }

    private void finish(int focusIdx) {
        if (rows.isEmpty()) return;
        rows.get(Math.max(0, Math.min(focusIdx, rows.size() - 1))).requestFocus();
    }

    private static String plural(int n) { return n == 1 ? "עותק אחד" : n + " עותקים"; }

    // ---------------------------------------------------------------- עמוד הגדרות

    private void buildSetup(int focus) {
        reset(P_SETUP);
        note("הסורק מחפש שירים שנראים כמו אותו שיר במספר קבצים. הוא לא מוחק כלום לפני שתאשר.");
        addRow(two("קריטריון זיהוי", MODES[modeSel]), RowIcon.TAG, new View.OnClickListener() {
            @Override public void onClick(View v) { pickMode((TextView) v); }
        });
        addRow(two("איזה עותק נשאר", KEEP[keepSel]), RowIcon.SLIDERS, new View.OnClickListener() {
            @Override public void onClick(View v) { pickKeep((TextView) v); }
        });
        addRow(two("התחל סריקה", "בודק את כל הספרייה"), RowIcon.SCAN, new View.OnClickListener() {
            @Override public void onClick(View v) { startScan(); }
        });
        if (groups.size() > 0) {
            addRow(two("חזרה לתוצאות האחרונות", groups.size() + " קבוצות"), RowIcon.PLAYLIST,
                    new View.OnClickListener() {
                        @Override public void onClick(View v) { buildResult(0); }
                    });
        }
        finish(focus);
    }

    private void pickMode(final TextView row) {
        String[] labels = new String[MODES.length];
        for (int i = 0; i < labels.length; i++) labels[i] = (i == modeSel ? "\u25CF " : "") + MODES[i];
        host.showMenu("קריטריון זיהוי", labels, new OverlayMenu.Listener() {
            @Override public void onPick(int index) {
                modeSel = index;
                row.setText(two("קריטריון זיהוי", MODES[modeSel]));
            }

            @Override public void onDismiss() {}
        });
    }

    private void pickKeep(final TextView row) {
        String[] labels = new String[KEEP.length];
        for (int i = 0; i < labels.length; i++) labels[i] = (i == keepSel ? "\u25CF " : "") + KEEP[i];
        host.showMenu("איזה עותק נשאר", labels, new OverlayMenu.Listener() {
            @Override public void onPick(int index) {
                keepSel = index;
                if (page == P_SETUP) {
                    row.setText(two("איזה עותק נשאר", KEEP[keepSel]));
                } else {
                    autoMark();
                    if (page == P_GROUP) buildGroup(curGroup, 0);
                    else buildResult(resultFocus);
                    host.showHint("הסימון עודכן לפי הכלל");
                }
            }

            @Override public void onDismiss() {}
        });
    }

    // ---------------------------------------------------------------- סריקה

    private void startScan() {
        if (scanning) return;
        scanning = true;
        final int myId = ++scanId;
        final int mode = modeSel;
        reset(P_SETUP);
        progressRow = addRow(two("סורק...", "טוען את רשימת השירים"), RowIcon.SCAN, null);
        note("Back מבטל את הסריקה.");
        finish(0);
        final long t0 = System.currentTimeMillis();
        Library.get(host).loadAllSongs(new Library.Callback<List<Song>>() {
            @Override public void done(final List<Song> all) {
                if (myId != scanId) return;
                new Thread(new Runnable() {
                    @Override public void run() { compute(myId, mode, all, t0); }
                }).start();
            }
        });
    }

    private void progress(final int myId, final String sub) {
        host.runOnUiThread(new Runnable() {
            @Override public void run() {
                if (myId == scanId && progressRow != null) progressRow.setText(two("סורק...", sub));
            }
        });
    }

    private static String stripExt(String n) {
        int dot = n.lastIndexOf('.');
        return dot > 0 ? n.substring(0, dot) : n;
    }

    /** מנרמל טקסט: אותיות וספרות בלבד, אותיות קטנות. */
    private static String norm(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (Character.isLetterOrDigit(ch)) sb.append(Character.toLowerCase(ch));
        }
        return sb.toString();
    }

    /** שם קובץ בלי סיומת ובלי סיומות של העתקה: " (2)", "- copy", "העתק". */
    private static String fileKey(Song s) {
        String n = s.fileName.length() > 0 ? s.fileName : s.path.substring(s.path.lastIndexOf('/') + 1);
        n = stripExt(n).toLowerCase();
        n = n.replaceAll("\\s*\\(\\d+\\)\\s*$", "").replaceAll("[\\s\\-_]*(copy|העתק)(\\s*\\d+)?\\s*$", "");
        return norm(n);
    }

    private static String titleKey(Song s) {
        String t = s.title.length() > 0 ? s.title : stripExt(s.fileName.length() > 0 ? s.fileName : s.path);
        return norm(t) + "|" + norm(s.artist);
    }

    private void compute(final int myId, final int mode, List<Song> all, long t0) {
        boolean needSize = mode == 1 || mode == 2;
        ArrayList<Song> songs = new ArrayList<Song>();
        for (Song s : all) {
            if (s.path != null && s.path.startsWith("/")) songs.add(s);
        }
        HashMap<Long, long[]> info = new HashMap<Long, long[]>();   // id -> {size, modified}
        if (needSize) {
            for (int i = 0; i < songs.size(); i++) {
                if (myId != scanId) return;
                Song s = songs.get(i);
                File f = new File(s.path);
                info.put(Long.valueOf(s.id), new long[]{f.length(), f.lastModified()});
                if (i % 250 == 0) progress(myId, "בודק קבצים " + i + " מתוך " + songs.size());
            }
        }
        // קיבוץ ראשוני לפי מפתח
        LinkedHashMapCompat buckets = new LinkedHashMapCompat();
        for (Song s : songs) {
            String key;
            if (mode == 0 || mode == 3) {
                key = titleKey(s);
                if (key.length() <= 1) continue;
            } else if (mode == 1) {
                long[] in = info.get(Long.valueOf(s.id));
                if (in == null || in[0] <= 0) continue;
                key = fileKey(s) + "|" + in[0];
                if (fileKey(s).length() == 0) continue;
            } else {
                long[] in = info.get(Long.valueOf(s.id));
                if (in == null || in[0] <= 0) continue;
                key = String.valueOf(in[0]);
            }
            buckets.add(key, s);
        }
        progress(myId, "מצרף עותקים");
        final ArrayList<Group> found = new ArrayList<Group>();
        for (ArrayList<Song> b : buckets.values()) {
            if (myId != scanId) return;
            if (b.size() < 2) continue;
            if (mode == 0 || mode == 2) {
                // אותו מפתח ומשך קרוב (עד 3 שניות)
                Collections.sort(b, new Comparator<Song>() {
                    @Override public int compare(Song x, Song y) { return x.durationMs - y.durationMs; }
                });
                ArrayList<Song> run = new ArrayList<Song>();
                for (int i = 0; i < b.size(); i++) {
                    if (!run.isEmpty() && b.get(i).durationMs - run.get(run.size() - 1).durationMs > DUR_TOL_MS) {
                        addGroup(found, run, info);
                        run = new ArrayList<Song>();
                    }
                    run.add(b.get(i));
                }
                addGroup(found, run, info);
            } else {
                addGroup(found, b, info);
            }
        }
        // פרטי גודל ותאריך לכל העותקים שנמצאו (אם עוד לא נאספו)
        for (Group g : found) {
            for (Copy c : g.copies) {
                long[] in = info.get(Long.valueOf(c.song.id));
                if (in == null) {
                    File f = new File(c.song.path);
                    in = new long[]{f.length(), f.lastModified()};
                }
                c.size = in[0];
                c.mod = in[1];
            }
        }
        Collections.sort(found, new Comparator<Group>() {
            @Override public int compare(Group a, Group b) {
                return a.name.compareToIgnoreCase(b.name);
            }
        });
        final int total = songs.size();
        final long ms = System.currentTimeMillis() - t0;
        host.runOnUiThread(new Runnable() {
            @Override public void run() {
                if (myId != scanId) return;
                scanning = false;
                groups = found;
                marked.clear();
                scannedSongs = total;
                usedMode = mode;
                scanMs = ms;
                autoMark();
                resultFocus = 0;
                if (groups.isEmpty()) {
                    host.showHint("לא נמצאו כפילויות");
                    buildSetup(2);
                } else {
                    buildResult(0);
                }
            }
        });
    }

    private void addGroup(ArrayList<Group> out, ArrayList<Song> songs, HashMap<Long, long[]> info) {
        if (songs.size() < 2) return;
        Song first = songs.get(0);
        Group g = new Group(first.displayTitle() + (first.artist.length() > 0 ? " \u00B7 " + first.artist : ""));
        for (Song s : songs) g.copies.add(new Copy(s));
        out.add(g);
    }

    /** מפה שומרת סדר הכנסה, ללא תלות בגרסת Java. */
    private static final class LinkedHashMapCompat {
        private final java.util.LinkedHashMap<String, ArrayList<Song>> m =
                new java.util.LinkedHashMap<String, ArrayList<Song>>();

        void add(String key, Song s) {
            ArrayList<Song> l = m.get(key);
            if (l == null) {
                l = new ArrayList<Song>();
                m.put(key, l);
            }
            l.add(s);
        }

        java.util.Collection<ArrayList<Song>> values() { return m.values(); }
    }

    // ---------------------------------------------------------------- סימון

    private Copy keeper(Group g) {
        Copy best = null;
        for (Copy c : g.copies) {
            if (best == null || better(c, best)) best = c;
        }
        return best;
    }

    private boolean better(Copy a, Copy b) {
        int r = 0;
        if (keepSel == 0) r = a.size > b.size ? 1 : (a.size < b.size ? -1 : 0);
        else if (keepSel == 1) r = a.mod < b.mod ? 1 : (a.mod > b.mod ? -1 : 0);
        else if (keepSel == 2) r = a.mod > b.mod ? 1 : (a.mod < b.mod ? -1 : 0);
        if (r != 0) return r > 0;
        return a.song.path.length() < b.song.path.length();   // שוויון: נתיב קצר יותר
    }

    private void autoMark() {
        marked.clear();
        for (Group g : groups) {
            Copy k = keeper(g);
            for (Copy c : g.copies) {
                if (c != k) marked.add(Long.valueOf(c.song.id));
            }
        }
    }

    private int markedIn(Group g) {
        int n = 0;
        for (Copy c : g.copies) {
            if (marked.contains(Long.valueOf(c.song.id))) n++;
        }
        return n;
    }

    private ArrayList<Song> markedSongs(Group only) {
        ArrayList<Song> out = new ArrayList<Song>();
        for (Group g : groups) {
            if (only != null && g != only) continue;
            for (Copy c : g.copies) {
                if (marked.contains(Long.valueOf(c.song.id))) out.add(c.song);
            }
        }
        return out;
    }

    private long markedBytes(Group only) {
        long b = 0;
        for (Group g : groups) {
            if (only != null && g != only) continue;
            for (Copy c : g.copies) {
                if (marked.contains(Long.valueOf(c.song.id))) b += c.size;
            }
        }
        return b;
    }

    // ---------------------------------------------------------------- עמוד תוצאות

    private void buildResult(int focus) {
        reset(P_RESULT);
        int copies = 0;
        for (Group g : groups) copies += g.copies.size();
        int extra = copies - groups.size();
        long reclaim = 0;
        for (Group g : groups) {
            Copy k = keeper(g);
            for (Copy c : g.copies) {
                if (c != k) reclaim += c.size;
            }
        }
        header("פרטי הסריקה");
        note("נסרקו " + scannedSongs + " שירים \u00B7 קריטריון: " + MODE_SHORT[usedMode]);
        note(groups.size() + " קבוצות \u00B7 " + copies + " קבצים \u00B7 " + extra + " עותקים מיותרים");
        note("שטח שאפשר לפנות: " + Fmt.size(reclaim) + " \u00B7 זמן סריקה: "
                + (scanMs < 1000 ? "פחות משנייה" : (scanMs / 1000) + " שניות"));

        header("פעולות");
        int mk = markedSongs(null).size();
        addRow(two("מחק את המסומנים", mk + " קבצים \u00B7 " + Fmt.size(markedBytes(null))), RowIcon.TRASH,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        resultFocus = rows.indexOf(v);
                        confirmDelete(markedSongs(null), false);
                    }
                });
        addRow(two("מחק את כל הכפילויות", "משאיר עותק אחד בכל קבוצה לפי הכלל"), RowIcon.TRASH,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        resultFocus = rows.indexOf(v);
                        autoMark();
                        confirmDelete(markedSongs(null), true);
                    }
                });
        addRow(two("כלל שמירה", KEEP[keepSel] + " (מעדכן את הסימון)"), RowIcon.SLIDERS,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        resultFocus = rows.indexOf(v);
                        pickKeep((TextView) v);
                    }
                });
        addRow("נקה את כל הסימונים", RowIcon.CLOSE, new View.OnClickListener() {
            @Override public void onClick(View v) {
                marked.clear();
                host.showHint("הסימונים נוקו");
                buildResult(rows.indexOf(v));
            }
        });
        addRow("סרוק מחדש / שנה קריטריון", RowIcon.SCAN, new View.OnClickListener() {
            @Override public void onClick(View v) { buildSetup(1); }
        });

        header("קבוצות (OK לפתיחה ובחירת מה למחוק)");
        int shown = Math.min(groups.size(), MAX_GROUP_ROWS);
        for (int i = 0; i < shown; i++) {
            final Group g = groups.get(i);
            int del = markedIn(g);
            TextView r = addRow(two(g.name, plural(g.copies.size()) + " \u00B7 "
                    + (del == 0 ? "ללא סימון למחיקה" : del + " למחיקה")), -1, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    resultFocus = rows.indexOf(v);
                    buildGroup(g, 0);
                }
            });
            if (del == 0) r.setTextColor(Theme.dim);
        }
        if (groups.size() > shown) note("מוצגות " + shown + " קבוצות מתוך " + groups.size()
                + ". \"מחק את כל הכפילויות\" חל על כולן.");
        finish(Math.min(focus, rows.size() - 1));
    }

    // ---------------------------------------------------------------- עמוד קבוצה

    private void buildGroup(final Group g, int focus) {
        curGroup = g;
        reset(P_GROUP);
        header(g.name);
        note("OK: מחליף בין \"נשאר\" ל\"למחיקה\". OK ארוך: עוד פעולות. תמיד נשאר עותק אחד לפחות.");
        for (int i = 0; i < g.copies.size(); i++) {
            final Copy c = g.copies.get(i);
            boolean del = marked.contains(Long.valueOf(c.song.id));
            String name = c.song.fileName.length() > 0 ? c.song.fileName : c.song.path.substring(c.song.path.lastIndexOf('/') + 1);
            String sub = Fmt.size(c.size) + " \u00B7 " + Fmt.duration(c.song.durationMs)
                    + (c.mod > 0 ? " \u00B7 " + Fmt.dateTime(c.mod) : "") + "\n" + Fmt.ltr(c.song.folder);
            TextView r = addRow(two((del ? "\u2718 למחיקה \u00B7 " : "\u2714 נשאר \u00B7 ") + Fmt.ltr(name), sub),
                    -1, new View.OnClickListener() {
                        @Override public void onClick(View v) { toggle(g, c, rows.indexOf(v)); }
                    });
            if (del) r.setTextColor(Theme.dim);
            r.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    copyMenu(g, c, rows.indexOf(v));
                    return true;
                }
            });
        }
        int del = markedIn(g);
        addRow(two("מחק את המסומנים בקבוצה", del + " קבצים \u00B7 " + Fmt.size(markedBytes(g))), RowIcon.TRASH,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { confirmDelete(markedSongs(g), false); }
                });
        addRow("סמן לפי הכלל (" + KEEP[keepSel] + ")", RowIcon.SLIDERS, new View.OnClickListener() {
            @Override public void onClick(View v) {
                Copy k = keeper(g);
                for (Copy c : g.copies) {
                    Long id = Long.valueOf(c.song.id);
                    if (c == k) marked.remove(id);
                    else marked.add(id);
                }
                buildGroup(g, rows.indexOf(v));
            }
        });
        finish(focus);
    }

    private void toggle(Group g, Copy c, int idx) {
        Long id = Long.valueOf(c.song.id);
        if (marked.contains(id)) {
            marked.remove(id);
        } else {
            if (markedIn(g) >= g.copies.size() - 1) {
                host.showHint("חייב להישאר עותק אחד לפחות");
                return;
            }
            marked.add(id);
        }
        buildGroup(g, idx);
    }

    private void copyMenu(final Group g, final Copy c, final int idx) {
        host.showMenu("עותק", new String[]{"השאר רק את זה", "נגן", "פרטי קובץ"}, new OverlayMenu.Listener() {
            @Override public void onPick(int index) {
                if (index == 0) {
                    for (Copy x : g.copies) {
                        Long id = Long.valueOf(x.song.id);
                        if (x == c) marked.remove(id);
                        else marked.add(id);
                    }
                    buildGroup(g, idx);
                } else if (index == 1) {
                    ArrayList<Song> one = new ArrayList<Song>();
                    one.add(c.song);
                    PlaybackEngine.get(host).playSongs(one, 0);
                } else {
                    host.songActions().showDetails(c.song);
                }
            }

            @Override public void onDismiss() {}
        });
    }

    // ---------------------------------------------------------------- מחיקה

    private void confirmDelete(final List<Song> list, boolean all) {
        if (list.isEmpty()) {
            host.showHint("אין קבצים מסומנים למחיקה");
            return;
        }
        long bytes = 0;
        HashSet<Long> ids = new HashSet<Long>();
        for (Song s : list) ids.add(Long.valueOf(s.id));
        for (Group g : groups) {
            for (Copy c : g.copies) {
                if (ids.contains(Long.valueOf(c.song.id))) bytes += c.size;
            }
        }
        String t = "למחוק לצמיתות " + list.size() + " קבצים (" + Fmt.size(bytes) + ")?";
        host.showMenu(t, new String[]{"ביטול", all ? "מחק את כל הכפילויות" : "מחק את המסומנים"},
                new OverlayMenu.Listener() {
                    @Override public void onPick(int index) {
                        if (index == 1) runDelete(list);
                    }

                    @Override public void onDismiss() {}
                });
    }

    private void runDelete(final List<Song> list) {
        final HashSet<Long> ids = new HashSet<Long>();
        for (Song s : list) ids.add(Long.valueOf(s.id));
        PlaybackEngine engine = PlaybackEngine.get(host);
        for (int i = engine.queueSize() - 1; i >= 0; i--) {
            Song q = engine.songAt(i);
            if (q != null && ids.contains(Long.valueOf(q.id))) engine.removeAt(i);
        }
        host.showHint("מוחק...");
        Library.get(host).deleteSongs(new ArrayList<Song>(list), new Library.Callback<Library.FileResult>() {
            @Override public void done(Library.FileResult r) {
                HashSet<Long> gone = new HashSet<Long>(r.ids);
                ArrayList<Group> keep = new ArrayList<Group>();
                for (Group g : groups) {
                    for (int i = g.copies.size() - 1; i >= 0; i--) {
                        if (gone.contains(Long.valueOf(g.copies.get(i).song.id))) g.copies.remove(i);
                    }
                    if (g.copies.size() >= 2) keep.add(g);
                }
                groups = keep;
                marked.removeAll(gone);
                host.showHint("נמחקו " + r.ids.size() + (r.failed > 0 ? " \u00B7 נכשלו " + r.failed : ""));
                if (groups.isEmpty()) buildSetup(2);
                else buildResult(0);
            }
        });
    }
}
