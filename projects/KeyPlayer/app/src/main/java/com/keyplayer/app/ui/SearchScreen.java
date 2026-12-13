package com.keyplayer.app.ui;

import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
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

import com.keyplayer.app.data.AlbumInfo;
import com.keyplayer.app.data.FolderInfo;
import com.keyplayer.app.data.Library;
import com.keyplayer.app.data.PersonInfo;
import com.keyplayer.app.data.Prefs;
import com.keyplayer.app.data.ScanResult;
import com.keyplayer.app.data.SearchIndex;
import com.keyplayer.app.data.Song;
import com.keyplayer.app.ui.widget.IconView;
import com.keyplayer.app.ui.widget.InfoRow;
import com.keyplayer.app.ui.widget.OverlayMenu;
import com.keyplayer.app.util.Dp;
import com.keyplayer.app.util.Fmt;
import com.keyplayer.app.util.KeyAction;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * שלב 12: חיפוש גלובלי. מקש 0 פותח את הכרטיסייה מכל מסך (MainActivity.openSearch) והפוקוס בשדה.
 *
 * מבנה: שדה חיפוש, שורת קישורי סינון (שירים / תיקיות / אמנים / אלבומים, כל אחד עם ספירה, מוצגים רק אם יש תוצאות),
 * ומתחת רשימת התוצאות של הקטגוריה הנבחרת. שירים: SongListView מוטמע (כותרת "N שירים נמצאו", ערבב, מיון, ⋯ לשורה,
 * בחירה מרובה, מקשים 1 ו-3). תיקיות/אמנים/אלבומים: OK פותח את שיריהם (רמת DRILL, Back חוזר לתוצאות),
 * OK ארוך = תפריט. אפשרויות (מקש רך שמאלי) = פעולות על כל התוצאות.
 *
 * חיפוש בזמן אמת על אינדקס בזיכרון (SearchIndex), עברית ואנגלית, כל המילים חייבות להופיע.
 * הספרייה נטענת בהצגה הראשונה ומחדש כשסריקה הסתיימה עם שינוי.
 */
public class SearchScreen extends BaseScreen {
    private static final int SONGS = 0, FOLDERS = 1, ARTISTS = 2, ALBUMS = 3;
    private static final int RESULTS = 0, DRILL = 1;
    private static final String[] CAT_NAMES = {"שירים", "תיקיות", "אמנים", "אלבומים"};

    private final MainActivity host;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();

    private final EditText field;
    private final TextView[] filterChips = new TextView[4];
    private final SongListView songsView;
    private final ResultList[] lists = new ResultList[4];   // בשימוש: FOLDERS, ARTISTS, ALBUMS
    private final TextView tHint;
    private final SongListView drill;
    private final LinearLayout resultsBox;

    private SearchIndex index;
    private boolean loading, loaded, dirty;
    private int loadToken;
    private SearchIndex.Result result = new SearchIndex.Result();
    private int category = SONGS;
    private int level = RESULTS;
    private String drillTitle = "";
    private int drillFrom = -1, drillPos;

    private final Runnable runQuery = new Runnable() {
        @Override public void run() { applyQuery(); }
    };

    private final Library.Listener libListener = new Library.Listener() {
        @Override public void onScanProgress(String phase, int done, int total) {}

        @Override public void onScanFinished(ScanResult r) {
            if (!loaded || r.error != null || !r.changed()) return;
            if (isShown()) loadIndex();
            else dirty = true;
        }
    };

    public SearchScreen(MainActivity host) {
        super(host, Tab.SEARCH);
        this.host = host;

        resultsBox = new LinearLayout(host);
        resultsBox.setOrientation(VERTICAL);

        // שדה החיפוש
        field = new EditText(host);
        field.setHint("חיפוש בכל הספרייה");
        field.setHintTextColor(Theme.dim);
        field.setTextColor(Theme.text);
        field.setTextSize(15);
        field.setSingleLine(true);
        field.setInputType(InputType.TYPE_CLASS_TEXT);
        field.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        field.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        field.setPadding(Dp.px(12), Dp.px(4), Dp.px(12), Dp.px(4));
        field.setBackground(Theme.focusBackground());
        field.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}

