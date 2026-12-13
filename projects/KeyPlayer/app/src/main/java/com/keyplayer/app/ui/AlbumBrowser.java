package com.keyplayer.app.ui;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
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
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import com.keyplayer.app.data.AlbumInfo;
import com.keyplayer.app.data.Library;
import com.keyplayer.app.data.Prefs;
import com.keyplayer.app.data.Song;
import com.keyplayer.app.service.PlaybackEngine;
import com.keyplayer.app.ui.widget.IconView;
import com.keyplayer.app.ui.widget.OverlayMenu;
import com.keyplayer.app.util.AlbumArt;
import com.keyplayer.app.util.Dp;
import com.keyplayer.app.util.Fmt;
import com.keyplayer.app.util.KeyAction;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * שלב 7: רכיב אלבומים משותף (כרטיסיית אלבומים, ואלבומי אמן/מלחין). גריד תמונות (ברירת מחדל, 2 עמודות)
 * או רשימה. מכיל ספירה, צ'יפים מיון / חיפוש / תצוגה (ועוד "כל השירים" אם המסך ביקש), שדה חיפוש.
 *
 * מקשים: בגריד ↑↓ בין שורות, ←→ בין תאים (פריסה RTL: התא הראשון מימין, שמאלה = הבא), ובקצה השורה עוברים
 * כרטיסייה. מעל השורה הראשונה ↑ עובר לצ'יפים. OK פותח (דרך Opener), OK ארוך = תפריט ⋯ (נגן, ערבב ונגן,
 * נגן אחרי הנוכחי, הוסף לסוף התור). בצ'יפים ←→ בין הצ'יפים.
 *
 * הבחירה בגריד נשמרת ב-gridPos (אינדקס ב-shown), לא בבחירה של ה-ListView: שורת ListView מחזיקה כמה תאים.
 * ב-ListView הפוקוס נשאר (ה-ListView הוא הפוקוס), והצביעה של התא הנבחר נעשית בקוד.
 */
public class AlbumBrowser extends LinearLayout {
    public interface Opener {
        void onOpen(AlbumInfo album);
    }

    private static final String[] SORT_NAMES = {"שם", "אמן", "שנה", "מספר שירים", "משך"};
    private static final int COLS = 2;
    private static final int ROW_DP = 122, ART_DP = 72, THUMB_DP = 36;

    private final MainActivity host;
    private final PlaybackEngine engine;
    private final String prefKey;
    private final Opener opener;
    private final Collator collator = Collator.getInstance();
    private final ArrayList<AlbumInfo> all = new ArrayList<AlbumInfo>();
    private final ArrayList<AlbumInfo> shown = new ArrayList<AlbumInfo>();

    private TextView tCount, tEmpty, chipSort, chipSearch, chipView, chipAll;
    private EditText search;
    private ListView list;
    private BaseAdapter adapter;
    private View[] chips;
    private boolean grid;
    private int gridPos;
    private Runnable allAction;
    private String emptyText = "אין אלבומים";

    private final View.OnClickListener cellClick = new View.OnClickListener() {
        @Override public void onClick(View v) {
            Object t = v.getTag();
            if (t instanceof Integer) {
                gridPos = ((Integer) t).intValue();
                adapter.notifyDataSetChanged();
                open(gridPos);
            }
        }
    };
    private final View.OnLongClickListener cellLong = new View.OnLongClickListener() {
        @Override public boolean onLongClick(View v) {
            Object t = v.getTag();
            if (t instanceof Integer) {
                gridPos = ((Integer) t).intValue();
                adapter.notifyDataSetChanged();
                menu(gridPos);
                return true;
            }
            return false;
        }
    };

