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

import java.util.ArrayList;
import java.util.Collections;
import java.util.Locale;

/**
 * שלב 10: כרטיסיית התורים. מציגה את התור החי של המנוע (PlaybackEngine) כרשימה לפי סדר ההשמעה.
 *
 * למעלה: מיקום ומשך כולל (\"12/144 · 8:12:30\"), ואז צ'יפים: בורר תורים (\"תור A ▾\"), ערבוב, חיפוש.
 * הרשימה בנויה לפי מקום בתור (לא לפי מזהה שיר), כי אותו שיר יכול להופיע בתור כמה פעמים.
 *
 * מקשים: OK על שורה = קופץ לשיר הזה ומנגן. OK ארוך = תפריט (נגן מכאן, הזז בתור, הסר מהתור, הוסף לרשימה, מועדף).
 * הזזה: \"הזז בתור\" אוחז בשורה, ↑↓ מזיזים, OK (או Back) משחרר. ההזזה בפועל מתבצעת במנוע בשחרור, בצעד אחד.
 * 1 / 3 על השורה שבפוקוס = מועדף / הוסף לרשימה. ←→ בין הצ'יפים, ובקצה (וגם מהרשימה) עוברים כרטיסייה.
 * אפשרויות (מקש רך שמאלי): תור חדש, שמור תור כרשימה, נקה תור, סגור תור, תמונות.
 */
public class QueueScreen extends BaseScreen {
    private static final class Item {
        final Song song;
        final int qi;          // המקום בסדר ההשמעה של המנוע
        final String hay;

        Item(Song s, int qi) {
            this.song = s;
            this.qi = qi;
            this.hay = (s.displayTitle() + " " + s.artist + " " + s.album + " " + s.fileName)
                    .toLowerCase(Locale.getDefault());
        }
    }

    private final MainActivity host;
    private final PlaybackEngine engine;
    private final ArrayList<Item> all = new ArrayList<Item>();
    private final ArrayList<Item> shown = new ArrayList<Item>();

    private final TextView tInfo, tEmpty, chipQueue, chipShuffle, chipSearch;
    private final EditText search;
    private final ListView list;
    private final BaseAdapter adapter;
    private final View[] chips;
    private boolean showArt;
    private boolean dirty = true;          // נתוני המנוע השתנו בזמן שהמסך מוסתר
    private boolean scrollToCurrent = true;
    private boolean loaded;
    private int grabbed = -1;              // המקום הנוכחי של השורה האחוזה
    private int grabFrom = -1;             // המקום שממנו נאחזה

    private final PlaybackEngine.Listener engineListener = new PlaybackEngine.Listener() {
        @Override public void onSongChanged(Song s) {
            if (!isShown()) {
                dirty = true;
                return;
            }
            adapter.notifyDataSetChanged();
            updateInfo();
        }

        @Override public void onQueueChanged() {
            if (grabbed >= 0) return;
            if (!isShown()) {
                dirty = true;
                return;
            }
            reload();
        }
    };