            @Override public void afterTextChanged(Editable s) {
                main.removeCallbacks(runQuery);
                main.postDelayed(runQuery, 120);
            }
        });
        field.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int actionId, android.view.KeyEvent e) {
                main.removeCallbacks(runQuery);
                applyQuery();
                focusResults();
                return true;
            }
        });
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Dp.px(42));
        flp.setMargins(Dp.px(8), Dp.px(4), Dp.px(8), Dp.px(2));
        resultsBox.addView(field, flp);

        // קישורי סינון
        LinearLayout bar = new LinearLayout(host);
        bar.setOrientation(HORIZONTAL);
        bar.setPadding(Dp.px(6), 0, Dp.px(6), 0);
        for (int i = 0; i < 4; i++) {
            final int cat = i;
            TextView c = new TextView(host);
            c.setFocusable(true);
            c.setClickable(true);
            c.setTextColor(Theme.text);
            c.setTextSize(12);
            c.setGravity(Gravity.CENTER);
            c.setSingleLine(true);
            c.setPadding(Dp.px(4), 0, Dp.px(4), 0);
            c.setBackground(Theme.focusBackground());
            c.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { selectCategory(cat); }
            });
            filterChips[i] = c;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Dp.px(32), 1f);
            lp.setMargins(Dp.px(2), Dp.px(2), Dp.px(2), Dp.px(2));
            bar.addView(c, lp);
        }
        resultsBox.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // אזור התוצאות
        FrameLayout body = new FrameLayout(host);
        songsView = new SongListView(host, "search_songs");
        songsView.setEmbedded(true);
        songsView.setNaturalOrder("רלוונטיות");
        songsView.setEmptyText("לא נמצאו שירים");
        body.addView(songsView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        lists[FOLDERS] = new ResultList(IconView.FOLDER, "תיקיות");
        lists[ARTISTS] = new ResultList(IconView.ARTIST, "אמנים");
        lists[ALBUMS] = new ResultList(IconView.ALBUM, "אלבומים");
        for (int i = FOLDERS; i <= ALBUMS; i++) {
            lists[i].setVisibility(GONE);
            body.addView(lists[i], new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        tHint = new TextView(host);
        tHint.setTextColor(Theme.dim);
        tHint.setTextSize(14);
        tHint.setGravity(Gravity.CENTER);
        tHint.setPadding(Dp.px(20), Dp.px(20), Dp.px(20), Dp.px(20));
        body.addView(tHint, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        resultsBox.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        drill = new SongListView(host, "search_drill");
        drill.setEmptyText("אין שירים");
        drill.setVisibility(GONE);

        addView(resultsBox, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        addView(drill, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        updateFilterBar();
        updateHint();
    }

    // ---------------------------------------------------------------- טעינת אינדקס

    private void loadIndex() {
        if (loading) {
            dirty = true;   // נטען שוב מיד כשהטעינה הנוכחית תסתיים
            return;
        }
        loading = true;
        dirty = false;
        final int t = ++loadToken;
        final Object[] parts = new Object[4];
        final int[] pending = {4};
        final Library lib = Library.get(host);
        lib.loadAllSongs(new Library.Callback<List<Song>>() {
            @Override public void done(List<Song> v) { part(t, parts, pending, 0, v); }
        });
        lib.loadAllFolders(new Library.Callback<List<FolderInfo>>() {
            @Override public void done(List<FolderInfo> v) { part(t, parts, pending, 1, v); }
        });
        lib.loadPeople(PersonInfo.ARTISTS, new Library.Callback<List<PersonInfo>>() {
            @Override public void done(List<PersonInfo> v) { part(t, parts, pending, 2, v); }
        });
        lib.loadAlbums(new Library.Callback<List<AlbumInfo>>() {
            @Override public void done(List<AlbumInfo> v) { part(t, parts, pending, 3, v); }
        });
    }

    @SuppressWarnings("unchecked")
    private void part(final int t, final Object[] parts, final int[] pending, int i, Object v) {
        parts[i] = v;
        if (--pending[0] > 0) return;
        final List<Song> s = (List<Song>) parts[0];
        final List<FolderInfo> f = (List<FolderInfo>) parts[1];
        final List<PersonInfo> p = (List<PersonInfo>) parts[2];
        final List<AlbumInfo> a = (List<AlbumInfo>) parts[3];
        // בניית האינדקס כבדה (נרמול), ולכן בתהליכון רקע
        worker.execute(new Runnable() {
            @Override public void run() {
                final SearchIndex ix = SearchIndex.build(s, f, p, a);
                main.post(new Runnable() {
                    @Override public void run() { indexReady(t, ix); }
                });
            }
        });
    }

    private void indexReady(int t, SearchIndex ix) {
        loading = false;
        if (t != loadToken && !dirty) return;
        index = ix;
        loaded = true;
        if (dirty) {
            loadIndex();   // הספרייה השתנתה באמצע הטעינה
            return;
        }
        applyQuery();
    }

    // ---------------------------------------------------------------- שאילתה ותוצאות

    private String query() { return field.getText().toString().trim(); }

    private void applyQuery() {
        String q = query();
        if (index == null) {
            result = new SearchIndex.Result();
        } else {
            result = index.query(q, Prefs.searchIgnoreArticles(host));
        }
        songsView.setSongs(result.songs);
        lists[FOLDERS].setItems(new ArrayList<Object>(result.folders));
        lists[ARTISTS].setItems(new ArrayList<Object>(result.artists));
        lists[ALBUMS].setItems(new ArrayList<Object>(result.albums));
        // אם הקטגוריה הנוכחית ריקה והיא לא הראשונה שיש בה תוצאות: עוברים לראשונה שיש בה
        if (count(category) == 0) {
            for (int c = SONGS; c <= ALBUMS; c++) {
                if (count(c) > 0) {
                    category = c;
                    break;
                }
            }
        }
        showCategory();
        updateFilterBar();
        updateHint();
    }

    private int count(int cat) {
        switch (cat) {
            case SONGS: return result.songs.size();
            case FOLDERS: return result.folders.size();
            case ARTISTS: return result.artists.size();
            default: return result.albums.size();
        }
    }

    private void selectCategory(int cat) {
        category = cat;
        showCategory();
        updateFilterBar();
        updateHint();
        focusResults();
    }

    private void showCategory() {
        songsView.setVisibility(category == SONGS && count(SONGS) > 0 ? VISIBLE : GONE);
        for (int i = FOLDERS; i <= ALBUMS; i++) {
            lists[i].setVisibility(category == i && count(i) > 0 ? VISIBLE : GONE);
        }
    }

    private void updateFilterBar() {
        boolean any = result.total() > 0;
        for (int i = 0; i < 4; i++) {
            TextView c = filterChips[i];
            int n = count(i);
            boolean show = any && (n > 0 || i == SONGS);
            c.setVisibility(show ? VISIBLE : GONE);
            c.setText(CAT_NAMES[i] + " " + Fmt.count(n));
            boolean active = i == category;
            c.setSelected(active);
            c.setTextColor(active ? Theme.accent : Theme.text);
            c.setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
        }
    }

    /** טקסט מרכזי כשאין מה להציג: לפני הקלדה, בזמן טעינה, או כשלא נמצא כלום. */
    private void updateHint() {
        String q = query();
        String text;
        if (q.length() == 0) text = index == null ? "טוען את הספרייה…" : "הקלד כדי לחפש שירים, אמנים, אלבומים ותיקיות";
        else if (index == null) text = "טוען את הספרייה…";
        else if (result.total() == 0) text = "לא נמצאו תוצאות";
        else text = "";
        tHint.setText(text);
        tHint.setVisibility(text.length() == 0 ? GONE : VISIBLE);
    }

    private void focusResults() {
        if (count(category) == 0) return;
        if (category == SONGS) songsView.focusDefault();
        else lists[category].focusDefault();
    }

    /** מקש 0: הפוקוס לשדה (גם כשיש בו כבר טקסט). */
    void focusQuery() {
        if (level == DRILL) closeDrill(false);
        field.requestFocus();
        field.setSelection(field.getText().length());
    }

    // ---------------------------------------------------------------- רמת DRILL: שירי תיקייה / אמן / אלבום

    private void loadSongsFor(Object item, Library.Callback<List<Song>> cb) {
        Library lib = Library.get(host);
        if (item instanceof FolderInfo) lib.loadSongsInFolder(((FolderInfo) item).path, true, cb);
        else if (item instanceof PersonInfo) lib.loadSongsOfPerson(PersonInfo.ARTISTS, ((PersonInfo) item).name, cb);
        else lib.loadSongsOfAlbum(((AlbumInfo) item).name, ((AlbumInfo) item).albumId, cb);
    }

    private static String nameOf(Object item) {
        if (item instanceof FolderInfo) return ((FolderInfo) item).displayName();
        if (item instanceof PersonInfo) return ((PersonInfo) item).displayName();
        return ((AlbumInfo) item).displayName();
    }

    private void openDrill(final int cat, int pos, final Object item) {
        drillFrom = cat;
        drillPos = pos;
        drillTitle = nameOf(item);
        level = DRILL;
        resultsBox.setVisibility(GONE);
        drill.setVisibility(VISIBLE);
        drill.setSongs(new ArrayList<Song>());
        host.refreshTitle(this);
        host.refreshSoftKeys();
        loadSongsFor(item, new Library.Callback<List<Song>>() {
            @Override public void done(List<Song> s) {
                if (level != DRILL || drillFrom != cat) return;
                drill.setSongs(s);
                drill.focusDefault();
            }
        });
    }

    private void closeDrill(boolean restoreFocus) {
        int from = drillFrom;
        level = RESULTS;
        drillFrom = -1;
        drill.setVisibility(GONE);
        resultsBox.setVisibility(VISIBLE);
        host.refreshTitle(this);
        host.refreshSoftKeys();
        if (restoreFocus && from >= FOLDERS && from <= ALBUMS) {
            category = from;
            showCategory();
            updateFilterBar();
            lists[from].selectIndex(drillPos);
        }
    }

    // ---------------------------------------------------------------- תפריטים

    /** תפריט ⋯ לשורת תיקייה / אמן / אלבום. */
    private void itemMenu(final Object item) {
        String[] labels = {"נגן", "ערבב ונגן", "נגן אחרי הנוכחי", "הוסף לסוף התור"};
        host.showMenu(nameOf(item), labels, new OverlayMenu.Listener() {
            @Override public void onPick(final int index) {
                loadSongsFor(item, new Library.Callback<List<Song>>() {
                    @Override public void done(List<Song> s) { runOn(s, index); }
                });
            }

            @Override public void onDismiss() {}
        });
    }

    private void runOn(List<Song> s, int mode) {
        if (s.isEmpty()) {
            host.showHint("אין שירים");
            return;
        }
        SongActions sa = host.songActions();
        switch (mode) {
            case 0: sa.play(s, false, null); break;
            case 1: sa.play(s, true, null); break;
            case 2: sa.playNext(s, null); break;
            default: sa.addToCurrentQueue(s, null); break;
        }
    }

    /** כל השירים של תוצאות הקטגוריה הנוכחית, בלי כפילויות. */
    private void collectAll(final Library.Callback<List<Song>> cb) {
        if (category == SONGS) {
            cb.done(new ArrayList<Song>(result.songs));
            return;
        }
        final ArrayList<Object> items = new ArrayList<Object>();
        if (category == FOLDERS) items.addAll(result.folders);
        else if (category == ARTISTS) items.addAll(result.artists);
        else items.addAll(result.albums);
        final LinkedHashMap<Long, Song> acc = new LinkedHashMap<Long, Song>();
        final int[] left = {items.size()};
        if (items.isEmpty()) {
            cb.done(new ArrayList<Song>());
            return;
        }
        for (Object it : items) {
            loadSongsFor(it, new Library.Callback<List<Song>>() {
                @Override public void done(List<Song> s) {
                    for (Song x : s) {
                        if (!acc.containsKey(Long.valueOf(x.id))) acc.put(Long.valueOf(x.id), x);
                    }
                    if (--left[0] == 0) cb.done(new ArrayList<Song>(acc.values()));
                }
            });
        }
    }

    // ---------------------------------------------------------------- חוזה BaseScreen

    @Override
    public String title() {
        return level == DRILL ? drillTitle : "חיפוש";
    }

    @Override
    public String softCenter() {
        if (level == DRILL) return "נגן";
        return field.hasFocus() ? "" : "פתח";
    }

    @Override
    public boolean capturesTyping() {
        return level == DRILL ? drill.capturesTyping() : field.hasFocus();
    }

    @Override
    public String[] extraOptions() {
        if (level == DRILL) return new String[]{drill.artLabel()};
        if (result.total() == 0) return null;
        if (category == SONGS) return new String[]{"נגן את כל התוצאות", "ערבב ונגן את כל התוצאות", songsView.artLabel()};
        return new String[]{"ערבב ונגן את כל השירים בתוצאות"};
    }

    @Override
    public void onExtraOption(int index) {
        if (level == DRILL) {
            drill.toggleArt();
            return;
        }
        if (category == SONGS && index == 2) {
            songsView.toggleArt();
            return;
        }
        final boolean shuffled = category != SONGS || index == 1;
        collectAll(new Library.Callback<List<Song>>() {
            @Override public void done(List<Song> s) { host.songActions().play(s, shuffled, null); }
        });
    }

    @Override
    public boolean onAction(KeyAction a) {
        if (level == DRILL) return drill.handleAction(a);
        if (a == KeyAction.SEARCH && !field.hasFocus()) {   // 0 כשכבר במסך החיפוש
            focusQuery();
            return true;
        }
        View f = findFocus();
        if (f == null) return false;
        if (f == field) return false;   // בזמן הקלדה המקשים עוברים לשדה (KeyDispatcher), ↓ עובר לצ'יפים
        for (TextView c : filterChips) {
            if (f == c) {
                switch (a) {
                    case LEFT:
                    case RIGHT:
                        return ChipNav.move(filterChips, f, a == KeyAction.LEFT);
                    case OK:
                        f.performClick();
                        return true;
                    case OK_LONG:
                        return true;
                    default:
                        return false;
                }
            }
        }
        if (category == SONGS) return songsView.handleAction(a);
        return lists[category].handleAction(a);
    }

    @Override
    public boolean onBack() {
        if (level == DRILL) {
            if (drill.onBack()) return true;
            closeDrill(true);
            return true;
        }
        if (category == SONGS && songsView.hasFocus() && songsView.onBack()) return true;
        if (field.hasFocus()) {
            if (field.getText().length() > 0) {   // Back ראשון בשדה: מנקה
                field.setText("");
                return true;
            }
            return false;   // שדה ריק: עוזבים את הכרטיסייה
        }
        field.requestFocus();
        return true;
    }

    @Override
    public void onShow() {
        if (!loaded && !loading) loadIndex();
        else if (dirty && !loading) loadIndex();
        if (level == RESULTS && (query().length() == 0 || !hasFocusTarget())) {
            focusQuery();
            return;
        }
        super.onShow();
    }

    private boolean hasFocusTarget() { return count(category) > 0; }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Library.get(host).addListener(libListener);
    }

    @Override
    protected void onDetachedFromWindow() {
        main.removeCallbacks(runQuery);
        Library.get(host).removeListener(libListener);
        worker.shutdown();
        super.onDetachedFromWindow();
    }

    // ---------------------------------------------------------------- רשימת תוצאות: תיקיות / אמנים / אלבומים

    private final class ResultList extends LinearLayout {
        private final int icon;
        private final String plural;
        private final ArrayList<Object> shown = new ArrayList<Object>();
        private final TextView tCount;
        private final ListView list;
        private final BaseAdapter adapter;

        ResultList(int icon, String plural) {
            super(host);
            this.icon = icon;
            this.plural = plural;
            setOrientation(VERTICAL);

            tCount = new TextView(host);
            tCount.setTextColor(Theme.dim);
            tCount.setTextSize(12);
            tCount.setSingleLine(true);
            tCount.setGravity(Gravity.START);
            tCount.setPadding(Dp.px(12), Dp.px(4), Dp.px(12), Dp.px(2));
            addView(tCount, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            list = new ListView(host);
            list.setItemsCanFocus(false);
            list.setSelector(Theme.roundStroke(Theme.focusFill, Theme.accent, 2, 10));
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
                    InfoRow r = convert instanceof InfoRow ? (InfoRow) convert
                            : new InfoRow(getContext(), ResultList.this.icon);
                    Object o = shown.get(i);
                    r.bind(nameOf(o), describe(o));
                    return r;
                }
            };
            list.setAdapter(adapter);
            list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
                @Override public void onItemClick(AdapterView<?> p, View v, int pos, long id) { open(pos); }
            });
            list.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
                @Override public boolean onItemLongClick(AdapterView<?> p, View v, int pos, long id) {
                    menu(pos);
                    return true;
                }
            });
            addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        }

        private String describe(Object o) {
            if (o instanceof FolderInfo) {
                FolderInfo f = (FolderInfo) o;
                String songs = f.totalSongs == 1 ? "שיר אחד" : Fmt.count(f.totalSongs) + " שירים";
                String subs = f.subfolderCount == 0 ? "" : (f.subfolderCount == 1 ? "תיקייה אחת \u00B7 "
                        : Fmt.count(f.subfolderCount) + " תיקיות \u00B7 ");
                return subs + songs + " \u00B7 " + Fmt.duration(f.totalDuration);
            }
            if (o instanceof PersonInfo) {
                PersonInfo p = (PersonInfo) o;
                String albums = p.albumCount == 1 ? "אלבום אחד" : Fmt.count(p.albumCount) + " אלבומים";
                String songs = p.songCount == 1 ? "שיר אחד" : Fmt.count(p.songCount) + " שירים";
                return albums + " \u00B7 " + songs + " \u00B7 " + Fmt.duration(p.duration);
            }
            AlbumInfo a = (AlbumInfo) o;
            String songs = a.songCount == 1 ? "שיר אחד" : Fmt.count(a.songCount) + " שירים";
            return a.displayArtist() + " \u00B7 " + songs;
        }

        void setItems(List<Object> items) {
            shown.clear();
            shown.addAll(items);
            adapter.notifyDataSetChanged();
            list.setSelection(0);
            tCount.setText(Fmt.count(shown.size()) + " " + plural + " נמצאו");
        }

        void focusDefault() {
            if (!shown.isEmpty()) list.requestFocus();
        }

        void selectIndex(int pos) {
            final int at = Math.max(0, Math.min(pos, shown.size() - 1));
            list.post(new Runnable() {
                @Override public void run() { list.setSelection(at); }
            });
            list.requestFocus();
        }

        private int selected() {
            int p = list.getSelectedItemPosition();
            return p < 0 ? list.getFirstVisiblePosition() : p;
        }

        private void open(int pos) {
            if (pos < 0 || pos >= shown.size()) return;
            openDrill(category, pos, shown.get(pos));
        }

        private void menu(int pos) {
            if (pos < 0 || pos >= shown.size()) return;
            itemMenu(shown.get(pos));
        }

        boolean handleAction(KeyAction a) {
            View f = findFocus();
            if (f != list) return false;
            switch (a) {
                case OK:
                    open(selected());
                    return true;
                case OK_LONG:
                    menu(selected());
                    return true;
                default:
                    return false;   // ←→ מחליפים כרטיסייה, 1 ו-3 על השיר המתנגן, ↑↓ מערכת הפוקוס
            }
        }
    }
}