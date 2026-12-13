package com.keyplayer.app.ui;

import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import com.keyplayer.app.data.Library;
import com.keyplayer.app.data.PlaylistInfo;
import com.keyplayer.app.data.Prefs;
import com.keyplayer.app.data.ScanResult;
import com.keyplayer.app.data.Song;
import com.keyplayer.app.data.StatList;
import com.keyplayer.app.data.SystemList;
import com.keyplayer.app.data.TimeFilter;
import com.keyplayer.app.service.PlaybackEngine;
import com.keyplayer.app.ui.widget.IconView;
import com.keyplayer.app.ui.widget.InfoRow;
import com.keyplayer.app.ui.widget.OverlayMenu;
import com.keyplayer.app.ui.widget.TextInputDialog;
import com.keyplayer.app.util.Dp;
import com.keyplayer.app.util.Fmt;
import com.keyplayer.app.util.KeyAction;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * כרטיסיית רשימות השמעה. ארבע רמות:
 *  ROOT:   כל השירים, רשימות המערכת (שלב 8), רשימות המשתמש, "רשימה חדשה", "ייבוא מקובץ M3U" (שלב 9).
 *  LIST:   רשימת מערכת ב-SongListView משלה, עם צ'יפים של מסנן זמן (שלב 8).
 *  PLIST:  רשימת משתמש (שלב 9): שירים לפי הסדר שלה, OK מנגן, OK ארוך = תפריט (הסר / הזז / ...), אפשרויות = שינוי שם / ייצוא / מחיקה.
 *  IMPORT: בורר קבצי M3U/M3U8 שנמצאו באחסון (שלב 9). OK מייבא כרשימה חדשה.
 * Back מכל רמה חוזר לשורש, והפוקוס על השורה שיצאנו ממנה.
 */
public class PlaylistsScreen extends BaseScreen {
    private static final int ROOT = 0, LIST = 1, PLIST = 2, IMPORT = 3;
    private static final int T_ALL = 0, T_SYS = 1, T_USER = 2, T_NEW = 3, T_EXT = 4;   // סוגי שורות בשורש
    private static final int ALL = 0;      // אינדקס רשימה 0 = כל השירים; 1.. = SystemList.values()
    private static final int FAV = 1;      // מועדפים (הרשימה הראשונה של SystemList)

    private static final String[] DESC = {
            null, null,
            "השירים החדשים בספרייה",
            "מה שהאזנת לו לאחרונה",
            "לפי מספר השמעות",
            "שירים שעוד לא הושמעו"};
    private static final String[] EMPTY = {
            "הספרייה ריקה · סרוק דרך אפשרויות",
            "אין מועדפים · לחץ 1 על שיר",
            "אין שירים בתקופה הזו",
            "אין השמעות בתקופה הזו",
            "אין השמעות בתקופה הזו",
            "כל השירים הושמעו בתקופה הזו"};
    /** שם אפשרות המיון הטבעית (קצר, כדי להיכנס בצ'יפ). */
    private static final String[] NATURAL = {null, "הוספה", "חדשים", "אחרונים", "השמעות", null};

    private final MainActivity host;
    private final PlaybackEngine engine;
    private final ListView rootList;
    private final HorizontalScrollView timeScroll;
    private final TextView[] timeChips;
    private final FrameLayout listHost;
    private final SongListView[] views = new SongListView[6];
    private final SongListView plView;
    private final FrameLayout importHost;
    private final ListView importList;
    private final TextView importEmpty;
    private final int[] counts = new int[2];
    private final ArrayList<int[]> rows = new ArrayList<int[]>();
    private final ArrayList<File> importFiles = new ArrayList<File>();

    private List<PlaylistInfo> userLists = new ArrayList<PlaylistInfo>();
    private PlaylistInfo curPl;
    private int level = ROOT;
    private int cur = -1;
    private int rootSel = 0;
    private boolean loaded, dirty;
    private int token;

    private final Library.Listener libListener = new Library.Listener() {
        @Override public void onScanProgress(String phase, int done, int total) {}

        @Override public void onScanFinished(ScanResult r) {
            if (!loaded || r.error != null || !r.changed()) return;
            loadCounts();
            if (level == LIST) load(cur, false);
            else if (level == PLIST) reloadPlaylist(false);
        }
    };