    public AlbumBrowser(MainActivity host, String prefKey, Opener opener) {
        super(host);
        this.host = host;
        this.engine = PlaybackEngine.get(host);
        this.prefKey = prefKey;
        this.opener = opener;
        this.grid = Prefs.albumsGrid(host);
        setOrientation(VERTICAL);

        tCount = new TextView(host);
        tCount.setTextColor(Theme.dim);
        tCount.setTextSize(12);
        tCount.setSingleLine(true);
        tCount.setGravity(Gravity.START);
        tCount.setPadding(Dp.px(12), Dp.px(4), Dp.px(12), Dp.px(2));
        addView(tCount, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout bar = new LinearLayout(host);
        bar.setOrientation(HORIZONTAL);
        bar.setPadding(Dp.px(6), 0, Dp.px(6), 0);
        chipSort = chip("", new View.OnClickListener() {
            @Override public void onClick(View v) { showSortMenu(); }
        });
        chipSearch = chip("חיפוש", new View.OnClickListener() {
            @Override public void onClick(View v) { openSearch(); }
        });
        chipView = chip("", new View.OnClickListener() {
            @Override public void onClick(View v) { toggleView(); }
        });
        chipAll = chip("כל השירים", new View.OnClickListener() {
            @Override public void onClick(View v) { if (allAction != null) allAction.run(); }
        });
        chipAll.setVisibility(View.GONE);
        chips = new View[]{chipAll, chipSort, chipSearch, chipView};
        for (View c : chips) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Dp.px(32), 1f);
            lp.setMargins(Dp.px(2), Dp.px(2), Dp.px(2), Dp.px(2));
            bar.addView(c, lp);
        }
        addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        search = new EditText(host);
        search.setHint("חיפוש אלבום");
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
        addView(search, slp);

