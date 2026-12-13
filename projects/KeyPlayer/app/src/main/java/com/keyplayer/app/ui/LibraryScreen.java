package com.keyplayer.app.ui;

import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.keyplayer.app.data.Library;
import com.keyplayer.app.data.Prefs;
import com.keyplayer.app.data.ScanResult;
import com.keyplayer.app.ui.widget.OverlayMenu;
import com.keyplayer.app.util.Dp;
import com.keyplayer.app.util.Fmt;
import com.keyplayer.app.util.KeyAction;
import com.keyplayer.app.util.Storage;

import java.io.File;
import java.io.FileFilter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;

/**
 * מסך ספרייה (שלב 2). יושב זמנית בכרטיסיית "עוד" כדי שאפשר יהיה לבדוק את הסריקה:
 * מספרים, התקדמות סריקה, סריקה אוטומטית, תיקיות לסריקה/מוחרגות, סינון קבצים קטנים.
 * בשלבים 13-14 ההגדרות האלה עוברות למסך ההגדרות (קטגוריית "ספרייה"), והמסך הזה נשאר כלי אבחון.
 *
 * שני מצבים: MAIN (רשימת שורות) ובורר תיקיות (PICK_INC / PICK_EXC).
 * בבורר: OK נכנס לתיקייה, OK ארוך או * מסמנים/מבטלים סימון, Back עולה רמה.
 */
public class LibraryScreen extends BaseScreen implements Library.Listener {
    private static final int MAIN = 0, PICK_INC = 1, PICK_EXC = 2;
    private static final int[] SIZE_CHOICES_KB = {50, 100, 300, 500, 1024};
    private static final int[] DURATION_CHOICES_SEC = {10, 20, 30, 60, 120};

    private final MainActivity host;
    private final Library lib;
    private final ScrollView sv;
    private final LinearLayout col;

    private int mode = MAIN;
    private Library.Stats stats;
    private File pickerDir;                       // null = רשימת האחסונים
    private HashMap<String, Integer> folderTotals = new HashMap<String, Integer>();

    private TextView rSongs, rCounts1, rCounts2, rScan, rDeep, rAuto, rInc, rExc,
            rSmall, rSize, rDur, rAll, rLast, rDetail;

    public LibraryScreen(MainActivity host) {
        super(host, Tab.MORE);
        this.host = host;
        this.lib = Library.get(host);

        sv = new ScrollView(host);
        sv.setFocusable(false);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);

