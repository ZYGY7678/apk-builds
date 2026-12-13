package com.keyplayer.app.ui;

import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import com.keyplayer.app.data.FolderInfo;
import com.keyplayer.app.data.Library;
import com.keyplayer.app.data.ScanResult;
import com.keyplayer.app.data.Song;
import com.keyplayer.app.service.PlaybackEngine;
import com.keyplayer.app.ui.widget.IconView;
import com.keyplayer.app.ui.widget.OverlayMenu;
import com.keyplayer.app.util.Dp;
import com.keyplayer.app.util.Fmt;
import com.keyplayer.app.util.KeyAction;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * שלב 6: עץ תיקיות. מציג את תתי התיקיות של התיקייה הנוכחית (שורשי האחסון בראש העץ), ובתיקייה שיש בה שירים
 * ישירים גם את שירי התיקייה ברשימת השירים המשותפת (SongListView).
 *
 * רמות:
 *  - רמת תיקיות: שורות של תתי תיקיות (עם כוכב, "N תיקיות · M שירים · משך" כולל תתי תיקיות). אם בתיקייה יש גם שירים
 *    ישירים, השורה הראשונה היא "שירים בתיקייה" שפותחת אותם.
 *  - רמת שירים: תיקייה בלי תתי תיקיות נפתחת ישר לרשימת השירים שלה (SongListView, עם מיון וחיפוש משלו).
 * אחסון יחיד (רק אחסון פנימי) נפתח ישר, בלי שורת שורש.
 *
 * מקשים (רמת תיקיות): ↑↓ בין שורות, OK נכנס, OK ארוך = תפריט ⋯ (נגן, ערבב, נגן אחרי הנוכחי, הוסף לסוף התור, כוכב),
 * 1 = כוכב מועדפת על התיקייה שבפוקוס, ←→ בין הצ'יפים ובקצה עוברים כרטיסייה, Back = שלב אחד למעלה
 * (בשורש: חזרה כרגיל). אחרי חזרה למעלה הפוקוס חוזר לתיקייה שיצאנו ממנה.
 * חיפוש (צ'יפ "חיפוש"): מסנן את התיקיות לפי שם. בתוך תיקיית שירים יש את החיפוש של SongListView.
 */
public class FoldersScreen extends BaseScreen {

    private static final class Row {
        final FolderInfo f;
        final boolean songsRow;   // "שירים בתיקייה" (השירים הישירים של התיקייה הנוכחית)
        final String hay;

        Row(FolderInfo f, boolean songsRow) {
            this.f = f;
            this.songsRow = songsRow;
            this.hay = f.displayName().toLowerCase(Locale.getDefault());
        }
    }

    private final MainActivity host;
    private final PlaybackEngine engine;

    private final ArrayList<String> trail = new ArrayList<String>();   // מסלול הכניסה. האחרון = הנוכחי
    private final ArrayList<Row> all = new ArrayList<Row>();
    private final ArrayList<Row> shown = new ArrayList<Row>();

    private FolderInfo info;            // התיקייה הנוכחית (null בראש העץ)
    private String curPath = "";
    private String shownPath;           // הנתיב שהוצג לאחרונה (לזיהוי טעינה חוזרת של אותה תיקייה)
    private boolean inSongs;
    private boolean hasSubfolders;
    private boolean loaded;
    private int token;
    private int redirects;

    private final TextView tPath, tCount, tEmpty, chipShuffle, chipSearch;
    private final EditText search;
    private final ListView list;
    private final BaseAdapter adapter;
    private final LinearLayout folderPane;
    private final SongListView songsView;
    private final View[] chips;

    private final Library.Listener libListener = new Library.Listener() {
        @Override public void onScanProgress(String phase, int done, int total) {}

        @Override public void onScanFinished(ScanResult r) {
            if (loaded && r.error == null && r.changed()) reload();
        }
    };

    public FoldersScreen(MainActivity host) {
        super(host, Tab.FOLDERS);
        this.host = host;
        this.engine = PlaybackEngine.get(host);

        tPath = new TextView(host);
        tPath.setTextColor(Theme.dim);
        tPath.setTextSize(11);
        tPath.setSingleLine(true);
        tPath.setEllipsize(TextUtils.TruncateAt.START);
        tPath.setGravity(Gravity.START);
        tPath.setTextDirection(View.TEXT_DIRECTION_LTR);
        tPath.setPadding(Dp.px(12), Dp.px(4), Dp.px(12), 0);
        tPath.setVisibility(View.GONE);
        addView(tPath, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // ---- רמת תיקיות
        folderPane = new LinearLayout(host);
        folderPane.setOrientation(VERTICAL);

        tCount = new TextView(host);
        tCount.setTextColor(Theme.dim);
        tCount.setTextSize(12);
        tCount.setSingleLine(true);
        tCount.setEllipsize(TextUtils.TruncateAt.END);
        tCount.setGravity(Gravity.START);
        tCount.setPadding(Dp.px(12), Dp.px(2), Dp.px(12), Dp.px(2));
        folderPane.addView(tCount, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout bar = new LinearLayout(host);
        bar.setOrientation(HORIZONTAL);
        bar.setPadding(Dp.px(6), 0, Dp.px(6), 0);
        chipShuffle = chip("ערבב", new View.OnClickListener() {
            @Override public void onClick(View v) { shuffleCurrent(); }
        });
        chipSearch = chip("חיפוש", new View.OnClickListener() {
            @Override public void onClick(View v) { openSearch(); }
        });
        chips = new View[]{chipShuffle, chipSearch};
        for (View c : chips) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Dp.px(32), 1f);
            lp.setMargins(Dp.px(2), Dp.px(2), Dp.px(2), Dp.px(2));
            bar.addView(c, lp);
        }
        folderPane.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        search = new EditText(host);
        search.setHint("חיפוש תיקייה");
        search.setHintTextColor(Theme.dim);
        search.setTextColor(Theme.text);
        search.setTextSize(14);
        search.setSingleLine(true);
        search.setInputType(InputType.TYPE_CLASS_TEXT);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        search.setPadding(Dp.px(12), Dp.px(4), Dp.px(12), Dp.px(4));
        search.setBackground(Theme.focusBackground());
        search.setVisibility(View.GONE);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}

            @Override public void afterTextChanged(Editable s) { applyFilter(); }
        });
        search.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int actionId, android.view.KeyEvent e) {
                list.requestFocus();
                return true;
            }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Dp.px(40));
        slp.setMargins(Dp.px(8), Dp.px(2), Dp.px(8), Dp.px(2));
        folderPane.addView(search, slp);

        FrameLayout body = new FrameLayout(host);
        list = new ListView(host);
        list.setItemsCanFocus(false);
        list.setSelector(selector());
        list.setDrawSelectorOnTop(false);
        list.setCacheColorHint(Color.TRANSPARENT);
        list.setDivider(new ColorDrawable(Theme.night ? 0xFF222222 : 0xFFDDDDDD));
        list.setDividerHeight(1);
        list.setOverScrollMode(View.OVER_SCROLL_NEVER);
        adapter = new BaseAdapter() {
            @Override public int getCount() { return shown.size(); }

            @Override public Object getItem(int i) { return shown.get(i); }

            @Override public long getItemId(int i) { return i; }

            @Override public View getView(int i, View convert, ViewGroup parent) {
                FolderRowView r = convert instanceof FolderRowView
                        ? (FolderRowView) convert : new FolderRowView(host);
                r.bind(shown.get(i));
                return r;
            }
        };
        list.setAdapter(adapter);
        // מגע: אותן פעולות כמו OK ו-OK ארוך
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> p, View v, int pos, long id) { openAt(pos); }
        });
        list.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override public boolean onItemLongClick(AdapterView<?> p, View v, int pos, long id) {
                rowMenu(pos);
                return true;
            }
        });
        body.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        tEmpty = new TextView(host);
        tEmpty.setTextColor(Theme.dim);
        tEmpty.setTextSize(14);
        tEmpty.setGravity(Gravity.CENTER);
        tEmpty.setVisibility(View.GONE);
        body.addView(tEmpty, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        folderPane.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        addView(folderPane, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // ---- רמת שירים
        songsView = new SongListView(host, "folder_songs");
        songsView.setEmptyText("אין שירים בתיקייה");
        songsView.setVisibility(View.GONE);
        addView(songsView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private TextView chip(String text, View.OnClickListener l) {
        TextView t = new TextView(getContext());
        t.setText(text);
        t.setFocusable(true);
        t.setClickable(true);
        t.setTextColor(Theme.text);
        t.setTextSize(12);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setPadding(Dp.px(4), 0, Dp.px(4), 0);
        t.setBackground(Theme.focusBackground());
        t.setOnClickListener(l);
        return t;
    }

    /** הדגשת הפוקוס של השורה נצבעת מאחוריה (השורות שקופות), כמו ב-SongListView. */
    private static StateListDrawable selector() {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused},
                Theme.roundStroke(Theme.focusFill, Theme.accent, 2, 10));
        s.addState(new int[]{}, new ColorDrawable(Color.TRANSPARENT));
        return s;
    }

    // ---------------------------------------------------------------- חוזה BaseScreen

    @Override
    public String title() {
        return info != null && !inSongsAtRootless() ? info.displayName() : "תיקיות";
    }

    /** כותרת "תיקיות" בראש העץ בלבד (info == null). מוגדר בנפרד כדי שהקוד יהיה ברור. */
    private boolean inSongsAtRootless() { return false; }

    @Override
    public String softCenter() { return inSongs ? "נגן" : "פתח"; }

    @Override
    public boolean capturesTyping() {
        return inSongs ? songsView.capturesTyping() : search.hasFocus();
    }

    @Override
    public String[] extraOptions() {
        return inSongs ? new String[]{songsView.artLabel()} : null;
    }

    @Override
    public void onExtraOption(int index) {
        if (inSongs) songsView.toggleArt();
    }

    @Override
    public boolean onAction(KeyAction a) {
        if (inSongs) return songsView.handleAction(a);
        View f = findFocus();
        switch (a) {
            case LEFT:
            case RIGHT:
                return f != null && f != list && horizontalChips(f, a == KeyAction.LEFT);
            case OK:
                if (f == list) {
                    openAt(list.getSelectedItemPosition());
                    return true;
                }
                if (f != null) {
                    f.performClick();
                    return true;
                }
                return false;
            case OK_LONG:
                if (f == list) {
                    rowMenu(list.getSelectedItemPosition());
                    return true;
                }
                return f != null;
            case FAVORITE:
                if (f == list) return toggleStarAt(list.getSelectedItemPosition());
                return false;
            default:
                return false;
        }
    }

    @Override
    public boolean onBack() {
        if (inSongs) {
            if (songsView.onBack()) return true;
            if (hasSubfolders) {
                inSongs = false;
                updateViews();
                list.setSelection(0);
                list.requestFocus();
                return true;
            }
            return goUp();
        }
        if (search.getVisibility() == View.VISIBLE) {
            closeSearch();
            return true;
        }
        return goUp();
    }

    @Override
    public void onShow() {
        if (!loaded) {
            loaded = true;
            trail.clear();
            trail.add("");
            showLevel("", null, true);
        } else {
            super.onShow();
        }
    }

    // ---------------------------------------------------------------- ניווט בעץ

    private boolean goUp() {
        if (trail.size() <= 1) return false;
        String child = trail.remove(trail.size() - 1);
        redirects = 0;
        showLevel(trail.get(trail.size() - 1), child, true);
        return true;
    }

    private void openAt(int pos) {
        if (pos < 0 || pos >= shown.size()) return;
        Row r = shown.get(pos);
        if (r.songsRow) {
            inSongs = true;
            updateViews();
            loadSongsView(true);
            return;
        }
        trail.add(r.f.path);
        redirects = 0;
        showLevel(r.f.path, null, true);
    }

    /** טוען תתי תיקיות ופרטי תיקייה (ושירים אם אין תתי תיקיות) ומציג. */
    private void showLevel(final String path, final String focusChild, final boolean takeFocus) {
        final int t = ++token;
        final Library lib = Library.get(host);
        lib.loadFolderChildren(path, new Library.Callback<List<FolderInfo>>() {
            @Override public void done(final List<FolderInfo> kids) {
                if (t != token) return;
                if (path.length() == 0) {
                    if (kids.size() == 1 && redirects < 3) {
                        // אחסון יחיד: נכנסים ישר בלי שורת שורש
                        redirects++;
                        String only = kids.get(0).path;
                        trail.clear();
                        trail.add(only);
                        showLevel(only, null, takeFocus);
                        return;
                    }
                    apply(path, null, kids, focusChild, takeFocus);
                    return;
                }
                lib.loadFolder(path, new Library.Callback<FolderInfo>() {
                    @Override public void done(FolderInfo fi) {
                        if (t != token) return;
                        if (fi == null) {
                            // התיקייה נעלמה (סריקה): חוזרים לראש העץ
                            if (redirects < 3) {
                                redirects++;
                                trail.clear();
                                trail.add("");
                                showLevel("", null, takeFocus);
                            }
                            return;
                        }
                        apply(path, fi, kids, focusChild, takeFocus);
                    }
                });
            }
        });
    }

    private void apply(String path, FolderInfo fi, List<FolderInfo> kids, String focusChild, boolean takeFocus) {
        boolean samePath = path.equals(shownPath);
        boolean hadFocus = takeFocus || findFocus() != null;
        shownPath = path;
        curPath = path;
        info = fi;
        if (!samePath) {
            search.setText("");
            search.setVisibility(View.GONE);
        }
        all.clear();
        if (fi != null && fi.songCount > 0 && !kids.isEmpty()) all.add(new Row(fi, true));
        for (FolderInfo k : kids) all.add(new Row(k, false));
        hasSubfolders = !kids.isEmpty();

        if (path.length() == 0) inSongs = false;
        else if (!hasSubfolders) inSongs = true;
        else if (!samePath) inSongs = false;

        updateViews();
        if (inSongs) {
            loadSongsView(hadFocus);
        } else if (hadFocus) {
            selectChild(focusChild);
            list.requestFocus();
        }
    }

    private void selectChild(final String path) {
        int idx = 0;
        if (path != null) {
            for (int i = 0; i < shown.size(); i++) {
                Row r = shown.get(i);
                if (!r.songsRow && r.f.path.equals(path)) {
                    idx = i;
                    break;
                }
            }
        }
        final int at = idx;
        list.post(new Runnable() {
            @Override public void run() { list.setSelection(at); }
        });
    }

    private void loadSongsView(final boolean focus) {
        final int t = token;
        Library.get(host).loadSongsInFolder(curPath, false, new Library.Callback<List<Song>>() {
            @Override public void done(List<Song> songs) {
                if (t != token || !inSongs) return;
                songsView.setSongs(songs);
                if (focus) songsView.focusDefault();
            }
        });
    }

    private void reload() {
        String fc = null;
        if (!inSongs) {
            int p = list.getSelectedItemPosition();
            if (p >= 0 && p < shown.size()) fc = shown.get(p).f.path;
        }
        showLevel(curPath, fc, false);
    }

    private void updateViews() {
        folderPane.setVisibility(inSongs ? View.GONE : View.VISIBLE);
        songsView.setVisibility(inSongs ? View.VISIBLE : View.GONE);
        if (curPath.length() == 0) {
            tPath.setVisibility(View.GONE);
        } else {
            tPath.setText(Fmt.ltr(curPath));
            tPath.setVisibility(View.VISIBLE);
        }
        applyFilter();
        host.refreshTitle(this);
        host.refreshSoftKeys();
    }

    // ---------------------------------------------------------------- חיפוש וסינון

    private void openSearch() {
        search.setVisibility(View.VISIBLE);
        search.requestFocus();
    }

    private void closeSearch() {
        search.setText("");
        search.setVisibility(View.GONE);
        chipSearch.requestFocus();
        applyFilter();
    }

    private void applyFilter() {
        String q = search.getText().toString().trim().toLowerCase(Locale.getDefault());
        shown.clear();
        if (q.length() == 0) {
            shown.addAll(all);
        } else {
            String[] tokens = q.split("\\s+");
            for (Row r : all) {
                if (r.songsRow) continue;
                boolean ok = true;
                for (String tk : tokens) {
                    if (!r.hay.contains(tk)) {
                        ok = false;
                        break;
                    }
                }
                if (ok) shown.add(r);
            }
        }
        adapter.notifyDataSetChanged();
        updateCount(q.length() > 0);
        tEmpty.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
        tEmpty.setText(all.isEmpty() ? "הספרייה ריקה · סרוק דרך אפשרויות" : "לא נמצאו תיקיות");
        ensureSelection();
    }

    /** ListView שמקבל נתונים בזמן שיש בו פוקוס לא תמיד מסמן שורה. מסמנים את הראשונה. */
    private void ensureSelection() {
        if (shown.isEmpty()) return;
        list.post(new Runnable() {
            @Override public void run() {
                if (list.hasFocus() && list.getSelectedItemPosition() == ListView.INVALID_POSITION) {
                    list.setSelection(0);
                }
            }
        });
    }

    private void updateCount(boolean filtered) {
        if (filtered) {
            tCount.setText(Fmt.count(shown.size()) + " תיקיות נמצאו");
            return;
        }
        if (info != null) {
            tCount.setText(describe(info.subfolderCount, info.totalSongs, info.totalDuration));
            return;
        }
        int songs = 0;
        long ms = 0;
        for (Row r : all) {
            songs += r.f.totalSongs;
            ms += r.f.totalDuration;
        }
        tCount.setText(describe(all.size(), songs, ms));
    }

    /** "2 תיקיות · 144 שירים · 9:12:03" (תיקיות רק אם יש). */
    private static String describe(int subfolders, int songCount, long ms) {
        StringBuilder b = new StringBuilder();
        if (subfolders > 0) {
            b.append(subfolders == 1 ? "תיקייה אחת" : Fmt.count(subfolders) + " תיקיות").append(" \u00B7 ");
        }
        b.append(songCount == 1 ? "שיר אחד" : Fmt.count(songCount) + " שירים");
        b.append(" \u00B7 ").append(Fmt.duration(ms));
        return b.toString();
    }

    private boolean horizontalChips(View f, boolean left) {
        View[] ord = chips.clone();
        for (int i = 1; i < ord.length; i++) {
            View v = ord[i];
            int j = i - 1;
            while (j >= 0 && ord[j].getLeft() > v.getLeft()) {
                ord[j + 1] = ord[j];
                j--;
            }
            ord[j + 1] = v;
        }
        for (int i = 0; i < ord.length; i++) {
            if (ord[i] != f) continue;
            int t = left ? i - 1 : i + 1;
            if (t < 0 || t >= ord.length) return false;   // בקצה: עוברים כרטיסייה
            ord[t].requestFocus();
            return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- פעולות על תיקייה

    private static final int PLAY = 0, SHUFFLE = 1, PLAY_NEXT = 2, ADD_END = 3;

    private void shuffleCurrent() {
        if (curPath.length() == 0) {
            Library.get(host).loadAllSongs(new Library.Callback<List<Song>>() {
                @Override public void done(List<Song> s) { runOnSongs(s, SHUFFLE, "כל השירים"); }
            });
        } else {
            doFolder(curPath, info != null ? info.displayName() : curPath, false, SHUFFLE);
        }
    }

    private void doFolder(String path, final String name, boolean direct, final int mode) {
        Library.get(host).loadSongsInFolder(path, !direct, new Library.Callback<List<Song>>() {
            @Override public void done(List<Song> s) { runOnSongs(s, mode, name); }
        });
    }

    private void runOnSongs(List<Song> s, int mode, String name) {
        if (s.isEmpty()) {
            host.showHint("אין שירים בתיקייה");
            return;
        }
        String n = Fmt.count(s.size()) + " שירים";
        switch (mode) {
            case PLAY:
                engine.playSongs(s, 0);
                host.showHint("מנגן · " + name + " · " + n);
                break;
            case SHUFFLE:
                engine.playShuffled(s);
                host.showHint("ערבוב · " + name + " · " + n);
                break;
            case PLAY_NEXT:
                engine.playNext(s);
                host.showHint("יתנגנו אחרי הנוכחי · " + n);
                break;
            default:
                engine.addToEnd(s);
                host.showHint("נוספו לסוף התור · " + n);
                break;
        }
    }

    /** תפריט ⋯ של שורה. בשורת "שירים בתיקייה" רק השירים הישירים, בתיקייה: כולל תתי תיקיות. */
    private void rowMenu(int pos) {
        if (pos < 0 || pos >= shown.size()) return;
        final Row r = shown.get(pos);
        final String name = r.songsRow ? "שירים בתיקייה" : r.f.displayName();
        String[] labels;
        if (r.songsRow) {
            labels = new String[]{"נגן", "ערבב ונגן", "נגן אחרי הנוכחי", "הוסף לסוף התור"};
        } else {
            labels = new String[]{"נגן", "ערבב ונגן", "נגן אחרי הנוכחי", "הוסף לסוף התור",
                    r.f.starred ? "הסר כוכב מהתיקייה" : "סמן כתיקייה מועדפת"};
        }
        final int at = pos;
        host.showMenu(name, labels, new OverlayMenu.Listener() {
            @Override public void onPick(int index) {
                if (index == 4) {
                    toggleStarAt(at);
                } else {
                    doFolder(r.f.path, name, r.songsRow, index);
                }
            }

            @Override public void onDismiss() {}
        });
    }

    /** כוכב תיקייה מועדפת (מקש 1 או תפריט). true אם המקש טופל. */
    private boolean toggleStarAt(int pos) {
        if (pos < 0 || pos >= shown.size()) return false;
        final Row r = shown.get(pos);
        if (r.songsRow) return false;
        Library.get(host).toggleFolderStar(r.f.path, new Library.Callback<Boolean>() {
            @Override public void done(Boolean now) {
                if (now == null) {
                    host.showHint("לא ניתן לעדכן את הכוכב");
                    return;
                }
                host.showHint(now.booleanValue()
                        ? "תיקייה מועדפת · " + r.f.displayName()
                        : "הוסר הכוכב · " + r.f.displayName());
                showLevel(curPath, r.f.path, false);   // טוען מחדש: תיקיות עם כוכב עולות לראש
            }
        });
        return true;
    }

    // ---------------------------------------------------------------- מחזור חיים

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Library.get(host).addListener(libListener);
    }

    /** חובה להסיר מאזין: אחרת הוא מחזיק Activity ישן אחרי recreate(). */
    @Override
    protected void onDetachedFromWindow() {
        Library.get(host).removeListener(libListener);
        super.onDetachedFromWindow();
    }

    // ---------------------------------------------------------------- שורת תיקייה

    /** שורה: אייקון, שם (+ספירות), כוכב, ⋯. רקע שקוף: מסגרת הפוקוס נצבעת מאחורי ה-ListView. */
    private static final class FolderRowView extends LinearLayout {
        private final IconView iconFolder, iconSongs;
        private final TextView title, sub, star;

        FolderRowView(android.content.Context c) {
            super(c);
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setMinimumHeight(Dp.px(50));
            setPadding(Dp.px(8), Dp.px(5), Dp.px(8), Dp.px(5));

            iconFolder = new IconView(c, IconView.FOLDER);
            iconSongs = new IconView(c, IconView.PLAYLIST);
            iconSongs.setColor(Theme.accent);
            FrameLayout iconBox = new FrameLayout(c);
            iconBox.addView(iconFolder, new FrameLayout.LayoutParams(Dp.px(24), Dp.px(24)));
            iconBox.addView(iconSongs, new FrameLayout.LayoutParams(Dp.px(24), Dp.px(24)));
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(Dp.px(24), Dp.px(24));
            ip.setMarginEnd(Dp.px(10));
            addView(iconBox, ip);

            LinearLayout texts = new LinearLayout(c);
            texts.setOrientation(VERTICAL);
            title = line(c, Theme.text, 14);
            sub = line(c, Theme.dim, 11);
            texts.addView(title, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            texts.addView(sub, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            star = new TextView(c);
            star.setText("\u2605");
            star.setTextColor(Theme.accent);
            star.setTextSize(16);
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            sp.setMarginStart(Dp.px(6));
            addView(star, sp);

            TextView more = new TextView(c);
            more.setText("\u22EF");
            more.setTextColor(Theme.dim);
            more.setTextSize(16);
            LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            mp.setMarginStart(Dp.px(6));
            addView(more, mp);
        }

        private TextView line(android.content.Context c, int color, float sp) {
            TextView t = new TextView(c);
            t.setTextColor(color);
            t.setTextSize(sp);
            t.setSingleLine(true);
            t.setEllipsize(TextUtils.TruncateAt.END);
            t.setGravity(Gravity.START);
            return t;
        }

        void bind(Row r) {
            FolderInfo f = r.f;
            iconFolder.setVisibility(r.songsRow ? View.GONE : View.VISIBLE);
            iconSongs.setVisibility(r.songsRow ? View.VISIBLE : View.GONE);
            if (r.songsRow) {
                title.setText("שירים בתיקייה");
                title.setTextColor(Theme.accent);
                title.setTypeface(Typeface.DEFAULT_BOLD);
                sub.setText((f.songCount == 1 ? "שיר אחד" : Fmt.count(f.songCount) + " שירים")
                        + " \u00B7 " + Fmt.duration(f.duration));
                star.setVisibility(View.GONE);
            } else {
                title.setText(f.displayName());
                title.setTextColor(Theme.text);
                title.setTypeface(Typeface.DEFAULT);
                sub.setText(describe(f.subfolderCount, f.totalSongs, f.totalDuration));
                star.setVisibility(f.starred ? View.VISIBLE : View.GONE);
            }
        }
    }
}
