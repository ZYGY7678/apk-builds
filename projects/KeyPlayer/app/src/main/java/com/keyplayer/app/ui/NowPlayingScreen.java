package com.keyplayer.app.ui;

import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.keyplayer.app.data.Library;
import com.keyplayer.app.data.Prefs;
import com.keyplayer.app.data.Song;
import com.keyplayer.app.service.PlaybackEngine;
import com.keyplayer.app.ui.widget.KeyCell;
import com.keyplayer.app.ui.widget.KeyIcons;
import com.keyplayer.app.ui.widget.ProgressBarView;
import com.keyplayer.app.util.AlbumArt;
import com.keyplayer.app.util.Dp;
import com.keyplayer.app.util.Fmt;
import com.keyplayer.app.util.KeyAction;

import java.util.ArrayList;
import java.util.List;

/**
 * שלב 4: מסך "מנגן עכשיו". מחליף את PlayerTestScreen.
 *
 * מלמעלה למטה: פרטי השיר (שם, אמן, אלבום, מקום בתור; תמונת אלבום רק אם הופעלה), סרגל התקדמות עם זמנים,
 * חיווי עוצמה, ערבוב וחזרה, ורשת המקשים (1-9, *, 0, #) עם סמל ושם פעולה לכל מקש.
 *
 * מקשים: כל המקשים פועלים כרגיל דרך KeyDispatcher (המסך לא צורך מקשי ספרות), והמסך רק מהבהב את התא
 * של המקש שנלחץ. כל רכיב ניתן לפוקוס, ו-OK על תא מפעיל את אותה פעולה.
 * ←→: על סרגל ההתקדמות = אחורה/קדימה (צעד ההרצה), בשורות הצ'יפים והרשת = בין תאים,
 * ובקצה השורה עוברים כרטיסייה. ↑↓ עוברים בין הרכיבים (מערכת הפוקוס).
 *
 * עד שלב 5 (רשימת שירים) אין מאיפה להתחיל ניגון, ולכן כשהתור ריק מוצגות שורות "נגן את כל השירים".
 */
public class NowPlayingScreen extends BaseScreen {
    private static final String[] REPEAT_NAMES = {"כבויה", "הכל", "שיר אחד"};
    private static final int ART_DP = 76;

    private final MainActivity host;
    private final PlaybackEngine engine;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private ScrollView scroll;
    private ImageView art;
    private TextView vTitle, vArtist, vAlbum, vQueue;
    private TextView tElapsed, tTotal, vVolume;
    private ProgressBarView progress, volBar;
    private TextView chipShuffle, chipRepeat;
    private LinearLayout emptyBox;
    private KeyCell[] cells;
    private KeyCell playCell;
    private final ArrayList<View[]> navRows = new ArrayList<View[]>();

    private boolean focusInit;
    private boolean attached;
    private long artSongId = -1;

    private final PlaybackEngine.Listener listener = new PlaybackEngine.Listener() {
        @Override public void onSongChanged(Song s) { refreshAll(); }

        @Override public void onStateChanged(boolean playing) { refreshAll(); }

        @Override public void onQueueChanged() { refreshAll(); }

        @Override public void onModeChanged() { refreshChips(); }
    };

