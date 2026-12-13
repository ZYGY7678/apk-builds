package com.keyplayer.app.ui;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.keyplayer.app.data.Library;
import com.keyplayer.app.data.Prefs;
import com.keyplayer.app.data.ScanResult;
import com.keyplayer.app.service.PlaybackEngine;
import com.keyplayer.app.ui.widget.BottomNavBar;
import com.keyplayer.app.ui.widget.OverlayMenu;
import com.keyplayer.app.ui.widget.SoftKeyBar;
import com.keyplayer.app.ui.widget.ToastHint;
import com.keyplayer.app.util.Dp;
import com.keyplayer.app.util.Fmt;
import com.keyplayer.app.util.KeyAction;

import java.util.ArrayList;

/**
 * המסגרת: כותרת, אזור תוכן (מסך אחד מוצג בכל רגע), פס תחתון של 9 כרטיסיות, פס מקשים רכים.
 * כל המקשים עוברים דרך KeyDispatcher. כדי להוסיף מסך אמיתי: להחליף את הענף המתאים ב-createScreen().
 */
public class MainActivity extends Activity {
    private static final int HOME = Tab.NOW_PLAYING.ordinal();
    private static final int REQ_STORAGE = 11;

    private FrameLayout root;
    private FrameLayout contentHost;
    private TextView titleView, counterView;
    private BottomNavBar bottomBar;
    private SoftKeyBar softBar;
    private ToastHint hint;
    private OverlayMenu overlay;
    private KeyDispatcher dispatcher;

    private final BaseScreen[] screens = new BaseScreen[Tab.values().length];
    private final ArrayList<Integer> history = new ArrayList<Integer>();
    private int current = HOME;
    private boolean scanAfterPermission;
    private PlaybackEngine engine;

    /** שלב 3: שגיאות השמעה (שיר חסר, מיקוד שמע) מוצגות כחיווי קצר. */
    private final PlaybackEngine.Listener engineListener = new PlaybackEngine.Listener() {
        @Override public void onError(String message) { showHint(message); }
    };

