package com.keyplayer.app.ui;

import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.StateListDrawable;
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

import com.keyplayer.app.data.Prefs;
import com.keyplayer.app.data.Song;
import com.keyplayer.app.service.PlaybackEngine;
import com.keyplayer.app.ui.widget.OverlayMenu;
import com.keyplayer.app.ui.widget.SongRow;
import com.keyplayer.app.util.Dp;
import com.keyplayer.app.util.Fmt;
import com.keyplayer.app.util.KeyAction;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

/**
 * שלב 5: רשימת שירים משותפת. כל מסך שמציג שירים (כל השירים, תיקייה, אלבום, אמן, רשימת השמעה, תוצאות חיפוש)
 * עוטף את הרכיב הזה, נותן לו שירים ב-setSongs() ומעביר אליו את המקשים דרך handleAction().
 *
 * מכיל: שורת ספירה ומשך (\"N שירים\", או \"N שירים נמצאו\" בזמן סינון), צ'יפים ערבוב / מיון / חיפוש,
 * שדה חיפוש בתוך הרשימה (נפתח מהצ'יפ, Back סוגר ומנקה), ו-ListView של SongRow עם גלילה ופוקוס.
 *
 * מקשים: ↑↓ מערכת הפוקוס (ListView). OK על שורה = מנגן את הרשימה (כפי שמוצגת אחרי סינון) מהשיר הזה.
 * OK ארוך על שורה = תפריט פעולות קצר (שלב 11 מרחיב אותו). ←→ בין הצ'יפים, ובקצה עוברים כרטיסייה.
 * מקשי 1, 3 ו-* ברשימה יחוברו בשלבים 9 ו-11 (כרגע חיווי בלבד).
 *
 * מיון: נשמר ב-Prefs לפי prefKey (כל רשימה זוכרת מיון משלה). כרגע עולה בלבד.
 */
public class SongListView extends LinearLayout {
    private static final String[] SORT_NAMES = {"שם", "אמן", "אלבום", "משך", "תיקייה"};

    private static final class Item {
        final Song song;
        final String hay;
        int seq;   // המיקום המקורי כפי שהמסך סיפק (לסדר \"טבעי\")

        Item(Song s) {
            song = s;
            hay = (s.displayTitle() + " " + s.artist + " " + s.album + " " + s.fileName)
                    .toLowerCase(Locale.getDefault());
        }
    }

    private final MainActivity host;
    private final PlaybackEngine engine;
    private final String prefKey;
    private final Collator collator = Collator.getInstance();
    private final ArrayList<Item> all = new ArrayList<Item>();
    private final ArrayList<Item> shown = new ArrayList<Item>();

    private TextView tCount, tEmpty, chipShuffle, chipSort, chipSearch;
    private EditText search;
    private ListView list;
    private BaseAdapter adapter;
    private View[] chips;
    private boolean showArt;
    private String emptyText = "אין שירים";
    private String naturalLabel;                       // שלב 8: אפשרות מיון \"כפי שהרשימה מסודרת\" (ברירת מחדל)
    private HashMap<Long, String> extras;               // שלב 8: טקסט נוסף לשורה לפי מזהה שיר

    private final PlaybackEngine.Listener engineListener = new PlaybackEngine.Listener() {
        @Override public void onSongChanged(Song s) { adapter.notifyDataSetChanged(); }
    };