    /** המיקום לא מגיע כאירוע מהמנוע, לכן סוקרים אותו. */
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (isShown()) refreshTick();
            handler.postDelayed(this, 500);
        }
    };

    private final Runnable soon = new Runnable() {
        @Override public void run() { refreshTick(); }
    };

    public NowPlayingScreen(MainActivity host) {
        super(host, Tab.NOW_PLAYING);
        this.host = host;
        this.engine = PlaybackEngine.get(host);

        scroll = new ScrollView(host);
        scroll.setFocusable(false);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);

        LinearLayout col = new LinearLayout(host);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(Dp.px(8), Dp.px(4), Dp.px(8), Dp.px(6));

        buildInfo(col);
        buildEmptyBox(col);
        buildProgress(col);
        buildVolume(col);
        buildChips(col);
        buildGrid(col);

        scroll.addView(col, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        refreshAll();
    }

    // ---------------------------------------------------------------- בנייה

    private TextView text(LinearLayout parent, int color, float sp, boolean bold) {
        TextView t = new TextView(getContext());
        t.setTextColor(color);
        t.setTextSize(sp);
        t.setPadding(Dp.px(4), Dp.px(1), Dp.px(4), Dp.px(1));
        t.setGravity(Gravity.START);
        if (bold) t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        parent.addView(t, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return t;
    }

    private void buildInfo(LinearLayout col) {
        LinearLayout info = new LinearLayout(getContext());
        info.setOrientation(LinearLayout.HORIZONTAL);
        info.setGravity(Gravity.CENTER_VERTICAL);

        art = new ImageView(getContext());
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        art.setBackground(Theme.round(Theme.surface, 12));
        art.setVisibility(View.GONE);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(Dp.px(ART_DP), Dp.px(ART_DP));
        alp.setMarginEnd(Dp.px(8));
        info.addView(art, alp);

        LinearLayout texts = new LinearLayout(getContext());
        texts.setOrientation(LinearLayout.VERTICAL);
        vTitle = text(texts, Theme.text, 17, true);
        vTitle.setMaxLines(2);
        vTitle.setEllipsize(TextUtils.TruncateAt.END);
        vArtist = text(texts, Theme.accent, 13, false);
        vArtist.setSingleLine(true);
        vArtist.setEllipsize(TextUtils.TruncateAt.END);
        vAlbum = text(texts, Theme.dim, 12, false);
        vAlbum.setSingleLine(true);
        vAlbum.setEllipsize(TextUtils.TruncateAt.END);
        vQueue = text(texts, Theme.dim, 11, false);
        vQueue.setSingleLine(true);
        info.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        col.addView(info, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    /** שורות הפעלה לתור ריק (זמני עד שלב 5, שבו מתחילים ניגון מרשימת השירים). */
    private void buildEmptyBox(LinearLayout col) {
        emptyBox = new LinearLayout(getContext());
        emptyBox.setOrientation(LinearLayout.VERTICAL);
        emptyBox.addView(actionRow("נגן את כל השירים", false), rowParams());
        emptyBox.addView(actionRow("ערבב ונגן את כל השירים", true), rowParams());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Dp.px(6);
        col.addView(emptyBox, lp);
    }

    private TextView actionRow(String label, final boolean shuffled) {
        TextView r = new TextView(getContext());
        r.setText(label);
        Theme.styleRow(r);
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startAll(shuffled); }
        });
        return r;
    }

    private LinearLayout.LayoutParams rowParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(Dp.px(2), Dp.px(2), Dp.px(2), Dp.px(2));
        return lp;
    }

    private void buildProgress(LinearLayout col) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);   // זמן זורם משמאל לימין, כמו מקשים 7 ו-9

        tElapsed = timeLabel();
        tTotal = timeLabel();
        progress = new ProgressBarView(getContext(), true, 4);
        progress.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean hasFocus) {
                if (hasFocus) scrollToTop();
            }
        });

        row.addView(tElapsed, new LinearLayout.LayoutParams(Dp.px(44), ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(progress, new LinearLayout.LayoutParams(0, Dp.px(30), 1f));
        row.addView(tTotal, new LinearLayout.LayoutParams(Dp.px(44), ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Dp.px(6);
        col.addView(row, lp);
        navRows.add(new View[]{progress});
    }

    private TextView timeLabel() {
        TextView t = new TextView(getContext());
        t.setTextColor(Theme.dim);
        t.setTextSize(11);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        return t;
    }

    private void buildVolume(LinearLayout col) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        row.setPadding(Dp.px(10), 0, Dp.px(10), 0);

        volBar = new ProgressBarView(getContext(), false, 4);
        vVolume = new TextView(getContext());
        vVolume.setTextColor(Theme.dim);
        vVolume.setTextSize(11);
        vVolume.setGravity(Gravity.CENTER);
        vVolume.setSingleLine(true);
        vVolume.setTextDirection(View.TEXT_DIRECTION_RTL);

        row.addView(volBar, new LinearLayout.LayoutParams(0, Dp.px(14), 1f));
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tl.setMarginStart(Dp.px(8));
        row.addView(vVolume, tl);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Dp.px(22));
        col.addView(row, lp);
    }

    private void buildChips(LinearLayout col) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);

        chipShuffle = chip(new View.OnClickListener() {
            @Override public void onClick(View v) { engine.toggleShuffle(); }
        });
        chipRepeat = chip(new View.OnClickListener() {
            @Override public void onClick(View v) { engine.cycleRepeat(); }
        });
        row.addView(chipShuffle, chipParams());
        row.addView(chipRepeat, chipParams());

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Dp.px(2);
        col.addView(row, lp);
        navRows.add(new View[]{chipShuffle, chipRepeat});
    }

    private TextView chip(View.OnClickListener l) {
        TextView t = new TextView(getContext());
        t.setFocusable(true);
        t.setClickable(true);
        t.setTextSize(12);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setPadding(Dp.px(6), 0, Dp.px(6), 0);
        t.setBackground(Theme.focusBackground());
        t.setOnClickListener(l);
        return t;
    }

    private LinearLayout.LayoutParams chipParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Dp.px(32), 1f);
        lp.setMargins(Dp.px(2), Dp.px(2), Dp.px(2), Dp.px(2));
        return lp;
    }

    /** רשת המקשים. תמיד מצוירת כמו מקשי המכשיר (LTR פיזי): 1 2 3 / 4 5 6 / 7 8 9 / * 0 #. */
    private void buildGrid(LinearLayout col) {
        KeyAction[] order = {
                KeyAction.FAVORITE, KeyAction.VOLUME_UP, KeyAction.ADD_TO_PLAYLIST,
                KeyAction.PREVIOUS, KeyAction.PLAY_PAUSE, KeyAction.NEXT,
                KeyAction.SEEK_BACK, KeyAction.VOLUME_DOWN, KeyAction.SEEK_FORWARD,
                KeyAction.SELECT_TOGGLE, KeyAction.SEARCH, KeyAction.GO_NOW_PLAYING};
        int[] icons = {
                KeyIcons.STAR, KeyIcons.VOL_UP, KeyIcons.ADD_LIST,
                KeyIcons.PREV, KeyIcons.PLAY, KeyIcons.NEXT,
                KeyIcons.REWIND, KeyIcons.VOL_DOWN, KeyIcons.FORWARD,
                KeyIcons.SELECT, KeyIcons.SEARCH, KeyIcons.PLAYER};
        String[] labels = {
                "מועדף", "עוצמה +", "לרשימה",
                "קודם", "נגן", "הבא",
                "אחורה", "עוצמה -", "קדימה",
                "סימון", "חיפוש", "מסך הנגן"};

        cells = new KeyCell[order.length];
        LinearLayout grid = new LinearLayout(getContext());
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);

        for (int r = 0; r < 4; r++) {
            LinearLayout line = new LinearLayout(getContext());
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            View[] rowViews = new View[3];
            for (int c = 0; c < 3; c++) {
                int i = r * 3 + c;
                final KeyCell cell = new KeyCell(getContext(), order[i], icons[i], labels[i]);
                cell.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { onCellClick(cell); }
                });
                cells[i] = cell;
                rowViews[c] = cell;
                if (order[i] == KeyAction.PLAY_PAUSE) playCell = cell;
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Dp.px(44), 1f);
                lp.setMargins(Dp.px(2), Dp.px(2), Dp.px(2), Dp.px(2));
                line.addView(cell, lp);
            }
            grid.addView(line, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            navRows.add(rowViews);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Dp.px(4);
        col.addView(grid, lp);
    }

    // ---------------------------------------------------------------- פעולות

    private void onCellClick(KeyCell cell) {
        cell.flash();
        host.runKeyAction(cell.action());
        refreshSoon();
    }

    private void startAll(final boolean shuffled) {
        host.showHint("טוען שירים…");
        Library.get(host).loadAllSongs(new Library.Callback<List<Song>>() {
            @Override public void done(List<Song> songs) {
                if (songs.isEmpty()) {
                    host.showHint("הספרייה ריקה · סרוק דרך אפשרויות");
                    return;
                }
                if (shuffled) engine.playShuffled(songs);
                else engine.playSongs(songs, 0);
            }
        });
    }

    private KeyCell cellFor(KeyAction a) {
        for (KeyCell c : cells) {
            if (c.action() == a) return c;
        }
        return null;
    }

    private void refreshSoon() {
        handler.removeCallbacks(soon);
        handler.postDelayed(soon, 120);
    }

    private void scrollToTop() {
        scroll.post(new Runnable() {
            @Override public void run() { scroll.smoothScrollTo(0, 0); }
        });
    }

    // ---------------------------------------------------------------- מקשים

    @Override
    public boolean onAction(KeyAction a) {
        switch (a) {
            case LEFT:
                return horizontal(true);
            case RIGHT:
                return horizontal(false);
            case UP:
            case DOWN:
            case BACK:
            case OPTIONS:
                return false;
            case OK:
            case OK_LONG:
                return super.onAction(a);
            default:
                // מקש ספרה: רק מסמנים את התא. הפעולה עצמה מבוצעת בטיפול הגלובלי (MainActivity).
                KeyCell c = cellFor(a);
                if (c != null) {
                    c.flash();
                    refreshSoon();
                }
                return false;
        }
    }

    /** ←→: סרגל התקדמות = הרצה, שורות צ'יפים ורשת = בין תאים, בקצה השורה עוברים כרטיסייה. */
    private boolean horizontal(boolean left) {
        View f = findFocus();
        if (f == null) return false;
        if (f == progress) {
            if (engine.queueSize() > 0) {
                if (left) engine.seekBackStep();
                else engine.seekForwardStep();
                refreshSoon();
            }
            return true;
        }
        for (View[] row : navRows) {
            View[] ordered = byLeft(row);
            for (int i = 0; i < ordered.length; i++) {
                if (ordered[i] != f) continue;
                int target = left ? i - 1 : i + 1;
                if (target < 0 || target >= ordered.length) return false;
                ordered[target].requestFocus();
                return true;
            }
        }
        return false;
    }

    private static View[] byLeft(View[] row) {
        View[] out = row.clone();
        for (int i = 1; i < out.length; i++) {
            View v = out[i];
            int j = i - 1;
            while (j >= 0 && out[j].getLeft() > v.getLeft()) {
                out[j + 1] = out[j];
                j--;
            }
            out[j + 1] = v;
        }
        return out;
    }

    // ---------------------------------------------------------------- תפריט אפשרויות

    @Override
    public String[] extraOptions() {
        return new String[]{
                "נגן את כל השירים",
                Prefs.showAlbumArt(host) ? "הסתר תמונת אלבום" : "הצג תמונת אלבום"
        };
    }

    @Override
    public void onExtraOption(int index) {
        if (index == 0) {
            startAll(false);
        } else {
            Prefs.setShowAlbumArt(host, !Prefs.showAlbumArt(host));
            artSongId = -1;
            applyArt();
        }
    }

    // ---------------------------------------------------------------- תצוגה

    private void refreshAll() {
        Song s = engine.current();
        if (s == null) {
            vTitle.setText("אין שיר בתור");
            vArtist.setText("בחר \"נגן את כל השירים\"");
            setLine(vAlbum, "");
            setLine(vQueue, "");
        } else {
            vTitle.setText(s.displayTitle());
            vArtist.setText(s.displayArtist());
            setLine(vAlbum, s.displayAlbum() + (s.year > 0 ? " · " + s.year : ""));
            setLine(vQueue, "שיר " + (engine.queueIndex() + 1) + " מתוך " + engine.queueSize()
                    + " · " + Fmt.duration(engine.queueDurationMs()));
        }

        boolean showEmpty = engine.queueSize() == 0;
        boolean hadFocus = emptyBox.hasFocus();
        emptyBox.setVisibility(showEmpty ? View.VISIBLE : View.GONE);
        if (hadFocus && !showEmpty) playCell.requestFocus();

        boolean playing = engine.isPlaying();
        playCell.set(playing ? KeyIcons.PAUSE : KeyIcons.PLAY, playing ? "עצור" : "נגן");

        refreshChips();
        refreshTick();
        applyArt();
    }

    private void setLine(TextView v, String s) {
        v.setText(s);
        v.setVisibility(s.length() == 0 ? View.GONE : View.VISIBLE);
    }

    private void refreshChips() {
        boolean sh = engine.isShuffle();
        chipShuffle.setText("ערבוב: " + (sh ? "פעיל" : "כבוי"));
        chipShuffle.setTextColor(sh ? Theme.accent : Theme.text);
        int rp = engine.repeatMode();
        chipRepeat.setText("חזרה: " + REPEAT_NAMES[rp]);
        chipRepeat.setTextColor(rp != PlaybackEngine.REPEAT_OFF ? Theme.accent : Theme.text);
    }

    /** מה שמשתנה כל הזמן: מיקום, משך ועוצמה. */
    private void refreshTick() {
        int pos = engine.position();
        int dur = engine.duration();
        progress.setRatio(dur > 0 ? (float) pos / dur : 0f);
        setIfChanged(tElapsed, Fmt.duration(pos));
        setIfChanged(tTotal, Fmt.duration(dur));

        int v = engine.volumeIndex();
        int max = engine.volumeMax();
        volBar.setRatio(max > 0 ? (float) v / max : 0f);
        setIfChanged(vVolume, "עוצמה " + v + "/" + max);
    }

    private void setIfChanged(TextView t, String s) {
        if (!s.contentEquals(t.getText())) t.setText(s);
    }

    // ---------------------------------------------------------------- תמונת אלבום (אופציונלית)

    private void applyArt() {
        boolean on = Prefs.showAlbumArt(host);
        art.setVisibility(on ? View.VISIBLE : View.GONE);
        Song s = engine.current();
        if (!on || s == null) {
            artSongId = -1;
            art.setImageBitmap(null);
            return;
        }
        if (s.id == artSongId) return;
        artSongId = s.id;
        art.setImageBitmap(null);
        AlbumArt.load(host, s, Dp.px(ART_DP), new AlbumArt.Callback() {
            @Override public void done(long songId, Bitmap bitmap) { onArt(songId, bitmap); }
        });
    }

    private void onArt(long songId, Bitmap bitmap) {
        if (!attached) return;
        Song cur = engine.current();
        if (cur == null || cur.id != songId) return;   // בינתיים עברנו לשיר אחר
        art.setImageBitmap(bitmap);
    }

    // ---------------------------------------------------------------- מחזור חיים

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        attached = true;
        engine.addListener(listener);
        handler.post(tick);
    }

    /** חובה להסיר מאזין: אחרת הוא מחזיק Activity ישן אחרי recreate(). */
    @Override
    protected void onDetachedFromWindow() {
        attached = false;
        handler.removeCallbacks(tick);
        handler.removeCallbacks(soon);
        engine.removeListener(listener);
        super.onDetachedFromWindow();
    }

    @Override
    public void onShow() {
        if (!focusInit) {
            // כניסה ראשונה: פוקוס על "נגן/עצור". כך ←→ לא מזיזים את סרגל ההתקדמות בטעות.
            focusInit = true;
            playCell.requestFocus();
        } else {
            super.onShow();
        }
        refreshAll();
    }

    @Override
    public String softCenter() { return "בחר"; }
}