        col = new LinearLayout(host);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(8), dp(6), dp(8), dp(6));
        sv.addView(col, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        buildMain();
    }

    // ---------------------------------------------------------------- מחזור חיים

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        lib.addListener(this);
        reloadStats();
        if (mode == MAIN) refreshMain();
    }

    @Override
    protected void onDetachedFromWindow() {
        lib.removeListener(this);
        super.onDetachedFromWindow();
    }

    @Override
    public String title() { return "עוד · ספרייה"; }

    @Override
    public String softCenter() { return mode == MAIN ? "בחר" : "פתח"; }

    @Override
    public String softRight() { return mode == MAIN ? null : "חזרה"; }

    // ---------------------------------------------------------------- Library.Listener

    @Override
    public void onScanProgress(String phase, int done, int total) {
        if (mode == MAIN) updateScanRow();
    }

    @Override
    public void onScanFinished(ScanResult r) {
        reloadStats();
        if (mode == MAIN) refreshMain();
    }

    private void reloadStats() {
        lib.loadStats(new Library.Callback<Library.Stats>() {
            @Override public void done(Library.Stats s) {
                stats = s;
                if (mode == MAIN) refreshMain();
            }
        });
    }

    // ---------------------------------------------------------------- מסך ראשי

    private void buildMain() {
        mode = MAIN;
        col.removeAllViews();

        rSongs = row("", null, true);
        rCounts1 = row("", null, true);
        rCounts2 = row("", null, true);

        rScan = row("", new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (lib.isScanning()) host.showHint("סריקה כבר רצה");
                else host.startScan(true, false);
                updateScanRow();
            }
        }, false);
        rDeep = row("סריקה עמוקה (קבצים שחסרים ב-MediaStore)", new View.OnClickListener() {
            @Override public void onClick(View v) {
                host.startScan(false, true);
                updateScanRow();
            }
        }, false);
        rAuto = row("", new View.OnClickListener() {
            @Override public void onClick(View v) {
                Prefs.setAutoScan(host, !Prefs.autoScan(host));
                refreshMain();
            }
        }, false);
        rInc = row("", new View.OnClickListener() {
            @Override public void onClick(View v) { showPicker(PICK_INC); }
        }, false);
        rExc = row("", new View.OnClickListener() {
            @Override public void onClick(View v) { showPicker(PICK_EXC); }
        }, false);
        rSmall = row("", new View.OnClickListener() {
            @Override public void onClick(View v) {
                Prefs.setSkipSmall(host, !Prefs.skipSmall(host));
                refreshMain();
                lib.requestScan(1500, true);
            }
        }, false);
        rSize = row("", new View.OnClickListener() {
            @Override public void onClick(View v) { chooseSize(); }
        }, false);
        rDur = row("", new View.OnClickListener() {
            @Override public void onClick(View v) { chooseDuration(); }
        }, false);
        rAll = row("", new View.OnClickListener() {
            @Override public void onClick(View v) {
                Prefs.setAllAudio(host, !Prefs.allAudio(host));
                refreshMain();
                lib.requestScan(1500, true);
            }
        }, false);
        rLast = row("", null, true);
        rDetail = row("", null, true);

        refreshMain();
        rScan.requestFocus();
    }

    private void refreshMain() {
        if (rSongs == null) return;
        if (stats == null) {
            rSongs.setText("טוען נתוני ספרייה…");
            rCounts1.setText("");
            rCounts2.setText("");
        } else {
            rSongs.setText("שירים: " + Fmt.count(stats.songs) + "  ·  " + Fmt.duration(stats.durationMs)
                    + "  ·  " + Fmt.size(stats.sizeBytes));
            rCounts1.setText("אמנים: " + Fmt.count(stats.artists) + "  ·  אלבומים: " + Fmt.count(stats.albums)
                    + "  ·  תיקיות: " + Fmt.count(stats.folders));
            rCounts2.setText("סגנונות: " + Fmt.count(stats.genres) + "  ·  מלחינים: " + Fmt.count(stats.composers)
                    + "  ·  אמני אלבום: " + Fmt.count(stats.albumArtists));
        }
        updateScanRow();

        rAuto.setText("סריקה אוטומטית (בפתיחה ובשינוי): " + (Prefs.autoScan(host) ? "פעילה" : "כבויה"));
        int inc = Prefs.scanIncludes(host).size();
        int exc = Prefs.scanExcludes(host).size();
        rInc.setText("תיקיות לסריקה: " + (inc == 0 ? "כל האחסון" : inc + " תיקיות"));
        rExc.setText("תיקיות מוחרגות: " + (exc == 0 ? "אין" : exc + " תיקיות"));
        boolean small = Prefs.skipSmall(host);
        rSmall.setText("אל תכלול קבצים קטנים: " + (small ? "פעיל" : "כבוי"));
        rSize.setText("גודל מינימלי: " + sizeLabel(Prefs.minSizeKb(host)) + (small ? "" : "  (כבוי)"));
        rDur.setText("משך מינימלי: " + Prefs.minDurationSec(host) + " שניות" + (small ? "" : "  (כבוי)"));
        rAll.setText("כלול גם שמע שאינו מוזיקה: " + (Prefs.allAudio(host) ? "כן" : "לא"));

        long t = Prefs.lastScanTime(host);
        rLast.setText("סריקה אחרונה: " + (t == 0 ? "טרם בוצעה" : Fmt.dateTime(t)));
        ScanResult r = lib.lastResult();
        String detail = r != null ? r.summary() : Prefs.lastScanSummary(host);
        if (r != null && r.error != null) detail = "הסריקה האחרונה נכשלה: " + r.errorText();
        rDetail.setText(detail.length() == 0 ? "אין פרטים עדיין" : detail);
    }

    private void updateScanRow() {
        if (rScan == null) return;
        if (lib.isScanning()) {
            int t = lib.progressTotal();
            int d = lib.progressDone();
            String s = lib.phase();
            if (t > 0) s += "  " + (d * 100L / t) + "%  (" + d + "/" + t + ")";
            else if (d > 0) s += "  (" + d + ")";
            rScan.setText(s);
        } else {
            rScan.setText("סרוק ספרייה עכשיו");
        }
    }

    private static String sizeLabel(int kb) {
        return kb >= 1024 ? (kb / 1024) + " MB" : kb + " KB";
    }

    private void chooseSize() {
        final String[] labels = new String[SIZE_CHOICES_KB.length];
        for (int i = 0; i < labels.length; i++) labels[i] = sizeLabel(SIZE_CHOICES_KB[i]);
        host.showMenu("גודל מינימלי", labels, new OverlayMenu.Listener() {
            @Override public void onPick(int index) {
                Prefs.setMinSizeKb(host, SIZE_CHOICES_KB[index]);
                Prefs.setSkipSmall(host, true);
                refreshMain();
                lib.requestScan(1500, true);
            }
            @Override public void onDismiss() {}
        });
    }

    private void chooseDuration() {
        final String[] labels = new String[DURATION_CHOICES_SEC.length];
        for (int i = 0; i < labels.length; i++) labels[i] = DURATION_CHOICES_SEC[i] + " שניות";
        host.showMenu("משך מינימלי", labels, new OverlayMenu.Listener() {
            @Override public void onPick(int index) {
                Prefs.setMinDurationSec(host, DURATION_CHOICES_SEC[index]);
                Prefs.setSkipSmall(host, true);
                refreshMain();
                lib.requestScan(1500, true);
            }
            @Override public void onDismiss() {}
        });
    }

    // ---------------------------------------------------------------- בורר תיקיות

    private void showPicker(int m) {
        mode = m;
        pickerDir = null;
        folderTotals = new HashMap<String, Integer>();
        renderPicker(null);
        host.refreshSoftKeys();
        lib.loadFolderTotals(new Library.Callback<HashMap<String, Integer>>() {
            @Override public void done(HashMap<String, Integer> totals) {
                folderTotals = totals;
                if (mode != MAIN) renderPicker(focusedPath());
            }
        });
    }

    private boolean isInclude() { return mode == PICK_INC; }

    private List<String> marks() {
        return isInclude() ? Prefs.scanIncludes(host) : Prefs.scanExcludes(host);
    }

    private void renderPicker(String focusPath) {
        col.removeAllViews();

        TextView head = new TextView(host);
        String t = isInclude() ? "תיקיות לסריקה" : "תיקיות מוחרגות";
        if (pickerDir != null) t += "\n" + Fmt.ltr(pickerDir.getAbsolutePath());
        head.setText(t);
        head.setTextColor(Theme.accent);
        head.setTextSize(13);
        head.setPadding(dp(8), dp(4), dp(8), dp(2));
        col.addView(head);

        TextView hint = new TextView(host);
        hint.setText("OK: כניסה  ·  OK ארוך או *: סימון  ·  חזרה: למעלה");
        hint.setTextColor(Theme.dim);
        hint.setTextSize(11);
        hint.setPadding(dp(8), 0, dp(8), dp(4));
        col.addView(hint);

        final List<String> marked = marks();
        final ArrayList<File> dirs = new ArrayList<File>();
        final ArrayList<String> names = new ArrayList<String>();
        if (pickerDir == null) {
            for (Storage.Root r : Storage.roots(host)) {
                dirs.add(r.dir);
                names.add(r.label);
            }
        } else {
            File[] kids = pickerDir.listFiles(new FileFilter() {
                @Override public boolean accept(File f) {
                    return f.isDirectory() && !f.getName().startsWith(".");
                }
            });
            if (kids != null) {
                Arrays_sort(kids);
                for (File k : kids) {
                    dirs.add(k);
                    names.add(k.getName());
                }
            }
        }

        TextView first = null, target = null;
        for (int i = 0; i < dirs.size(); i++) {
            final File d = dirs.get(i);
            String abs = d.getAbsolutePath();
            Integer cnt = folderTotals.get(abs);
            String text = (marked.contains(abs) ? "[x]  " : "[ ]  ") + names.get(i)
                    + (cnt != null ? "   ·   " + cnt + " שירים" : "");
            TextView r = row(text, null, false);
            r.setTag(abs);
            r.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { enter(d); }
            });
            r.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    folderMenu(d);
                    return true;
                }
            });
            if (first == null) first = r;
            if (focusPath != null && focusPath.equals(abs)) target = r;
        }
        if (first == null) {
            TextView empty = new TextView(host);
            empty.setText("אין תיקיות משנה");
            empty.setTextColor(Theme.dim);
            empty.setTextSize(13);
            empty.setPadding(dp(8), dp(8), dp(8), dp(8));
            col.addView(empty);
        } else {
            (target != null ? target : first).requestFocus();
        }
    }

    // שמרנו על שם מקורי כדי לא לייבא java.util.Arrays רק בשביל מיון אחד
    private static void Arrays_sort(File[] files) {
        ArrayList<File> list = new ArrayList<File>();
        Collections.addAll(list, files);
        Collections.sort(list, new Comparator<File>() {
            @Override public int compare(File a, File b) {
                return a.getName().compareToIgnoreCase(b.getName());
            }
        });
        for (int i = 0; i < files.length; i++) files[i] = list.get(i);
    }

    private String focusedPath() {
        View f = findFocus();
        if (f != null && f.getTag() instanceof String) return (String) f.getTag();
        return null;
    }

    private void enter(File d) {
        pickerDir = d;
        renderPicker(null);
    }

    private void folderMenu(final File d) {
        final boolean isMarked = marks().contains(d.getAbsolutePath());
        String[] labels = {"פתח", isMarked ? "בטל סימון" : "סמן"};
        host.showMenu(names(d), labels, new OverlayMenu.Listener() {
            @Override public void onPick(int index) {
                if (index == 0) enter(d);
                else toggleMark(d);
            }
            @Override public void onDismiss() {}
        });
    }

    private static String names(File d) {
        return d.getName().length() == 0 ? d.getAbsolutePath() : d.getName();
    }

    private void toggleMark(File d) {
        ArrayList<String> list = new ArrayList<String>(marks());
        String p = d.getAbsolutePath();
        boolean wasMarked = list.remove(p);
        if (!wasMarked) list.add(p);
        if (isInclude()) Prefs.setScanIncludes(host, list);
        else Prefs.setScanExcludes(host, list);
        host.showHint(wasMarked ? "הסימון בוטל" : "סומן");
        renderPicker(p);
        lib.requestScan(2500, true);
    }

    private boolean isRoot(File f) {
        String p = f.getAbsolutePath();
        for (Storage.Root r : Storage.roots(host)) {
            if (r.abs.equals(p)) return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- מקשים

    @Override
    public boolean onAction(KeyAction a) {
        if (mode != MAIN && a == KeyAction.SELECT_TOGGLE) {
            String p = focusedPath();
            if (p != null) toggleMark(new File(p));
            return true;
        }
        return super.onAction(a);
    }

    @Override
    public boolean onBack() {
        if (mode == MAIN) return false;
        if (pickerDir != null) {
            File cur = pickerDir;
            File par = cur.getParentFile();
            pickerDir = (par == null || isRoot(cur)) ? null : par;
            renderPicker(cur.getAbsolutePath());
            return true;
        }
        buildMain();
        return true;
    }

    // ---------------------------------------------------------------- עזרים

    /** שורה שניתנת לפוקוס. info = שורת מידע (עמומה, בלי פעולה) שעדיין ניתנת לפוקוס כדי שהגלילה תגיע אליה. */
    private TextView row(String text, View.OnClickListener click, boolean info) {
        TextView r = new TextView(host);
        r.setText(text);
        Theme.styleRow(r);
        if (info) {
            r.setTextColor(Theme.dim);
            r.setTextSize(13);
        }
        if (click != null) r.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(2), dp(3), dp(2), dp(3));
        col.addView(r, lp);
        return r;
    }

    private int dp(float v) { return Dp.px(v); }
}