    public SongListView(MainActivity host, String prefKey) {
        super(host);
        this.host = host;
        this.prefKey = prefKey;
        this.engine = PlaybackEngine.get(host);
        this.showArt = Prefs.listShowArt(host);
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
        chipShuffle = chip("ערבב", new View.OnClickListener() {
            @Override public void onClick(View v) { shuffleAll(); }
        });
        chipSort = chip("", new View.OnClickListener() {
            @Override public void onClick(View v) { showSortMenu(); }
        });
        chipSearch = chip("חיפוש", new View.OnClickListener() {
            @Override public void onClick(View v) { openSearch(); }
        });
        chips = new View[]{chipShuffle, chipSort, chipSearch};
        for (View c : chips) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Dp.px(32), 1f);
            lp.setMargins(Dp.px(2), Dp.px(2), Dp.px(2), Dp.px(2));
            bar.addView(c, lp);
        }
        addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        search = new EditText(host);
        search.setHint("חיפוש ברשימה");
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
                SongRow r = convert instanceof SongRow ? (SongRow) convert : new SongRow(getContext());
                Song s = shown.get(i).song;
                Song cur = engine.current();
                r.bind(s, cur != null && cur.id == s.id, showArt,
                        extras == null ? null : extras.get(Long.valueOf(s.id)));
                return r;
            }
        };
        list.setAdapter(adapter);
        // מגע: אותן פעולות כמו OK ו-OK ארוך
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> p, View v, int pos, long id) { playAt(pos); }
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

    /** הדגשת הפוקוס של השורה נצבעת מאחוריה (השורות שקופות). */
    private static StateListDrawable selector() {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused},
                Theme.roundStroke(Theme.focusFill, Theme.accent, 2, 10));
        s.addState(new int[]{}, new ColorDrawable(Color.TRANSPARENT));
        return s;
    }

    // ---------------------------------------------------------------- API למסכים

    /** מחליף את תוכן הרשימה. הסדר נקבע לפי המיון השמור, והסינון הנוכחי נשמר. */
    public void setSongs(List<Song> songs) {
        all.clear();
        for (Song s : songs) {
            Item it = new Item(s);
            it.seq = all.size();
            all.add(it);
        }
        resort();
    }

    /**
     * שלב 8: מוסיף אפשרות מיון ראשונה (וברירת המחדל) שמשאירה את הסדר שהמסך סיפק, למשל "הכי מושמעים קודם".
     * קוראים לפני setSongs. null = בלי (ההתנהגות הרגילה).
     */
    public void setNaturalOrder(String label) {
        naturalLabel = label;
        updateChips();
    }

    /** שלב 8: טקסט נוסף בשורה (מספר השמעות וכו'), לפי id של שיר. null מנקה. */
    public void setExtras(HashMap<Long, String> map) {
        extras = map;
        adapter.notifyDataSetChanged();
    }

    /** הטקסט כשהרשימה ריקה לגמרי (בלי סינון). */
    public void setEmptyText(String s) {
        emptyText = s;
        updateEmpty();
    }

    public void focusDefault() {
        if (!shown.isEmpty()) list.requestFocus();
        else chipShuffle.requestFocus();
    }

    public boolean capturesTyping() { return search.hasFocus(); }

    /** Back: סוגר חיפוש ומנקה את הסינון. */
    public boolean onBack() {
        if (search.getVisibility() == View.VISIBLE) {
            closeSearch();
            return true;
        }
        return false;
    }

    public String artLabel() {
        return showArt ? "הסתר תמונות ברשימה" : "הצג תמונות ברשימה";
    }

    public void toggleArt() {
        showArt = !showArt;
        Prefs.setListShowArt(host, showArt);
        adapter.notifyDataSetChanged();
    }

    /** השירים כפי שמוצגים עכשיו (אחרי מיון וסינון). */
    public ArrayList<Song> shownSongs() {
        ArrayList<Song> out = new ArrayList<Song>(shown.size());
        for (Item it : shown) out.add(it.song);
        return out;
    }

    /** מחזיר true אם המקש טופל. */
    public boolean handleAction(KeyAction a) {
        View f = findFocus();
        switch (a) {
            case LEFT:
            case RIGHT:
                return f != null && horizontalChips(f, a == KeyAction.LEFT);
            case OK:
                if (f == list) {
                    playAt(list.getSelectedItemPosition());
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
            default:
                return false;
        }
    }

    // ---------------------------------------------------------------- פעולות

    private String[] sortNames() {
        if (naturalLabel == null) return SORT_NAMES;
        // התפריט הצף מוגבל ל-5 שורות: ברשימות עם סדר טבעי מוותרים על מיון "תיקייה"
        String[] n = new String[SORT_NAMES.length];
        n[0] = naturalLabel;
        System.arraycopy(SORT_NAMES, 0, n, 1, SORT_NAMES.length - 1);
        return n;
    }

    private int sortMode() {
        int m = Prefs.listSort(host, prefKey);
        return m < 0 || m >= sortNames().length ? 0 : m;
    }

    private void playAt(int pos) {
        if (pos < 0) pos = list.getFirstVisiblePosition();
        if (pos < 0 || pos >= shown.size()) return;
        engine.playSongs(shownSongs(), pos);
        host.showHint("מנגן · " + shown.get(pos).song.displayTitle());
    }

    private void shuffleAll() {
        if (shown.isEmpty()) {
            host.showHint("אין שירים לערבוב");
            return;
        }
        engine.playShuffled(shownSongs());
        host.showHint("ערבוב · " + Fmt.count(shown.size()) + " שירים");
    }

    /** תפריט קצר לשורה. שלב 11 מחליף אותו בתפריט המלא (פרטי שיר, העבר, שתף, מחק...). */
    private void rowMenu(int pos) {
        if (pos < 0) pos = list.getFirstVisiblePosition();
        if (pos < 0 || pos >= shown.size()) return;
        final int at = pos;
        final Song song = shown.get(pos).song;
        String[] labels = {"נגן מכאן", "נגן אחרי הנוכחי", "הוסף לסוף התור"};
        host.showMenu(song.displayTitle(), labels, new OverlayMenu.Listener() {
            @Override public void onPick(int index) {
                if (index == 0) {
                    playAt(at);
                } else if (index == 1) {
                    engine.playNext(Collections.singletonList(song));
                    host.showHint("יתנגן אחרי הנוכחי");
                } else {
                    engine.addToEnd(Collections.singletonList(song));
                    host.showHint("נוסף לסוף התור");
                }
            }

            @Override public void onDismiss() {}
        });
    }

    private void showSortMenu() {
        int cur = sortMode();
        String[] names = sortNames();
        String[] labels = new String[names.length];
        for (int i = 0; i < labels.length; i++) {
            labels[i] = (i == cur ? "\u25CF " : "") + names[i];
        }
        host.showMenu("מיון לפי", labels, new OverlayMenu.Listener() {
            @Override public void onPick(int index) {
                Prefs.setListSort(host, prefKey, index);
                resort();
                updateChips();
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

    // ---------------------------------------------------------------- מיון וסינון

    private void resort() {
        final boolean natural = naturalLabel != null && sortMode() == 0;
        final int mode = naturalLabel != null ? sortMode() - 1 : sortMode();
        Collections.sort(all, new Comparator<Item>() {
            @Override public int compare(Item a, Item b) {
                if (natural) return a.seq - b.seq;
                Song x = a.song;
                Song y = b.song;
                int r = 0;
                switch (mode) {
                    case 1:
                        r = collator.compare(x.displayArtist(), y.displayArtist());
                        if (r == 0) r = collator.compare(x.displayAlbum(), y.displayAlbum());
                        if (r == 0) r = x.track - y.track;
                        break;
                    case 2:
                        r = collator.compare(x.displayAlbum(), y.displayAlbum());
                        if (r == 0) r = x.track - y.track;
                        break;
                    case 3:
                        r = x.durationMs < y.durationMs ? -1 : (x.durationMs == y.durationMs ? 0 : 1);
                        break;
                    case 4:
                        r = x.path.compareToIgnoreCase(y.path);
                        break;
                    default:
                        break;
                }
                if (r == 0) r = collator.compare(x.displayTitle(), y.displayTitle());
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
            for (Item it : all) {
                boolean ok = true;
                for (String t : tokens) {
                    if (!it.hay.contains(t)) {
                        ok = false;
                        break;
                    }
                }
                if (ok) shown.add(it);
            }
        }
        adapter.notifyDataSetChanged();
        updateCount();
        updateEmpty();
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

    private void updateChips() {
        chipSort.setText("מיון: " + sortNames()[sortMode()]);
    }

    private void updateCount() {
        long ms = 0;
        for (Item it : shown) ms += it.song.durationMs;
        boolean filtered = search.getText().toString().trim().length() > 0;
        tCount.setText(Fmt.count(shown.size()) + " שירים" + (filtered ? " נמצאו" : "")
                + " \u00B7 " + Fmt.duration(ms));
    }

    private void updateEmpty() {
        boolean empty = shown.isEmpty();
        tEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        tEmpty.setText(all.isEmpty() ? emptyText : "לא נמצאו שירים");
    }

    // ---------------------------------------------------------------- מחזור חיים

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        engine.addListener(engineListener);
        adapter.notifyDataSetChanged();
    }

    /** חובה להסיר מאזין: אחרת הוא מחזיק Activity ישן אחרי recreate(). */
    @Override
    protected void onDetachedFromWindow() {
        engine.removeListener(engineListener);
        super.onDetachedFromWindow();
    }
}
