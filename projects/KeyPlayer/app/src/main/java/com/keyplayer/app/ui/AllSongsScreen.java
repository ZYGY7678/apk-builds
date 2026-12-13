package com.keyplayer.app.ui;

import com.keyplayer.app.data.Library;
import com.keyplayer.app.data.ScanResult;
import com.keyplayer.app.data.Song;
import com.keyplayer.app.util.KeyAction;

import java.util.List;

/**
 * שלב 5: מסך \"כל השירים\" (הראשון שמשתמש ב-SongListView).
 * יושב זמנית בכרטיסיית \"רשימות השמעה\". שלב 8 בונה שם את מסך הרשימות, ו\"כל השירים\" יהיה הפריט הראשון בו
 * (אותו מסך, אותו SongListView).
 * נטען פעם אחת בהצגה הראשונה, ונטען מחדש כשסריקת ספרייה הסתיימה עם שינוי.
 */
public class AllSongsScreen extends BaseScreen {
    private final MainActivity host;
    private final SongListView list;
    private boolean loaded;

    private final Library.Listener libListener = new Library.Listener() {
        @Override public void onScanProgress(String phase, int done, int total) {}

        @Override public void onScanFinished(ScanResult r) {
            if (r.error == null && r.changed()) load();
        }
    };

    public AllSongsScreen(MainActivity host, Tab tab) {
        super(host, tab);
        this.host = host;
        list = new SongListView(host, "all_songs");
        list.setEmptyText("הספרייה ריקה · סרוק דרך אפשרויות");
        addView(list, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    private void load() {
        Library.get(host).loadAllSongs(new Library.Callback<List<Song>>() {
            @Override public void done(List<Song> songs) { list.setSongs(songs); }
        });
    }

    @Override
    public String title() { return "כל השירים"; }

    @Override
    public boolean onAction(KeyAction a) { return list.handleAction(a); }

    @Override
    public boolean onBack() { return list.onBack(); }

    @Override
    public boolean capturesTyping() { return list.capturesTyping(); }

    @Override
    public String[] extraOptions() { return new String[]{list.artLabel()}; }

    @Override
    public void onExtraOption(int index) { list.toggleArt(); }

    @Override
    public String softCenter() { return "נגן"; }

    @Override
    public void onShow() {
        if (!loaded) {
            loaded = true;
            load();
            list.focusDefault();
        } else {
            super.onShow();
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Library.get(host).addListener(libListener);
    }

    @Override
    protected void onDetachedFromWindow() {
        Library.get(host).removeListener(libListener);
        super.onDetachedFromWindow();
    }
}