    /** שלב 2: הודעה קצרה כשהספרייה השתנתה או כשהסריקה נכשלה. התקדמות מוצגת במסך הספרייה. */
    private final Library.Listener libListener = new Library.Listener() {
        @Override public void onScanProgress(String phase, int done, int total) {}

        @Override public void onScanFinished(ScanResult r) {
            if (r.error != null) showHint(r.errorText());
            else if (r.changed()) showHint("הספרייה עודכנה · " + Fmt.count(r.total) + " שירים");
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Dp.init(this);
        Theme.load(this);
        getWindow().setBackgroundDrawable(new ColorDrawable(Theme.bg));
        dispatcher = new KeyDispatcher(this);

        if (state != null) {
            current = state.getInt("tab", HOME);
            ArrayList<Integer> h = state.getIntegerArrayList("history");
            if (h != null) history.addAll(h);
        }
        buildUi();
        showCurrent();

        // שלב 2: סריקה בפתיחה + מעקב אחרי שינויים ב-MediaStore
        Library lib = Library.get(this);
        lib.addListener(libListener);
        lib.startWatching();
        if (Prefs.autoScan(this) || Prefs.lastScanTime(this) == 0) startScan(false, false);

        // שלב 3: מנוע ההשמעה. שחזור התור האחרון (בלי להתחיל לנגן)
        engine = PlaybackEngine.get(this);
        engine.addListener(engineListener);
        engine.restore();
    }

    @Override
    protected void onDestroy() {
        Library lib = Library.get(this);
        lib.removeListener(libListener);
        lib.stopWatching();
        engine.removeListener(engineListener);
        super.onDestroy();
    }

    // ---------------------------------------------------------------- שלב 2: הרשאה וסריקה

    private boolean hasStoragePermission() {
        // checkCallingOrSelfPermission בתהליך שלנו משקף גם הרשאות זמן ריצה (API 23+). ב-API 19 ההרשאה ניתנת בהתקנה.
        return checkCallingOrSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
    }

    /** מפעיל סריקה (ומבקש הרשאה אם חסרה). deep = סריקה עמוקה. */
    public void startScan(boolean force, boolean deep) {
        if (!hasStoragePermission()) {
            if (Build.VERSION.SDK_INT >= 23) {
                scanAfterPermission = true;
                requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, REQ_STORAGE);
            } else {
                showHint("אין הרשאת גישה לאחסון");
            }
            return;
        }
        Library lib = Library.get(this);
        if (deep) lib.deepScan();
        else lib.scan(force);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQ_STORAGE) return;
        boolean granted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
        if (granted && scanAfterPermission) Library.get(this).scan(false);
        else if (!granted) showHint("אין הרשאת גישה לאחסון");
        scanAfterPermission = false;
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", current);
        out.putIntegerArrayList("history", history);
    }

    // ---------------------------------------------------------------- UI

    private void buildUi() {
        root = new FrameLayout(this);
        root.setBackgroundColor(Theme.bg);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);

        // כותרת
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(Dp.px(12), 0, Dp.px(12), 0);
        titleView = new TextView(this);
        titleView.setTextColor(Theme.text);
        titleView.setTextSize(18);
        titleView.setSingleLine(true);
        counterView = new TextView(this);
        counterView.setTextColor(Theme.dim);
        counterView.setTextSize(12);
        header.addView(titleView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        header.addView(counterView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
        titleView.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        counterView.setGravity(Gravity.CENTER_VERTICAL);
        column.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Dp.px(40)));

        contentHost = new FrameLayout(this);
        column.addView(contentHost, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        bottomBar = new BottomNavBar(this);
        column.addView(bottomBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Dp.px(44)));

        softBar = new SoftKeyBar(this);
        column.addView(softBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Dp.px(28)));

        root.addView(column, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        hint = new ToastHint(this);
        FrameLayout.LayoutParams hlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        hlp.bottomMargin = Dp.px(84);
        root.addView(hint, hlp);

        setContentView(root);
    }

    /** מחליפים כאן מסך placeholder במסך אמיתי בכל שלב. */
    private BaseScreen createScreen(Tab t) {
        switch (t) {
            case MORE: return new LibraryScreen(this);   // שלב 2 (זמני). שלב 13 מחליף בתפריט "עוד"
            case NOW_PLAYING: return new NowPlayingScreen(this);   // שלב 4
            case PLAYLISTS: return new PlaylistsScreen(this);   // שלב 8 (כולל "כל השירים" משלב 5)
            case GENRES: return new GenresScreen(this);   // שלב 8
            case FOLDERS: return new FoldersScreen(this);   // שלב 6
            case ALBUMS: return new AlbumsScreen(this);   // שלב 7
            case ARTISTS: return new ArtistsScreen(this);   // שלב 7
            default:
                return new PlaceholderScreen(this, t, this);
        }
    }

    private BaseScreen screenAt(int index) {
        if (screens[index] == null) {
            screens[index] = createScreen(Tab.values()[index]);
            screens[index].setVisibility(View.GONE);
            contentHost.addView(screens[index]);
        }
        return screens[index];
    }

    private void showCurrent() {
        BaseScreen s = screenAt(current);
        s.setVisibility(View.VISIBLE);
        s.onShow();
        titleView.setText(s.title());
        counterView.setText((current + 1) + "/" + Tab.values().length);
        bottomBar.select(current);
        refreshSoftKeys();
    }

    /** שלב 6: מסך שהכותרת שלו משתנה בתוך המסך (תיקייה נוכחית) מעדכן אותה כאן. */
    void refreshTitle(BaseScreen s) {
        if (screens[current] == s) titleView.setText(s.title());
    }

    void refreshSoftKeys() {
        if (overlay != null) {
            softBar.set("", "בחר", "סגור");
            return;
        }
        BaseScreen s = screens[current];
        String right = s.softRight();
        if (right == null) {
            right = (!history.isEmpty() || current != HOME) ? "חזרה" : "מזעור";
        }
        softBar.set(s.softLeft(), s.softCenter(), right);
    }

    // ---------------------------------------------------------------- API ל-KeyDispatcher

    BaseScreen currentScreen() { return screens[current]; }

    boolean isOverlayShowing() { return overlay != null; }

    void overlayAction(KeyAction a) {
        if (overlay != null) overlay.onAction(a);
    }

    public void showHint(String message) { hint.show(message); }

    void onUnhandledAction(KeyAction a) {
        switch (a) {
            case PREVIOUS:
            case PLAY_PAUSE:
            case NEXT:
            case SEEK_BACK:
            case SEEK_FORWARD:
            case VOLUME_UP:
            case VOLUME_DOWN:
                handlePlayerKey(a);
                return;
            default:
                // שלבים 9 ו-11 יחברו כאן מועדפים, רשימות וסימון. בינתיים רק חיווי.
                hint.show(a.key + " · " + a.label + "  (בשלב " + a.stage + ")");
        }
    }

    /**
     * שלב 4: מפעיל פעולת מקש בלי מקש פיזי (OK על תא ברשת המקשים של מסך הנגן, או מגע).
     * אותו מסלול כמו המקש עצמו: 0 חיפוש, # מסך הנגן, והשאר דרך onUnhandledAction.
     */
    void runKeyAction(KeyAction a) {
        switch (a) {
            case SEARCH:
                openTab(Tab.SEARCH);
                break;
            case GO_NOW_PLAYING:
                openTab(Tab.NOW_PLAYING);
                break;
            default:
                onUnhandledAction(a);
        }
    }

    /** שלב 3: מקשים 2 ו-4 עד 9 פועלים תמיד על ההשמעה, בכל מסך. */
    private void handlePlayerKey(KeyAction a) {
        if (a == KeyAction.VOLUME_UP || a == KeyAction.VOLUME_DOWN) {
            int v = a == KeyAction.VOLUME_UP ? engine.volumeUp() : engine.volumeDown();
            hint.show("עוצמה " + v + "/" + engine.volumeMax());
            return;
        }
        if (engine.queueSize() == 0) {
            hint.show("אין שיר בתור · בחר \"נגן את כל השירים\" במסך \"מנגן עכשיו\"");
            return;
        }
        switch (a) {
            case PLAY_PAUSE:
                engine.togglePlayPause();
                hint.show(engine.isPlaying() ? "מנגן" : "מושהה");
                break;
            case NEXT:
                engine.next();
                hint.show("הבא · " + engine.current().displayTitle());
                break;
            case PREVIOUS: {
                int before = engine.queueIndex();
                engine.previous();
                hint.show(engine.queueIndex() == before && engine.queueSize() > 0
                        ? "מתחילת השיר" : "קודם · " + engine.current().displayTitle());
                break;
            }
            case SEEK_BACK:
                engine.seekBackStep();
                hint.show("אחורה " + com.keyplayer.app.data.Prefs.seekStepSec(this) + " שניות");
                break;
            case SEEK_FORWARD:
                engine.seekForwardStep();
                hint.show("קדימה " + com.keyplayer.app.data.Prefs.seekStepSec(this) + " שניות");
                break;
            default:
                break;
        }
    }

    void moveTab(int delta) {
        int n = Tab.values().length;
        switchTo(((current + delta) % n + n) % n, true);
    }

    void openTab(Tab t) { switchTo(t.ordinal(), true); }

    private void switchTo(int index, boolean pushHistory) {
        if (index == current) return;
        BaseScreen old = screens[current];
        old.onHide();
        old.setVisibility(View.GONE);
        if (pushHistory) {
            history.remove(Integer.valueOf(current));
            history.add(current);
        }
        history.remove(Integer.valueOf(index));
        current = index;
        showCurrent();
    }

    void goBack() {
        if (screens[current].onBack()) {
            refreshSoftKeys();
            return;
        }
        if (!history.isEmpty()) {
            int prev = history.remove(history.size() - 1);
            switchTo(prev, false);
            return;
        }
        if (current != HOME) {
            switchTo(HOME, false);
            return;
        }
        moveTaskToBack(true);
    }

    /** תפריט צף כללי (לשימוש מסכים). onPick נקרא אחרי הסגירה. */
    void showMenu(String title, String[] labels, final OverlayMenu.Listener l) {
        overlay = OverlayMenu.show(root, title, labels, new OverlayMenu.Listener() {
            @Override public void onPick(int index) { l.onPick(index); }

            @Override public void onDismiss() {
                overlay = null;
                l.onDismiss();
                refreshSoftKeys();
            }
        });
        refreshSoftKeys();
    }

    void showOptions() {
        // שלב 4: המסך הנוכחי יכול להוסיף פריטים משלו בראש התפריט
        final BaseScreen cur = screens[current];
        String[] extra = cur.extraOptions();
        final int n = extra == null ? 0 : extra.length;
        final String[] labels = new String[n + 3];
        for (int i = 0; i < n; i++) labels[i] = extra[i];
        labels[n] = "סרוק ספרייה";
        labels[n + 1] = Theme.night ? "מעבר למצב יום" : "מעבר למצב לילה";
        labels[n + 2] = "אודות KeyPlayer";
        showMenu("אפשרויות", labels, new OverlayMenu.Listener() {
            @Override public void onPick(int index) {
                if (index < n) {
                    cur.onExtraOption(index);
                    return;
                }
                int k = index - n;
                if (k == 0) {
                    startScan(true, false);
                    showHint("סורק ספרייה…");
                } else if (k == 1) {
                    Theme.setNight(MainActivity.this, !Theme.night);
                    recreate();
                } else {
                    showHint("KeyPlayer · שלב 7: אלבומים ואמנים");
                }
            }

            @Override public void onDismiss() {}
        });
    }

    // ---------------------------------------------------------------- מקשים

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        if (dispatcher.handle(e)) return true;
        return super.dispatchKeyEvent(e);
    }
}
