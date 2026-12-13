package com.keyplayer.app.ui;

import com.keyplayer.app.data.Library;
import com.keyplayer.app.data.PlaylistInfo;
import com.keyplayer.app.data.Song;
import com.keyplayer.app.ui.widget.OverlayMenu;
import com.keyplayer.app.ui.widget.TextInputDialog;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * שלב 9: פעולות מועדפים ורשימות השמעה שמשותפות לכל המסכים: מקש 1 (מועדף), מקש 3 (הוסף לרשימה),
 * "רשימה חדשה" עם הקלדת שם. מקבלים אותו מ-MainActivity.actions().
 */
final class PlaylistActions {
    private static final int NEW_ROW = 0;

    private final MainActivity host;

    PlaylistActions(MainActivity host) {
        this.host = host;
    }

    /** מקש 1: מועדף / לא מועדף. */
    void toggleFavorite(final Song s) {
        if (s == null) {
            host.showHint("אין שיר מנגן");
            return;
        }
        Library.get(host).toggleFavorite(s.id, new Library.Callback<Boolean>() {
            @Override public void done(Boolean fav) {
                if (fav == null) host.showHint("לא ניתן לעדכן מועדפים");
                else host.showHint((fav.booleanValue() ? "נוסף למועדפים \u00B7 " : "הוסר ממועדפים \u00B7 ")
                        + s.displayTitle());
            }
        });
    }

    void addSong(Song s) {
        if (s == null) {
            host.showHint("אין שיר מנגן");
            return;
        }
        addSongs(Collections.singletonList(s));
    }

    /** מקש 3: בורר רשימות (ראשון: רשימה חדשה). */
    void addSongs(final List<Song> songs) {
        if (songs == null || songs.isEmpty()) {
            host.showHint("אין שירים להוספה");
            return;
        }
        Library.get(host).loadPlaylists(new Library.Callback<List<PlaylistInfo>>() {
            @Override public void done(List<PlaylistInfo> loaded) {
                final List<PlaylistInfo> pls = loaded == null ? new ArrayList<PlaylistInfo>() : loaded;
                String[] labels = new String[pls.size() + 1];
                labels[NEW_ROW] = "+ רשימה חדשה";
                for (int i = 0; i < pls.size(); i++) {
                    PlaylistInfo p = pls.get(i);
                    labels[i + 1] = p.name + " \u00B7 " + p.songCount;
                }
                String title = songs.size() == 1
                        ? "הוסף לרשימה \u00B7 " + songs.get(0).displayTitle()
                        : "הוסף " + songs.size() + " שירים לרשימה";
                host.showMenu(title, labels, new OverlayMenu.Listener() {
                    @Override public void onPick(int index) {
                        if (index == NEW_ROW) newPlaylist(songs);
                        else addTo(pls.get(index - 1).id, pls.get(index - 1).name, songs);
                    }

                    @Override public void onDismiss() {}
                });
            }
        });
    }

    /** דיאלוג שם, יוצר רשימה, ואם ניתנו שירים מוסיף אליה אותם. */
    void newPlaylist(final List<Song> thenAdd) {
        host.showInput("רשימה חדשה", "", new TextInputDialog.Listener() {
            @Override public void onText(final String name) {
                Library.get(host).createPlaylist(name, new Library.Callback<Long>() {
                    @Override public void done(Long id) {
                        long v = id == null ? -1 : id.longValue();
                        if (v == -2) {
                            host.showHint("כבר קיימת רשימה בשם הזה");
                        } else if (v < 0) {
                            host.showHint("לא ניתן ליצור רשימה");
                        } else if (thenAdd != null && !thenAdd.isEmpty()) {
                            addTo(v, name, thenAdd);
                        } else {
                            host.showHint("נוצרה רשימה \u00B7 " + name);
                        }
                    }
                });
            }

            @Override public void onDismiss() {}
        });
    }

    private void addTo(long playlistId, final String name, final List<Song> songs) {
        ArrayList<Long> ids = new ArrayList<Long>(songs.size());
        for (Song s : songs) ids.add(Long.valueOf(s.id));
        final int total = ids.size();
        Library.get(host).addToPlaylist(playlistId, ids, new Library.Callback<Integer>() {
            @Override public void done(Integer added) {
                int n = added == null ? -1 : added.intValue();
                if (n < 0) host.showHint("לא ניתן להוסיף לרשימה");
                else if (n == 0) host.showHint(total == 1 ? "כבר ברשימה \u00B7 " + name : "כולם כבר ברשימה \u00B7 " + name);
                else if (total == 1) host.showHint("נוסף לרשימה \u00B7 " + name);
                else if (n == total) host.showHint("נוספו " + n + " שירים \u00B7 " + name);
                else host.showHint("נוספו " + n + " מתוך " + total + " (השאר כבר ברשימה) \u00B7 " + name);
            }
        });
    }
}