        FrameLayout body = new FrameLayout(host);
        list = new ListView(host);
        list.setItemsCanFocus(false);
        list.setCacheColorHint(Color.TRANSPARENT);
        list.setOverScrollMode(View.OVER_SCROLL_NEVER);
        adapter = new BaseAdapter() {
            @Override public int getCount() {
                return grid ? (shown.size() + COLS - 1) / COLS : shown.size();
            }

            @Override public Object getItem(int i) { return i; }

            @Override public long getItemId(int i) { return i; }

            @Override public View getView(int i, View convert, ViewGroup parent) {
                if (grid) {
                    GridRow r = convert instanceof GridRow ? (GridRow) convert
                            : new GridRow(getContext(), cellClick, cellLong);
                    boolean foc = list.hasFocus();
                    for (int c = 0; c < COLS; c++) {
                        int idx = i * COLS + c;
                        r.cell(c).bind(idx < shown.size() ? shown.get(idx) : null, idx, foc && idx == gridPos);
                    }
                    return r;
                }
                ListRow r = convert instanceof ListRow ? (ListRow) convert : new ListRow(getContext());
                r.bind(shown.get(i));
                return r;
            }
        };
        applyViewMode();
        list.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean hasFocus) {
                if (grid) adapter.notifyDataSetChanged();
            }
        });
        // מגע ברשימה (בגריד המגע מטופל בתאים)
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> p, View v, int pos, long id) {
                if (!grid) open(pos);
            }
        });
        list.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override public boolean onItemLongClick(AdapterView<?> p, View v, int pos, long id) {
                if (grid) return false;
                menu(pos);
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
        addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        updateChips();
        updateCount();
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

    /** מצב גריד: בלי selector של ה-ListView (הצביעה בתא). מצב רשימה: selector רגיל של פוקוס. */
    private void applyViewMode() {
        if (grid) {
            list.setSelector(new ColorDrawable(Color.TRANSPARENT));
            list.setDivider(null);
            list.setDividerHeight(0);
        } else {
            list.setSelector(Theme.roundStroke(Theme.focusFill, Theme.accent, 2, 10));
            list.setDrawSelectorOnTop(false);
            list.setDivider(new ColorDrawable(Theme.night ? 0xFF222222 : 0xFFDDDDDD));
            list.setDividerHeight(1);
        }
        list.setAdapter(adapter);
    }

    // ---------------------------------------------------------------- API למסכים

    public void setAlbums(List<AlbumInfo> albums) {
        all.clear();
        all.addAll(albums);
        resort();
    }

    public void setEmptyText(String s) {
        emptyText = s;
        updateEmpty();
    }

    /** מציג צ'יפ נוסף "כל השירים" (באלבומי אמן). */
    public void setAllSongsAction(String label, Runnable r) {
        allAction = r;
        chipAll.setText(label);
        chipAll.setVisibility(r == null ? View.GONE : View.VISIBLE);
    }

    public void focusDefault() {
        if (!shown.isEmpty()) list.requestFocus();
        else chipSort.requestFocus();
    }

    /** אחרי חזרה מאלבום: הפוקוס והבחירה על אותו אלבום. */
    public void selectAlbum(AlbumInfo key) {
        int idx = 0;
        if (key != null) {
            for (int i = 0; i < shown.size(); i++) {
                if (shown.get(i).sameAs(key)) {
                    idx = i;
                    break;
                }
            }
        }
        select(idx);
        list.requestFocus();
    }

    public AlbumInfo selectedAlbum() {
        int p = selected();
        return p >= 0 && p < shown.size() ? shown.get(p) : null;
    }

    public boolean capturesTyping() { return search.hasFocus(); }

    public boolean onBack() {
        if (search.getVisibility() == View.VISIBLE) {
            closeSearch();
            return true;
        }
        return false;
    }

    /** מחזיר true אם המקש טופל. */
    public boolean handleAction(KeyAction a) {
        View f = findFocus();
        if (f == null) return false;
        if (f != list) {   // צ'יפים
            switch (a) {
                case LEFT:
                case RIGHT:
                    return ChipNav.move(chips, f, a == KeyAction.LEFT);
                case OK:
                    f.performClick();
                    return true;
                case OK_LONG:
                    return true;
                default:
                    return false;
            }
        }
        switch (a) {
            case UP:
                return grid && gridMove(-COLS);
            case DOWN:
                return grid && gridMove(COLS);
            case LEFT:
            case RIGHT:
                return grid && gridSide(a == KeyAction.LEFT);
            case OK:
                open(selected());
                return true;
            case OK_LONG:
                menu(selected());
                return true;
            default:
                return false;
        }
    }

    // ---------------------------------------------------------------- בחירה וגלילה

    private int selected() {
        return grid ? gridPos : list.getSelectedItemPosition();
    }

    private void select(int idx) {
        if (shown.isEmpty()) return;
        idx = Math.max(0, Math.min(idx, shown.size() - 1));
        if (grid) {
            gridPos = idx;
            ensureVisible();
            adapter.notifyDataSetChanged();
        } else {
            final int at = idx;
            list.post(new Runnable() {
                @Override public void run() { list.setSelection(at); }
            });
        }
    }

    private boolean gridMove(int d) {
        int n = shown.size();
        if (n == 0) return true;
        int np = gridPos + d;
        if (d < 0) {
            if (np < 0) {
                View v = list.focusSearch(View.FOCUS_UP);
                if (v != null) v.requestFocus();
                return true;
            }
        } else if (np >= n) {
            if (gridPos / COLS < (n - 1) / COLS) np = n - 1;   // שורה אחרונה חלקית
            else return true;
        }
        gridPos = np;
        ensureVisible();
        adapter.notifyDataSetChanged();
        return true;
    }

    /** ←→ בגריד. RTL: התא הראשון מימין, אז שמאלה = האינדקס הבא. בקצה השורה: false (עוברים כרטיסייה). */
    private boolean gridSide(boolean left) {
        int n = shown.size();
        if (n == 0) return false;
        int col = gridPos % COLS;
        if (left) {
            if (col == COLS - 1 || gridPos + 1 >= n) return false;
            gridPos++;
        } else {
            if (col == 0) return false;
            gridPos--;
        }
        adapter.notifyDataSetChanged();
        return true;
    }

    private void ensureVisible() {
        int row = gridPos / COLS;
        int first = list.getFirstVisiblePosition();
        int last = list.getLastVisiblePosition();
        View c0 = list.getChildAt(0);
        if (row < first || (row == first && c0 != null && c0.getTop() < 0)) {
            list.setSelectionFromTop(row, 0);
        } else if (row >= last) {
            list.setSelectionFromTop(row, Math.max(0, list.getHeight() - Dp.px(ROW_DP)));
        }
    }

    // ---------------------------------------------------------------- פעולות

    private void open(int pos) {
        if (pos < 0 || pos >= shown.size()) return;
        opener.onOpen(shown.get(pos));
    }

    private void menu(int pos) {
        if (pos < 0 || pos >= shown.size()) return;
        final AlbumInfo a = shown.get(pos);
        String[] labels = {"נגן", "ערבב ונגן", "נגן אחרי הנוכחי", "הוסף לסוף התור"};
        host.showMenu(a.displayName(), labels, new OverlayMenu.Listener() {
            @Override public void onPick(final int index) {
                Library.get(host).loadSongsOfAlbum(a.name, a.albumId, new Library.Callback<List<Song>>() {
                    @Override public void done(List<Song> s) { run(s, index, a.displayName()); }
                });
            }

            @Override public void onDismiss() {}
        });
    }

    private void run(List<Song> s, int mode, String name) {
        if (s.isEmpty()) {
            host.showHint("אין שירים באלבום");
            return;
        }
        String n = Fmt.count(s.size()) + " שירים";
        switch (mode) {
            case 0:
                engine.playSongs(s, 0);
                host.showHint("מנגן · " + name + " · " + n);
                break;
            case 1:
                engine.playShuffled(s);
                host.showHint("ערבוב · " + name + " · " + n);
                break;
            case 2:
                engine.playNext(s);
                host.showHint("יתנגנו אחרי הנוכחי · " + n);
                break;
            default:
                engine.addToEnd(s);
                host.showHint("נוספו לסוף התור · " + n);
                break;
        }
    }

    private void toggleView() {
        AlbumInfo keep = selectedAlbum();
        grid = !grid;
        Prefs.setAlbumsGrid(host, grid);
        applyViewMode();
        updateChips();
        if (keep != null) selectAlbum(null == keep ? null : keep);
        chipView.requestFocus();
    }

    private void showSortMenu() {
        int cur = sortMode();
        String[] labels = new String[SORT_NAMES.length];
        for (int i = 0; i < labels.length; i++) {
            labels[i] = (i == cur ? "\u25CF " : "") + SORT_NAMES[i];
        }
        host.showMenu("מיון לפי", labels, new OverlayMenu.Listener() {
            @Override public void onPick(int index) {
                Prefs.setListSort(host, prefKey, index);
                resort();
            }

            @Override public void onDismiss() {}
        });
    }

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

    // ---------------------------------------------------------------- מיון וסינון

    private int sortMode() {
        int m = Prefs.listSort(host, prefKey);
        return m < 0 || m >= SORT_NAMES.length ? 0 : m;
    }

    private void resort() {
        final int mode = sortMode();
        Collections.sort(all, new Comparator<AlbumInfo>() {
            @Override public int compare(AlbumInfo x, AlbumInfo y) {
                int r = 0;
                switch (mode) {
                    case 1:
                        r = collator.compare(x.displayArtist(), y.displayArtist());
                        break;
                    case 2:   // שנה עולה, בלי שנה בסוף
                        if (x.year != y.year) {
                            if (x.year == 0) return 1;
                            if (y.year == 0) return -1;
                            r = x.year - y.year;
                        }
                        break;
                    case 3:   // הרבה שירים קודם
                        r = y.songCount - x.songCount;
                        break;
                    case 4:   // ארוך קודם
                        r = y.duration < x.duration ? -1 : (y.duration == x.duration ? 0 : 1);
                        break;
                    default:
                        break;
                }
                if (r == 0) r = collator.compare(x.displayName(), y.displayName());
                return r;
            }
        });
        updateChips();
        applyFilter();
    }

    private void applyFilter() {
        String q = search.getText().toString().trim().toLowerCase(Locale.getDefault());
        shown.clear();
        if (q.length() == 0) {
            shown.addAll(all);
        } else {
            String[] tokens = q.split("\\s+");
            for (AlbumInfo a : all) {
                String hay = (a.displayName() + " " + a.displayArtist()).toLowerCase(Locale.getDefault());
                boolean ok = true;
                for (String t : tokens) {
                    if (!hay.contains(t)) {
                        ok = false;
                        break;
                    }
                }
                if (ok) shown.add(a);
            }
        }
        if (gridPos >= shown.size()) gridPos = Math.max(0, shown.size() - 1);
        adapter.notifyDataSetChanged();
        updateCount();
        updateEmpty();
        if (!grid) ensureListSelection();
    }

    private void ensureListSelection() {
        if (shown.isEmpty()) return;
        list.post(new Runnable() {
            @Override public void run() {
                if (list.hasFocus() && list.getSelectedItemPosition() == ListView.INVALID_POSITION) {
                    list.setSelection(0);
                }
            }
        });
    }

    private void updateChips() {
        chipSort.setText("מיון: " + SORT_NAMES[sortMode()]);
        chipView.setText(grid ? "תצוגה: רשת" : "תצוגה: רשימה");
    }

    private void updateCount() {
        boolean filtered = search.getText().toString().trim().length() > 0;
        int n = shown.size();
        tCount.setText((n == 1 ? "אלבום אחד" : Fmt.count(n) + " אלבומים") + (filtered ? " נמצאו" : ""));
    }

    private void updateEmpty() {
        tEmpty.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
        tEmpty.setText(all.isEmpty() ? emptyText : "לא נמצאו אלבומים");
    }

    // ---------------------------------------------------------------- שורות

    /** שורת גריד: COLS תאים. הכיוון RTL מהשורש: התא הראשון מימין. */
    private static final class GridRow extends LinearLayout {
        private final AlbumCell[] cells = new AlbumCell[COLS];

        GridRow(android.content.Context c, View.OnClickListener click, View.OnLongClickListener longClick) {
            super(c);
            setOrientation(HORIZONTAL);
            setLayoutParams(new ListView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Dp.px(ROW_DP)));
            setPadding(Dp.px(3), Dp.px(3), Dp.px(3), Dp.px(3));
            for (int i = 0; i < COLS; i++) {
                cells[i] = new AlbumCell(c);
                cells[i].setOnClickListener(click);
                cells[i].setOnLongClickListener(longClick);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
                lp.setMargins(Dp.px(3), Dp.px(2), Dp.px(3), Dp.px(2));
                addView(cells[i], lp);
            }
        }

        AlbumCell cell(int i) { return cells[i]; }
    }

    /** תא אלבום: ריבוע תמונה (עם אייקון כשאין תמונה), שם ואמן. הרקע = הרקע האחיד, selected = פוקוס. */
    private static final class AlbumCell extends LinearLayout {
        private final ImageView art;
        private final IconView placeholder;
        private final TextView name, sub;
        private long boundId = -1;

        AlbumCell(android.content.Context c) {
            super(c);
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER_HORIZONTAL);
            setPadding(Dp.px(4), Dp.px(4), Dp.px(4), Dp.px(2));
            setBackground(Theme.focusBackground());
            setClickable(true);

            FrameLayout box = new FrameLayout(c);
            box.setBackground(Theme.round(Theme.bg, 8));
            placeholder = new IconView(c, IconView.ALBUM);
            placeholder.setColor(Theme.dim);
            box.addView(placeholder, new FrameLayout.LayoutParams(Dp.px(32), Dp.px(32), Gravity.CENTER));
            art = new ImageView(c);
            art.setScaleType(ImageView.ScaleType.CENTER_CROP);
            box.addView(art, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            addView(box, new LinearLayout.LayoutParams(Dp.px(ART_DP), Dp.px(ART_DP)));

            name = line(c, Theme.text, 12);
            sub = line(c, Theme.dim, 10);
            name.setGravity(Gravity.CENTER_HORIZONTAL);
            sub.setGravity(Gravity.CENTER_HORIZONTAL);
            LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            np.topMargin = Dp.px(3);
            addView(name, np);
            addView(sub, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        private TextView line(android.content.Context c, int color, float sp) {
            TextView t = new TextView(c);
            t.setTextColor(color);
            t.setTextSize(sp);
            t.setSingleLine(true);
            t.setEllipsize(TextUtils.TruncateAt.END);
            return t;
        }

        void bind(AlbumInfo a, int index, boolean selected) {
            if (a == null) {
                setVisibility(View.INVISIBLE);
                setTag(null);
                boundId = -1;
                return;
            }
            setVisibility(View.VISIBLE);
            setTag(Integer.valueOf(index));
            setSelected(selected);
            name.setText(a.displayName());
            sub.setText(a.displayArtist() + " \u00B7 " + Fmt.count(a.songCount));
            if (boundId != a.sampleId) {
                boundId = a.sampleId;
                art.setImageBitmap(null);
                placeholder.setVisibility(View.VISIBLE);
                if (a.sampleId != 0) {
                    AlbumArt.load(getContext(), a.sampleSong(), Dp.px(ART_DP), new AlbumArt.Callback() {
                        @Override public void done(long id, Bitmap bitmap) {
                            if (id == boundId && bitmap != null) {
                                art.setImageBitmap(bitmap);
                                placeholder.setVisibility(View.GONE);
                            }
                        }
                    });
                }
            }
        }
    }

    /** שורת רשימה: תמונה קטנה, שם, אמן · שירים · שנה. רקע שקוף (מסגרת הפוקוס מה-selector של ה-ListView). */
    private static final class ListRow extends LinearLayout {
        private final ImageView thumb;
        private final TextView title, sub;
        private long boundId = -1;

        ListRow(android.content.Context c) {
            super(c);
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setMinimumHeight(Dp.px(50));
            setPadding(Dp.px(8), Dp.px(5), Dp.px(8), Dp.px(5));

            thumb = new ImageView(c);
            thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
            thumb.setBackground(Theme.round(Theme.surface, 8));
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(Dp.px(THUMB_DP), Dp.px(THUMB_DP));
            tp.setMarginEnd(Dp.px(8));
            addView(thumb, tp);

            LinearLayout texts = new LinearLayout(c);
            texts.setOrientation(VERTICAL);
            title = line(c, Theme.text, 14);
            sub = line(c, Theme.dim, 11);
            texts.addView(title, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            texts.addView(sub, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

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

        void bind(AlbumInfo a) {
            title.setText(a.displayName());
            String s = a.displayArtist() + " \u00B7 " + (a.songCount == 1 ? "שיר אחד" : Fmt.count(a.songCount) + " שירים");
            if (a.year > 0) s += " \u00B7 " + a.year;
            sub.setText(s);
            if (boundId != a.sampleId) {
                boundId = a.sampleId;
                thumb.setImageBitmap(null);
                if (a.sampleId != 0) {
                    AlbumArt.load(getContext(), a.sampleSong(), Dp.px(THUMB_DP), new AlbumArt.Callback() {
                        @Override public void done(long id, Bitmap bitmap) {
                            if (id == boundId && bitmap != null) thumb.setImageBitmap(bitmap);
                        }
                    });
                }
            }
        }
    }
}