    public QueueScreen(MainActivity host) {
        super(host, Tab.QUEUE);
        this.host = host;
        this.engine = PlaybackEngine.get(host);
        this.showArt = Prefs.listShowArt(host);

        tInfo = new TextView(host);
        tInfo.setTextColor(Theme.dim);
        tInfo.setTextSize(12);
        tInfo.setSingleLine(true);
        tInfo.setGravity(Gravity.START);
        tInfo.setPadding(Dp.px(12), Dp.px(4), Dp.px(12), Dp.px(2));
        addView(tInfo, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout bar = new LinearLayout(host);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setPadding(Dp.px(6), 0, Dp.px(6), 0);
        chipQueue = chip("", new View.OnClickListener() {
            @Override public void onClick(View v) { showQueuePicker(); }
        });
        chipShuffle = chip("ערבוב", new View.OnClickListener() {
            @Override public void onClick(View v) { shuffleNow(); }
        });
        chipSearch = chip("חיפוש", new View.OnClickListener() {
            @Override public void onClick(View v) { openSearch(); }
        });
        chips = new View[]{chipQueue, chipShuffle, chipSearch};
        for (View c : chips) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Dp.px(32), c == chipQueue ? 1.4f : 1f);
            lp.setMargins(Dp.px(2), Dp.px(2), Dp.px(2), Dp.px(2));
            bar.addView(c, lp);
        }
        addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        search = new EditText(host);
        search.setHint("חיפוש בתור");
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
                Item it = shown.get(i);
                // ההדגשה לפי מקום בתור (גם כששיר מופיע פעמיים), והמספר בשורה לפי המקום המוצג
                r.bind(it.song, it.qi == engine.queueIndex(), showArt, String.valueOf(i + 1));
                r.setBackgroundColor(i == grabbed ? Theme.focusFill : Color.TRANSPARENT);
                return r;
            }
        };
        list.setAdapter(adapter);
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
        updateInfo();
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

    private static StateListDrawable selector() {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused},
                Theme.roundStroke(Theme.focusFill, Theme.accent, 2, 10));
        s.addState(new int[]{}, new ColorDrawable(Color.TRANSPARENT));
        return s;
    }

    // ---------------------------------------------------------------- טעינה

    /** בונה מחדש את הרשימה מהמנוע ושומר את מקום הבחירה (או קופץ לשיר הנוכחי אחרי החלפת תור). */
    private void reload() {
        dirty = false;
        int sel = list.getSelectedItemPosition();
        ArrayList<Song> snap = new ArrayList<Song>(engine.queueSnapshot());
        all.clear();
        for (int i = 0; i < snap.size(); i++) all.add(new Item(snap.get(i), i));
        applyFilter();
        updateChips();
        final int target = scrollToCurrent ? engine.queueIndex() : sel;
        scrollToCurrent = false;
        if (!shown.isEmpty()) {
            final int t = Math.max(0, Math.min(target < 0 ? 0 : target, shown.size() - 1));
            list.post(new Runnable() {
                @Override public void run() { list.setSelection(t); }
            });
        }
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
        updateInfo();
        updateEmpty();
    }

    private boolean filtering() {
        return search.getText().toString().trim().length() > 0;
    }

    private void updateChips() {
        chipQueue.setText(PlaybackEngine.queueName(engine.liveQueue()) + " \u25BE");
    }

    private void updateInfo() {
        int n = engine.queueSize();
        if (n == 0) {
            tInfo.setText("התור ריק");
            return;
        }
        String base = (engine.queueIndex() + 1) + "/" + Fmt.count(n) + " \u00B7 " + Fmt.duration(engine.queueDurationMs());
        if (filtering()) base = Fmt.count(shown.size()) + " נמצאו \u00B7 " + base;
        tInfo.setText(base);
    }

    private void updateEmpty() {
        boolean empty = shown.isEmpty();
        tEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        tEmpty.setText(all.isEmpty() ? "התור ריק\nנגן שיר או הוסף מרשימה" : "לא נמצאו שירים");
    }

    // ---------------------------------------------------------------- מקשים

    @Override
    public String softCenter() { return grabbed >= 0 ? "שחרר" : "נגן"; }

    @Override
    public boolean capturesTyping() { return search.hasFocus(); }

    @Override
    public boolean onBack() {
        if (grabbed >= 0) {
            releaseGrab();
            return true;
        }
        if (search.getVisibility() == View.VISIBLE) {
            closeSearch();
            return true;
        }
        return false;
    }

    @Override
    public boolean onAction(KeyAction a) {
        if (grabbed >= 0) return handleGrab(a);
        View f = findFocus();
        switch (a) {
            case LEFT:
            case RIGHT:
                return f != null && ChipNav.move(chips, f, a == KeyAction.LEFT);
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
            case FAVORITE:
                if (f == list && focusedSong() != null) {
                    host.actions().toggleFavorite(focusedSong());
                    return true;
                }
                return false;
            case ADD_TO_PLAYLIST:
                if (f == list && focusedSong() != null) {
                    host.actions().addSong(focusedSong());
                    return true;
                }
                return false;
            default:
                return false;
        }
    }

    private Song focusedSong() {
        int pos = list.getSelectedItemPosition();
        if (pos < 0) pos = list.getFirstVisiblePosition();
        return pos >= 0 && pos < shown.size() ? shown.get(pos).song : null;
    }

    // ---------------------------------------------------------------- פעולות על שורה

    private void playAt(int pos) {
        if (pos < 0) pos = list.getFirstVisiblePosition();
        if (pos < 0 || pos >= shown.size()) return;
        Item it = shown.get(pos);
        engine.playIndex(it.qi);
        host.showHint("מנגן \u00B7 " + it.song.displayTitle());
    }

    private void rowMenu(int pos) {
        if (pos < 0) pos = list.getFirstVisiblePosition();
        if (pos < 0 || pos >= shown.size()) return;
        final int at = pos;
        final Item it = shown.get(pos);
        String[] labels = {"נגן מכאן", "הזז בתור", "הסר מהתור", "הוסף לרשימת השמעה", "מועדף: הוסף / הסר"};
        host.showMenu(it.song.displayTitle(), labels, new OverlayMenu.Listener() {
            @Override public void onPick(int index) {
                if (index == 0) {
                    playAt(at);
                } else if (index == 1) {
                    startGrab(at);
                } else if (index == 2) {
                    engine.removeAt(it.qi);
                    host.showHint("הוסר מהתור \u00B7 " + it.song.displayTitle());
                } else if (index == 3) {
                    host.actions().addSong(it.song);
                } else if (index == 4) {
                    host.actions().toggleFavorite(it.song);
                }
            }

            @Override public void onDismiss() {}
        });
    }

    // ---------------------------------------------------------------- הזזה במצב אחיזה

    private void startGrab(int pos) {
        if (pos < 0 || pos >= shown.size()) return;
        if (filtering()) {
            host.showHint("הזזה אפשרית רק בלי חיפוש");
            return;
        }
        if (shown.size() < 2) {
            host.showHint("אין עם מה להחליף מקום");
            return;
        }
        grabbed = pos;
        grabFrom = pos;
        adapter.notifyDataSetChanged();
        host.refreshSoftKeys();
        host.showHint("אחוז \u00B7 \u2191\u2193 להזזה \u00B7 OK לשחרור");
    }

    private boolean handleGrab(KeyAction a) {
        switch (a) {
            case UP:
                moveGrab(-1);
                return true;
            case DOWN:
                moveGrab(1);
                return true;
            case OK:
            case OK_LONG:
                releaseGrab();
                return true;
            case LEFT:
            case RIGHT:
                return true;   // לא מחליפים כרטיסייה בזמן אחיזה
            default:
                return false;
        }
    }

    private void moveGrab(int d) {
        int t = grabbed + d;
        if (t < 0 || t >= all.size()) return;
        Collections.swap(all, grabbed, t);   // בלי סינון shown זהה ל-all
        shown.clear();
        shown.addAll(all);
        grabbed = t;
        adapter.notifyDataSetChanged();
        list.setSelection(t);
    }

    private void releaseGrab() {
        int from = grabFrom;
        int to = grabbed;
        grabbed = -1;
        grabFrom = -1;
        host.refreshSoftKeys();
        if (from != to) engine.moveItem(from, to);   // המנוע מודיע onQueueChanged והרשימה נבנית מחדש
        else adapter.notifyDataSetChanged();
        host.showHint(from != to ? "הסדר נשמר" : "לא הוזז");
    }

    // ---------------------------------------------------------------- צ'יפים

    private void showQueuePicker() {
        final int n = engine.queueCount();
        final boolean canAdd = n < PlaybackEngine.MAX_QUEUES;
        String[] labels = new String[n + (canAdd ? 1 : 0)];
        for (int i = 0; i < n; i++) {
            labels[i] = (i == engine.liveQueue() ? "\u25CF " : "") + PlaybackEngine.queueName(i) + " \u00B7 "
                    + Fmt.count(engine.slotSize(i)) + " שירים \u00B7 " + Fmt.duration(engine.slotDurationMs(i));
        }
        if (canAdd) labels[n] = "+ תור חדש";
        host.showMenu("בחר תור", labels, new OverlayMenu.Listener() {
            @Override public void onPick(int index) {
                if (index < n) {
                    if (index == engine.liveQueue()) return;
                    scrollToCurrent = true;
                    engine.switchQueue(index);
                    host.showHint(PlaybackEngine.queueName(index));
                } else {
                    newQueue();
                }
            }

            @Override public void onDismiss() {}
        });
    }

    private void newQueue() {
        scrollToCurrent = true;
        if (engine.newQueue()) host.showHint(PlaybackEngine.queueName(engine.liveQueue()) + " \u00B7 תור חדש");
        else host.showHint("אפשר עד " + PlaybackEngine.MAX_QUEUES + " תורים");
    }

    private void shuffleNow() {
        if (engine.queueSize() < 2) {
            host.showHint("אין מה לערבב");
            return;
        }
        engine.shuffleQueueNow();
        host.showHint("התור עורבב");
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

    // ---------------------------------------------------------------- תפריט אפשרויות

    @Override
    public String[] extraOptions() {
        ArrayList<String> l = new ArrayList<String>();
        l.add("תור חדש");
        l.add("שמור תור כרשימה");
        l.add("נקה תור");
        if (engine.queueCount() > 1) l.add("סגור " + PlaybackEngine.queueName(engine.liveQueue()));
        l.add(showArt ? "הסתר תמונות ברשימה" : "הצג תמונות ברשימה");
        return l.toArray(new String[l.size()]);
    }

    @Override
    public void onExtraOption(int index) {
        boolean canClose = engine.queueCount() > 1;
        switch (index) {
            case 0:
                newQueue();
                return;
            case 1:
                if (engine.queueSize() == 0) host.showHint("התור ריק");
                else host.actions().newPlaylist(engine.queueSnapshot());
                return;
            case 2:
                if (engine.queueSize() == 0) host.showHint("התור ריק");
                else confirm("לנקות את " + PlaybackEngine.queueName(engine.liveQueue()) + "?", "נקה", new Runnable() {
                    @Override public void run() {
                        engine.clearQueue();
                        host.showHint("התור נוקה");
                    }
                });
                return;
            default:
                break;
        }
        if (canClose && index == 3) {
            final int q = engine.liveQueue();
            confirm("לסגור את " + PlaybackEngine.queueName(q) + "?", "סגור", new Runnable() {
                @Override public void run() {
                    scrollToCurrent = true;
                    engine.closeQueue(q);
                    host.showHint("התור נסגר");
                }
            });
            return;
        }
        showArt = !showArt;
        Prefs.setListShowArt(host, showArt);
        adapter.notifyDataSetChanged();
    }

    /** אישור: \"ביטול\" ראשון (ברירת המחדל), ואז הפעולה. */
    private void confirm(String title, String yes, final Runnable action) {
        host.showMenu(title, new String[]{"ביטול", yes}, new OverlayMenu.Listener() {
            @Override public void onPick(int index) {
                if (index == 1) action.run();
            }

            @Override public void onDismiss() {}
        });
    }

    // ---------------------------------------------------------------- מחזור חיים

    @Override
    public void onShow() {
        if (!loaded) {
            loaded = true;
            reload();
            if (!shown.isEmpty()) list.requestFocus();
            else chipQueue.requestFocus();
        } else {
            if (dirty) reload();
            super.onShow();
        }
        updateChips();
        updateInfo();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        engine.addListener(engineListener);
    }

    /** חובה להסיר מאזין: אחרת הוא מחזיק Activity ישן אחרי recreate(). */
    @Override
    protected void onDetachedFromWindow() {
        engine.removeListener(engineListener);
        super.onDetachedFromWindow();
    }
}