    /**
     * נקרא אחרי שהשמעה נספרה / מועדפים או רשימות השתנו. ברשימת מערכת פתוחה לא מסדרים מחדש מתחת לסמן
     * (חוץ ממועדפים: שם מקש 1 מסיר שיר, והוא צריך להיעלם), ורשימת משתמש פתוחה מתעדכנת מיד (חוץ מבזמן אחיזה).
     */
    private final Library.StatsListener statsListener = new Library.StatsListener() {
        @Override public void onStatsChanged() {
            if (!loaded) return;
            loadCounts();
            boolean visible = isShown();
            if (level == PLIST && visible && !plView.isGrabbing()) reloadPlaylist(false);
            else if (level == LIST && visible && cur == FAV) load(cur, false);
            else if (level != ROOT) dirty = true;
        }
    };

    public PlaylistsScreen(MainActivity host) {
        super(host, Tab.PLAYLISTS);
        this.host = host;
        this.engine = PlaybackEngine.get(host);
        rebuildRows();

        rootList = makeList();
        rootList.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return rows.size(); }

            @Override public Object getItem(int i) { return Integer.valueOf(i); }

            @Override public long getItemId(int i) { return i; }

            @Override public View getView(int i, View convert, ViewGroup parent) {
                InfoRow r = convert instanceof InfoRow ? (InfoRow) convert
                        : new InfoRow(getContext(), IconView.PLAYLIST);
                int[] row = rows.get(i);
                r.bind(rowTitle(row), rowSub(row));
                return r;
            }
        });
        rootList.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> p, View v, int pos, long id) { openRow(pos); }
        });
        rootList.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override public boolean onItemLongClick(AdapterView<?> p, View v, int pos, long id) {
                rootMenu(pos);
                return true;
            }
        });
        addView(rootList, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        timeScroll = new HorizontalScrollView(host);
        timeScroll.setHorizontalScrollBarEnabled(false);
        timeScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout bar = new LinearLayout(host);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setPadding(Dp.px(6), Dp.px(4), Dp.px(6), 0);
        timeChips = new TextView[TimeFilter.count()];
        for (int i = 0; i < timeChips.length; i++) {
            final int idx = i;
            TextView t = new TextView(host);
            t.setText(TimeFilter.LABELS[i]);
            t.setFocusable(true);
            t.setClickable(true);
            t.setTextSize(12);
            t.setGravity(Gravity.CENTER);
            t.setSingleLine(true);
            t.setPadding(Dp.px(10), 0, Dp.px(10), 0);
            t.setBackground(Theme.focusBackground());
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { selectTime(idx); }
            });
            timeChips[i] = t;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, Dp.px(32));
            lp.setMargins(Dp.px(2), Dp.px(2), Dp.px(2), Dp.px(2));
            bar.addView(t, lp);
        }
        timeScroll.addView(bar, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        timeScroll.setVisibility(GONE);
        addView(timeScroll, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        listHost = new FrameLayout(host);
        listHost.setVisibility(GONE);
        addView(listHost, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // שלב 9: רשימת משתמש
        plView = new SongListView(host, "playlist_songs");
        plView.setEmptyText("הרשימה ריקה · לחץ 3 על שיר כדי להוסיף");
        plView.setNaturalOrder("סדר הרשימה");   // לפני setSongs
        plView.setPlaylistHooks(new SongListView.PlaylistHooks() {
            @Override public void onRemove(Song song) {
                if (curPl == null) return;
                Library.get(PlaylistsScreen.this.host).removeFromPlaylist(curPl.id, song.id, new Library.Callback<Boolean>() {
                    @Override public void done(Boolean ok) {
                        PlaylistsScreen.this.host.showHint(ok == null ? "לא ניתן להסיר" : "הוסר מהרשימה");
                    }
                });
            }

            @Override public void onReorder(List<Song> order) {
                if (curPl == null) return;
                ArrayList<Long> ids = new ArrayList<Long>(order.size());
                for (Song s : order) ids.add(Long.valueOf(s.id));
                Library.get(PlaylistsScreen.this.host).setPlaylistOrder(curPl.id, ids);
            }
        });
        plView.setVisibility(GONE);
        listHost.addView(plView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // שלב 9: בורר קבצי M3U
        importHost = new FrameLayout(host);
        importList = makeList();
        importList.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return importFiles.size(); }

            @Override public Object getItem(int i) { return importFiles.get(i); }

            @Override public long getItemId(int i) { return i; }

            @Override public View getView(int i, View convert, ViewGroup parent) {
                InfoRow r = convert instanceof InfoRow ? (InfoRow) convert
                        : new InfoRow(getContext(), IconView.PLAYLIST);
                File f = importFiles.get(i);
                File dir = f.getParentFile();
                r.bind(f.getName(), dir == null ? "" : Fmt.ltr(dir.getAbsolutePath()));
                return r;
            }
        });
        importList.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> p, View v, int pos, long id) { importAt(pos); }
        });
        importHost.addView(importList, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        importEmpty = new TextView(host);
        importEmpty.setTextColor(Theme.dim);
        importEmpty.setTextSize(14);
        importEmpty.setGravity(Gravity.CENTER);
        importEmpty.setPadding(Dp.px(16), 0, Dp.px(16), 0);
        importHost.addView(importEmpty, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        importHost.setVisibility(GONE);
        addView(importHost, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private ListView makeList() {
        ListView l = new ListView(host);
        l.setItemsCanFocus(false);
        l.setSelector(Theme.roundStroke(Theme.focusFill, Theme.accent, 2, 10));
        l.setDrawSelectorOnTop(false);
        l.setCacheColorHint(Color.TRANSPARENT);
        l.setDivider(new ColorDrawable(Theme.night ? 0xFF222222 : 0xFFDDDDDD));
        l.setDividerHeight(1);
        l.setOverScrollMode(View.OVER_SCROLL_NEVER);
        return l;
    }

    // ---------------------------------------------------------------- שורות השורש

    private void rebuildRows() {
        rows.clear();
        rows.add(new int[]{T_ALL, 0});
        for (int i = 0; i < SystemList.values().length; i++) rows.add(new int[]{T_SYS, i});
        for (int i = 0; i < userLists.size(); i++) rows.add(new int[]{T_USER, i});
        rows.add(new int[]{T_NEW, 0});
        rows.add(new int[]{T_EXT, 0});
    }

    /** האינדקס של שורת מערכת (ALL = 0, מערכת = 1..). */
    private static int sysIndex(int[] row) { return row[0] == T_ALL ? ALL : row[1] + 1; }

    private static SystemList kindOf(int idx) { return idx <= ALL ? null : SystemList.values()[idx - 1]; }

    private static String sysTitle(int idx) {
        return idx == ALL ? "כל השירים" : kindOf(idx).title;
    }

    private String rowTitle(int[] row) {
        switch (row[0]) {
            case T_USER: return userLists.get(row[1]).name;
            case T_NEW: return "+ רשימה חדשה";
            case T_EXT: return "ייבוא מקובץ M3U";
            default: return sysTitle(sysIndex(row));
        }
    }

    private String rowSub(int[] row) {
        switch (row[0]) {
            case T_USER: {
                PlaylistInfo p = userLists.get(row[1]);
                if (p.songCount == 0) return "רשימה ריקה";
                return (p.songCount == 1 ? "שיר אחד" : Fmt.count(p.songCount) + " שירים")
                        + " \u00B7 " + Fmt.duration(p.duration);
            }
            case T_NEW: return "צור רשימה ריקה, או הוסף שיר עם מקש 3";
            case T_EXT: return "קבצי M3U / M3U8 מהאחסון";
            default: {
                int idx = sysIndex(row);
                if (idx == ALL || idx == FAV) {
                    int n = counts[idx == ALL ? 0 : 1];
                    return n == 1 ? "שיר אחד" : Fmt.count(n) + " שירים";
                }
                return DESC[idx];
            }
        }
    }

    private void loadCounts() {
        Library.get(host).loadSystemCounts(new Library.Callback<int[]>() {
            @Override public void done(int[] c) {
                counts[0] = c[0];
                counts[1] = c[1];
                ((BaseAdapter) rootList.getAdapter()).notifyDataSetChanged();
            }
        });
        Library.get(host).loadPlaylists(new Library.Callback<List<PlaylistInfo>>() {
            @Override public void done(List<PlaylistInfo> list) {
                if (list == null) return;
                userLists = list;
                rebuildRows();
                ((BaseAdapter) rootList.getAdapter()).notifyDataSetChanged();
                // הרשימה הפתוחה נמחקה או שונה: מעדכנים את השם
                if (level == PLIST && curPl != null) {
                    PlaylistInfo now = findPlaylist(curPl.id);
                    if (now == null) {
                        exitToRoot();
                    } else if (!now.name.equals(curPl.name)) {
                        curPl = now;
                        PlaylistsScreen.this.host.refreshTitle(PlaylistsScreen.this);
                    }
                }
            }
        });
    }

    private PlaylistInfo findPlaylist(long id) {
        for (PlaylistInfo p : userLists) if (p.id == id) return p;
        return null;
    }

    /** תפריט ⋯ לשורה בשורש: פעולות על כל הרשימה. לרשימת משתמש גם שינוי שם, ייצוא ומחיקה. */
    private void rootMenu(int pos) {
        if (pos < 0 || pos >= rows.size()) return;
        final int[] row = rows.get(pos);
        if (row[0] == T_NEW || row[0] == T_EXT) return;
        final boolean user = row[0] == T_USER;
        final PlaylistInfo pl = user ? userLists.get(row[1]) : null;
        final String name = user ? pl.name : sysTitle(sysIndex(row));
        String[] labels = user
                ? new String[]{"נגן", "ערבב ונגן", "נגן אחרי הנוכחי", "הוסף לסוף התור", "שנה שם", "ייצוא ל-M3U", "מחק רשימה"}
                : new String[]{"נגן", "ערבב ונגן", "נגן אחרי הנוכחי", "הוסף לסוף התור"};
        host.showMenu(name, labels, new OverlayMenu.Listener() {
            @Override public void onPick(final int mode) {
                if (user && mode == 4) {
                    renamePlaylist(pl);
                    return;
                }
                if (user && mode == 5) {
                    exportPlaylist(pl);
                    return;
                }
                if (user && mode == 6) {
                    confirmDelete(pl);
                    return;
                }
                Library.Callback<List<Song>> cb = new Library.Callback<List<Song>>() {
                    @Override public void done(List<Song> s) { run(s, mode, name); }
                };
                if (user) Library.get(host).loadPlaylistSongs(pl.id, cb);
                else fetch(sysIndex(row), cb);
            }

            @Override public void onDismiss() {}
        });
    }

    private void fetch(int idx, final Library.Callback<List<Song>> cb) {
        if (idx == ALL) {
            Library.get(host).loadAllSongs(cb);
            return;
        }
        SystemList k = kindOf(idx);
        Library.get(host).loadSystemList(k, k.usesTime ? Prefs.timeFilter(host, k.key()) : 0,
                new Library.Callback<StatList>() {
                    @Override public void done(StatList r) { cb.done(r.songs); }
                });
    }

    private void run(List<Song> s, int mode, String name) {
        if (s == null || s.isEmpty()) {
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

    // ---------------------------------------------------------------- ניהול רשימת משתמש

    private void renamePlaylist(final PlaylistInfo p) {
        host.showInput("שנה שם", p.name, new TextInputDialog.Listener() {
            @Override public void onText(String text) {
                Library.get(host).renamePlaylist(p.id, text, new Library.Callback<Integer>() {
                    @Override public void done(Integer r) {
                        int v = r == null ? 0 : r.intValue();
                        host.showHint(v == 1 ? "השם שונה" : v == -2 ? "כבר קיימת רשימה בשם הזה" : "לא ניתן לשנות שם");
                    }
                });
            }

            @Override public void onDismiss() {}
        });
    }

    private void exportPlaylist(PlaylistInfo p) {
        Library.get(host).exportPlaylist(p.id, new Library.Callback<String>() {
            @Override public void done(String path) {
                host.showHint(path != null ? "יוצאה ל-" + Fmt.ltr(path) : "הייצוא נכשל · בדוק הרשאת כתיבה לאחסון");
            }
        });
    }

    /** מחיקה דורשת אישור. "ביטול" ראשון כדי ש-OK בטעות לא ימחק. */
    private void confirmDelete(final PlaylistInfo p) {
        host.showMenu("למחוק את \"" + p.name + "\"?", new String[]{"ביטול", "מחק"}, new OverlayMenu.Listener() {
            @Override public void onPick(int index) {
                if (index != 1) return;
                Library.get(host).deletePlaylist(p.id, new Library.Callback<Boolean>() {
                    @Override public void done(Boolean ok) {
                        host.showHint(ok == null ? "לא ניתן למחוק" : "הרשימה נמחקה");
                    }
                });
            }

            @Override public void onDismiss() {}
        });
    }

    // ---------------------------------------------------------------- פתיחת שורות

    private void openRow(int pos) {
        if (pos < 0 || pos >= rows.size()) return;
        rootSel = pos;
        int[] row = rows.get(pos);
        switch (row[0]) {
            case T_USER:
                openPlaylist(userLists.get(row[1]));
                break;
            case T_NEW:
                host.actions().newPlaylist(null);
                break;
            case T_EXT:
                openImport();
                break;
            default:
                openList(sysIndex(row));
                break;
        }
    }

    // ---------------------------------------------------------------- רשימת מערכת פתוחה

    private SongListView view(int idx) {
        if (views[idx] == null) {
            SystemList k = kindOf(idx);
            SongListView v = new SongListView(host, idx == ALL ? "all_songs" : k.key());
            v.setEmptyText(EMPTY[idx]);
            if (NATURAL[idx] != null) v.setNaturalOrder(NATURAL[idx]);   // לפני setSongs
            v.setVisibility(GONE);
            listHost.addView(v, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            views[idx] = v;
        }
        return views[idx];
    }

    private void hideListViews() {
        for (int i = 0; i < views.length; i++) {
            if (views[i] != null) views[i].setVisibility(GONE);
        }
        plView.setVisibility(GONE);
    }

    private void openList(int idx) {
        if (idx < 0 || idx > SystemList.values().length) return;
        cur = idx;
        curPl = null;
        hideListViews();
        view(idx).setVisibility(VISIBLE);
        SystemList k = kindOf(idx);
        timeScroll.setVisibility(k != null && k.usesTime ? VISIBLE : GONE);
        updateTimeChips();
        setLevel(LIST);
        load(idx, true);
    }

    private void load(final int idx, final boolean focus) {
        final int t = ++token;
        final SongListView v = view(idx);
        if (idx == ALL) {
            Library.get(host).loadAllSongs(new Library.Callback<List<Song>>() {
                @Override public void done(List<Song> list) {
                    if (t != token || cur != idx) return;
                    v.setSongs(list);
                    if (focus) v.focusDefault();
                }
            });
            return;
        }
        final SystemList k = kindOf(idx);
        Library.get(host).loadSystemList(k, k.usesTime ? Prefs.timeFilter(host, k.key()) : 0,
                new Library.Callback<StatList>() {
                    @Override public void done(StatList r) {
                        if (t != token || cur != idx) return;
                        v.setSongs(r.songs);
                        v.setExtras(extras(k, r.extra));
                        if (focus) v.focusDefault();
                    }
                });
    }

    private static HashMap<Long, String> extras(SystemList k, HashMap<Long, Long> raw) {
        HashMap<Long, String> out = new HashMap<Long, String>();
        if (raw.isEmpty()) return out;
        SimpleDateFormat df = new SimpleDateFormat("dd/MM/yy", Locale.US);
        long now = System.currentTimeMillis();
        for (Map.Entry<Long, Long> e : raw.entrySet()) {
            long v = e.getValue().longValue();
            String s;
            switch (k) {
                case MOST:
                    s = v == 1 ? "השמעה אחת" : Fmt.count(v) + " השמעות";
                    break;
                case RECENT:
                    s = ago(now - v);
                    break;
                case ADDED:
                    s = df.format(new Date(v));
                    break;
                default:
                    s = null;
                    break;
            }
            if (s != null) out.put(e.getKey(), s);
        }
        return out;
    }

    /** "לפני 5 דק'", "לפני 3 שע'", "לפני 12 ימים". */
    private static String ago(long ms) {
        long min = Math.max(0, ms) / 60000;
        if (min < 1) return "עכשיו";
        if (min < 60) return "לפני " + min + " דק'";
        long h = min / 60;
        if (h < 24) return "לפני " + h + " שע'";
        long d = h / 24;
        return d == 1 ? "אתמול" : "לפני " + d + " ימים";
    }

    // ---------------------------------------------------------------- רשימת משתמש פתוחה (שלב 9)

    private void openPlaylist(PlaylistInfo p) {
        curPl = p;
        cur = -1;
        hideListViews();
        plView.setVisibility(VISIBLE);
        timeScroll.setVisibility(GONE);
        setLevel(PLIST);
        reloadPlaylist(true);
    }

    private void reloadPlaylist(final boolean focus) {
        if (curPl == null) return;
        final int t = ++token;
        Library.get(host).loadPlaylistSongs(curPl.id, new Library.Callback<List<Song>>() {
            @Override public void done(List<Song> list) {
                if (t != token || level != PLIST || list == null) return;
                plView.setSongs(list);
                if (focus) plView.focusDefault();
            }
        });
    }

    // ---------------------------------------------------------------- ייבוא M3U (שלב 9)

    private void openImport() {
        importFiles.clear();
        ((BaseAdapter) importList.getAdapter()).notifyDataSetChanged();
        importEmpty.setText("מחפש קבצי M3U…");
        importEmpty.setVisibility(VISIBLE);
        setLevel(IMPORT);
        importList.requestFocus();
        final int t = ++token;
        Library.get(host).findPlaylistFiles(new Library.Callback<List<File>>() {
            @Override public void done(List<File> files) {
                if (t != token || level != IMPORT) return;
                importFiles.clear();
                if (files != null) importFiles.addAll(files);
                ((BaseAdapter) importList.getAdapter()).notifyDataSetChanged();
                if (importFiles.isEmpty()) {
                    importEmpty.setText("לא נמצאו קבצי M3U\nשים קובץ בתיקיית Playlists באחסון");
                } else {
                    importEmpty.setVisibility(GONE);
                    importList.requestFocus();
                    importList.setSelection(0);
                }
            }
        });
    }

    private void importAt(int pos) {
        if (pos < 0 || pos >= importFiles.size()) return;
        host.showHint("מייבא…");
        Library.get(host).importPlaylist(importFiles.get(pos), new Library.Callback<Library.ImportResult>() {
            @Override public void done(Library.ImportResult r) {
                if (r != null && r.ok) {
                    host.showHint("יובאה \"" + r.name + "\" · " + Fmt.count(r.added) + " שירים"
                            + (r.missing > 0 ? " · " + Fmt.count(r.missing) + " לא נמצאו בספרייה" : ""));
                    if (level == IMPORT) exitToRoot();
                } else {
                    host.showHint(r == null ? "הייבוא נכשל" : "אף שיר מהקובץ לא נמצא בספרייה");
                }
            }
        });
    }

    // ---------------------------------------------------------------- מסנן זמן

    private void selectTime(int i) {
        SystemList k = kindOf(cur);
        if (k == null || !k.usesTime) return;
        if (i == Prefs.timeFilter(host, k.key())) return;
        Prefs.setTimeFilter(host, k.key(), i);
        updateTimeChips();
        load(cur, false);
    }

    private void updateTimeChips() {
        SystemList k = kindOf(cur);
        int sel = k != null && k.usesTime ? Prefs.timeFilter(host, k.key()) : 0;
        if (sel < 0 || sel >= timeChips.length) sel = 0;
        for (int i = 0; i < timeChips.length; i++) {
            boolean on = i == sel;
            timeChips[i].setTextColor(on ? Theme.accent : Theme.text);
            timeChips[i].setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
    }

    private boolean isTimeChip(View v) {
        for (TextView t : timeChips) if (t == v) return true;
        return false;
    }

    // ---------------------------------------------------------------- ניווט בין רמות

    private void setLevel(int l) {
        level = l;
        rootList.setVisibility(l == ROOT ? VISIBLE : GONE);
        listHost.setVisibility(l == LIST || l == PLIST ? VISIBLE : GONE);
        importHost.setVisibility(l == IMPORT ? VISIBLE : GONE);
        if (l != LIST) timeScroll.setVisibility(GONE);
        host.refreshTitle(this);
        host.refreshSoftKeys();
    }

    /** חזרה לשורש, עם הפוקוס על השורה שיצאנו ממנה. */
    private void exitToRoot() {
        final int was = Math.min(rootSel, Math.max(0, rows.size() - 1));
        cur = -1;
        curPl = null;
        token++;
        setLevel(ROOT);
        rootList.post(new Runnable() {
            @Override public void run() { rootList.setSelection(was); }
        });
        rootList.requestFocus();
    }

    private SongListView activeView() {
        if (level == PLIST) return plView;
        if (level == LIST && cur >= 0) return view(cur);
        return null;
    }

    // ---------------------------------------------------------------- חוזה BaseScreen

    @Override
    public String title() {
        switch (level) {
            case LIST: return cur >= 0 ? sysTitle(cur) : "רשימות השמעה";
            case PLIST: return curPl != null ? curPl.name : "רשימות השמעה";
            case IMPORT: return "ייבוא רשימות";
            default: return "רשימות השמעה";
        }
    }

    @Override
    public String softCenter() {
        return level == ROOT ? "פתח" : level == IMPORT ? "ייבא" : "נגן";
    }

    @Override
    public boolean capturesTyping() {
        SongListView v = activeView();
        return v != null && v.capturesTyping();
    }

    @Override
    public String[] extraOptions() {
        if (level == LIST && cur >= 0) return new String[]{view(cur).artLabel()};
        if (level == PLIST) return new String[]{plView.artLabel(), "שנה שם", "ייצוא ל-M3U", "מחק רשימה"};
        return null;
    }

    @Override
    public void onExtraOption(int index) {
        if (level == LIST && cur >= 0) {
            view(cur).toggleArt();
        } else if (level == PLIST && curPl != null) {
            switch (index) {
                case 0: plView.toggleArt(); break;
                case 1: renamePlaylist(curPl); break;
                case 2: exportPlaylist(curPl); break;
                default: confirmDelete(curPl); break;
            }
        }
    }

    @Override
    public boolean onAction(KeyAction a) {
        if (level == LIST) {
            View f = findFocus();
            if (f != null && isTimeChip(f)) {
                switch (a) {
                    case LEFT:
                    case RIGHT:
                        return ChipNav.move(timeChips, f, a == KeyAction.LEFT);
                    case OK:
                        f.performClick();
                        return true;
                    case OK_LONG:
                        return true;
                    default:
                        return false;
                }
            }
            return view(cur).handleAction(a);
        }
        if (level == PLIST) return plView.handleAction(a);
        if (level == IMPORT) {
            if (a == KeyAction.OK) {
                int p = importList.getSelectedItemPosition();
                if (p < 0) p = importList.getFirstVisiblePosition();
                importAt(p);
                return true;
            }
            return a == KeyAction.OK_LONG;
        }
        switch (a) {
            case OK: {
                int p = rootList.getSelectedItemPosition();
                if (p < 0) p = rootList.getFirstVisiblePosition();
                openRow(p);
                return true;
            }
            case OK_LONG: {
                int p = rootList.getSelectedItemPosition();
                if (p < 0) p = rootList.getFirstVisiblePosition();
                rootMenu(p);
                return true;
            }
            default:
                return false;
        }
    }

    @Override
    public boolean onBack() {
        if (level == ROOT) return false;
        SongListView v = activeView();
        if (v != null && v.onBack()) return true;
        exitToRoot();
        return true;
    }

    @Override
    public void onShow() {
        if (!loaded) {
            loaded = true;
            loadCounts();
            rootList.requestFocus();
        } else {
            if (dirty) {
                dirty = false;
                loadCounts();
                if (level == LIST && cur >= 0) load(cur, false);
                else if (level == PLIST) reloadPlaylist(false);
            }
            super.onShow();
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Library.get(host).addListener(libListener);
        Library.get(host).addStatsListener(statsListener);
    }

    @Override
    protected void onDetachedFromWindow() {
        Library.get(host).removeListener(libListener);
        Library.get(host).removeStatsListener(statsListener);
        super.onDetachedFromWindow();
    }
}