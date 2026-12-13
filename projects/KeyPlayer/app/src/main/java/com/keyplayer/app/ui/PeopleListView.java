package com.keyplayer.app.ui;

import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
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

import com.keyplayer.app.data.Library;
import com.keyplayer.app.data.PersonInfo;
import com.keyplayer.app.data.Prefs;
import com.keyplayer.app.data.Song;
import com.keyplayer.app.service.PlaybackEngine;
import com.keyplayer.app.ui.widget.IconView;
import com.keyplayer.app.ui.widget.InfoRow;
import com.keyplayer.app.ui.widget.OverlayMenu;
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
 * שלב 7: רשימת אמנים / אמני אלבום / מלחינים (סוג לפי PersonInfo.ARTISTS...). ספירה, צ'יפים מיון / חיפוש,
 * שדה חיפוש, ListView של InfoRow. OK פותח (דרך Opener), OK ארוך = תפריט ⋯ (נגן, ערבב ונגן, נגן אחרי הנוכחי,
 * הוסף לסוף התור, על כל שירי האיש). המיון נשמר לכל סוג בנפרד (prefKey + סוג).
 */
public class PeopleListView extends LinearLayout {
    public interface Opener {
        void onOpen(PersonInfo person);
    }

    private static final String[] SORT_NAMES = {"שם", "אלבומים", "שירים", "משך"};

    private final MainActivity host;
    private final PlaybackEngine engine;
    private final String prefKey;
    private final Opener opener;
    private final Collator collator = Collator.getInstance();
    private final ArrayList<PersonInfo> all = new ArrayList<PersonInfo>();
    private final ArrayList<PersonInfo> shown = new ArrayList<PersonInfo>();

    private TextView tCount, tEmpty, chipSort, chipSearch;
    private EditText search;
    private ListView list;
    private BaseAdapter adapter;
    private View[] chips;
    private int kind;

    public PeopleListView(MainActivity host, String prefKey, Opener opener) {
        super(host);
        this.host = host;
        this.engine = PlaybackEngine.get(host);
        this.prefKey = prefKey;
        this.opener = opener;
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
        chips = new View[]{chipSort, chipSearch};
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
                        : new InfoRow(getContext(), IconView.ARTIST);
                PersonInfo p = shown.get(i);
                r.bind(p.displayName(), describe(p));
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

    private static String describe(PersonInfo p) {
        String songs = p.songCount == 1 ? "שיר אחד" : Fmt.count(p.songCount) + " שירים";
        String albums = p.albumCount == 1 ? "אלבום אחד" : Fmt.count(p.albumCount) + " אלבומים";
        return albums + " \u00B7 " + songs + " \u00B7 " + Fmt.duration(p.duration);
    }

    // ---------------------------------------------------------------- API למסכים

    /** סוג הרשימה (משנה את מפתח המיון). קוראים לפני setPeople. */
    public void setKind(int kind) {
        this.kind = kind;
        if (search.getVisibility() == View.VISIBLE) {
            search.setText("");
            search.setVisibility(View.GONE);
        }
        updateChips();
    }

    public void setPeople(List<PersonInfo> people) {
        all.clear();
        all.addAll(people);
        resort();
    }

    public void focusDefault() {
        if (!shown.isEmpty()) list.requestFocus();
        else chipSort.requestFocus();
    }

    /** אחרי חזרה מרמה פנימית: הפוקוס על אותו שם. */
    public void selectPerson(String name) {
        int idx = 0;
        if (name != null) {
            for (int i = 0; i < shown.size(); i++) {
                if (shown.get(i).name.equals(name)) {
                    idx = i;
                    break;
                }
            }
        }
        final int at = idx;
        list.post(new Runnable() {
            @Override public void run() { list.setSelection(at); }
        });
        list.requestFocus();
    }

    public PersonInfo selectedPerson() {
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

    public boolean handleAction(KeyAction a) {
        View f = findFocus();
        if (f == null) return false;
        switch (a) {
            case LEFT:
            case RIGHT:
                return f != list && ChipNav.move(chips, f, a == KeyAction.LEFT);
            case OK:
                if (f == list) {
                    open(selected());
                    return true;
                }
                f.performClick();
                return true;
            case OK_LONG:
                if (f == list) menu(selected());
                return true;
            default:
                return false;
        }
    }

    // ---------------------------------------------------------------- פעולות

    private int selected() {
        int p = list.getSelectedItemPosition();
        return p < 0 ? list.getFirstVisiblePosition() : p;
    }

    private void open(int pos) {
        if (pos < 0 || pos >= shown.size()) return;
        opener.onOpen(shown.get(pos));
    }

    private void menu(int pos) {
        if (pos < 0 || pos >= shown.size()) return;
        final PersonInfo p = shown.get(pos);
        String[] labels = {"נגן", "ערבב ונגן", "נגן אחרי הנוכחי", "הוסף לסוף התור"};
        host.showMenu(p.displayName(), labels, new OverlayMenu.Listener() {
            @Override public void onPick(final int index) {
                Library.get(host).loadSongsOfPerson(kind, p.name, new Library.Callback<List<Song>>() {
                    @Override public void done(List<Song> s) { run(s, index, p.displayName()); }
                });
            }

            @Override public void onDismiss() {}
        });
    }

    private void run(List<Song> s, int mode, String name) {
        if (s.isEmpty()) {
            host.showHint("אין שירים");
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

    private void showSortMenu() {
        int cur = sortMode();
        String[] labels = new String[SORT_NAMES.length];
        for (int i = 0; i < labels.length; i++) {
            labels[i] = (i == cur ? "\u25CF " : "") + SORT_NAMES[i];
        }
        host.showMenu("מיון לפי", labels, new OverlayMenu.Listener() {
            @Override public void onPick(int index) {
                Prefs.setListSort(host, key(), index);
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

    private String key() { return prefKey + kind; }

    private int sortMode() {
        int m = Prefs.listSort(host, key());
        return m < 0 || m >= SORT_NAMES.length ? 0 : m;
    }

    private void resort() {
        final int mode = sortMode();
        Collections.sort(all, new Comparator<PersonInfo>() {
            @Override public int compare(PersonInfo x, PersonInfo y) {
                int r = 0;
                switch (mode) {
                    case 1:
                        r = y.albumCount - x.albumCount;
                        break;
                    case 2:
                        r = y.songCount - x.songCount;
                        break;
                    case 3:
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
            for (PersonInfo p : all) {
                String hay = p.displayName().toLowerCase(Locale.getDefault());
                boolean ok = true;
                for (String t : tokens) {
                    if (!hay.contains(t)) {
                        ok = false;
                        break;
                    }
                }
                if (ok) shown.add(p);
            }
        }
        adapter.notifyDataSetChanged();
        updateCount();
        tEmpty.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
        tEmpty.setText(all.isEmpty() ? "אין נתונים · סרוק דרך אפשרויות" : "לא נמצאו תוצאות");
        if (!shown.isEmpty()) {
            list.post(new Runnable() {
                @Override public void run() {
                    if (list.hasFocus() && list.getSelectedItemPosition() == ListView.INVALID_POSITION) {
                        list.setSelection(0);
                    }
                }
            });
        }
    }

    private void updateChips() {
        chipSort.setText("מיון: " + SORT_NAMES[sortMode()]);
    }

    private void updateCount() {
        boolean filtered = search.getText().toString().trim().length() > 0;
        int n = shown.size();
        tCount.setText((n == 1 ? "אחד" : Fmt.count(n)) + (filtered ? " נמצאו" : " ברשימה"));
    }
}