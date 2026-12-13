package com.keyplayer.app.ui;

import com.keyplayer.app.data.Library;
import com.keyplayer.app.data.PlaylistInfo;
import com.keyplayer.app.data.Song;
import com.keyplayer.app.ui.widget.OverlayMenu;
import com.keyplayer.app.ui.widget.TextPrompt;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * שלב 9: כל הפעולות על מועדפים ורשימות השמעה שמתחילות במשתמש: מקש 1 (מועדף), מקש 3 (הוסף לרשימה),
 * יצירה, שינוי שם, מחיקה וייצוא. הנתונים עצמם ב-Library; כאן רק רצף הדיאלוגים והחיוויים.
 * גישה: MainActivity.flows().
 */
final class PlaylistFlows {
    private final MainActivity host;
    private final Library lib;

    PlaylistFlows(MainActivity host) {
        this.host = host;
        this.lib = Library.get(host);
    }

    private static List<Long> ids(List<Song> songs) {
        ArrayList<Long> out = new ArrayList<Long>(songs.size());
        for (Song s : songs) out.add(Long.valueOf(s.id));
        return out;
    }

    // ---------------------------------------------------------------- מועדפים (מקש 1)

    /** מחליף מועדף ומציג חיווי. after (אפשרי null) נקרא עם המצב החדש, או null אם נכשל. */
    void toggleFavorite(final Song s, final Library.Callback<Boolean> after) {
        lib.toggleFavorite(s.id, new Library.Callback<Boolean>() {
            @Override public void done(Boolean on) {
                if (on == null) host.showHint("העדכון נכשל");
                else host.showHint((on ? "★ נוסף למועדפים · " : "הוסר ממועדפים · ") + s.displayTitle());
                if (after != null) after.done(on);
            }
        });
    }

    // ---------------------------------------------------------------- הוספה לרשימה (מקש 3)

    /**
     * בורר רשימות: "רשימה חדשה" ואחריה הרשימות הקיימות. אם אין עדיין אף רשימה, עוברים ישר ליצירה.
     * what = שם השיר/הקבוצה לכותרת.
     */
    void addToPlaylist(final List<Song> songs, final String what) {
        if (songs.isEmpty()) {
            host.showHint("אין שירים להוספה");
            return;
        }
        lib.loadPlaylists(new Library.Callback<List<PlaylistInfo>>() {
            @Override public void done(final List<PlaylistInfo> lists) {
                if (lists.isEmpty()) {
                    createWith(songs, null);
                    return;
                }
                String[] labels = new String[lists.size() + 1];
                labels[0] = "+ רשימה חדשה";
                for (int i = 0; i < lists.size(); i++) {
                    labels[i + 1] = lists.get(i).name + "  (" + lists.get(i).songCount + ")";
                }
                host.showMenu("הוסף לרשימה · " + what, labels, new OverlayMenu.Listener() {
                    @Override public void onPick(int index) {
                        if (index == 0) createWith(songs, null);
                        else addTo(lists.get(index - 1), songs);
                    }

                    @Override public void onDismiss() {}
                });
            }
        });
    }

    private void addTo(final PlaylistInfo p, final List<Song> songs) {
        lib.addToPlaylist(p.id, ids(songs), new Library.Callback<Library.PlaylistOp>() {
            @Override public void done(Library.PlaylistOp op) {
                if (!op.ok) {
                    host.showHint(op.error == null ? "ההוספה נכשלה" : op.error);
                } else if (op.added == 0) {
                    host.showHint(songs.size() == 1 ? "כבר ברשימה · " + op.name : "כל השירים כבר ברשימה · " + op.name);
                } else if (songs.size() == 1) {
                    host.showHint("נוסף ל\"" + op.name + "\" · " + songs.get(0).displayTitle());
                } else {
                    host.showHint(op.added + " שירים נוספו ל\"" + op.name + "\""
                            + (op.skipped > 0 ? " · " + op.skipped + " כבר היו" : ""));
                }
            }
        });
    }

    // ---------------------------------------------------------------- יצירה / שינוי שם / מחיקה

    /**
     * רשימה חדשה: מבקש שם ויוצר (עם השירים ההתחלתיים, אפשר רשימה ריקה). שם קיים: מציג חיווי ושואל שוב.
     * done (אפשרי null) נקרא רק אם נוצרה.
     */
    void createWith(final List<Song> initial, final Library.Callback<Library.PlaylistOp> done) {
        promptCreate(initial, "", done);
    }

    private void promptCreate(final List<Song> initial, String text, final Library.Callback<Library.PlaylistOp> done) {
        host.showPrompt("רשימה חדשה", text, "שם הרשימה", new TextPrompt.Listener() {
            @Override public void onResult(final String name) {
                if (name.length() == 0) {
                    host.showHint("השם ריק · הרשימה לא נוצרה");
                    return;
                }
                lib.createPlaylist(name, ids(initial), new Library.Callback<Library.PlaylistOp>() {
                    @Override public void done(Library.PlaylistOp op) {
                        if (op.ok) {
                            host.showHint(initial.isEmpty() ? "נוצרה \"" + op.name + "\""
                                    : "נוצרה \"" + op.name + "\" · " + op.added + " שירים");
                            if (done != null) done.done(op);
                        } else if (op.exists) {
                            host.showHint(op.error);
                            promptCreate(initial, name, done);
                        } else {
                            host.showHint(op.error == null ? "יצירת הרשימה נכשלה" : op.error);
                        }
                    }
                });
            }

            @Override public void onCancel() {}
        });
    }

    /** שינוי שם. done (אפשרי null) נקרא עם התוצאה אם הצליח. */
    void rename(final PlaylistInfo p, final Library.Callback<Library.PlaylistOp> done) {
        promptRename(p, p.name, done);
    }

    private void promptRename(final PlaylistInfo p, String text, final Library.Callback<Library.PlaylistOp> done) {
        host.showPrompt("שינוי שם הרשימה", text, "שם הרשימה", new TextPrompt.Listener() {
            @Override public void onResult(final String name) {
                if (name.length() == 0) {
                    host.showHint("השם ריק · לא שונה");
                    return;
                }
                if (name.equals(p.name)) return;
                lib.renamePlaylist(p.id, name, new Library.Callback<Library.PlaylistOp>() {
                    @Override public void done(Library.PlaylistOp op) {
                        if (op.ok) {
                            host.showHint("השם שונה ל\"" + op.name + "\"");
                            if (done != null) done.done(op);
                        } else if (op.exists) {
                            host.showHint(op.error);
                            promptRename(p, name, done);
                        } else {
                            host.showHint(op.error == null ? "שינוי השם נכשל" : op.error);
                        }
                    }
                });
            }

            @Override public void onCancel() {}
        });
    }

    /** אישור ומחיקה. ברירת המחדל בתפריט היא "ביטול". after נקרא אם נמחקה. */
    void delete(final PlaylistInfo p, final Runnable after) {
        host.showMenu("למחוק את \"" + p.name + "\"?", new String[]{"ביטול", "מחק (השירים לא יימחקו)"},
                new OverlayMenu.Listener() {
                    @Override public void onPick(int index) {
                        if (index != 1) return;
                        lib.deletePlaylist(p.id, new Library.Callback<Boolean>() {
                            @Override public void done(Boolean ok) {
                                if (ok != null && ok.booleanValue()) {
                                    host.showHint("הרשימה נמחקה · " + p.name);
                                    if (after != null) after.run();
                                } else {
                                    host.showHint("המחיקה נכשלה");
                                }
                            }
                        });
                    }

                    @Override public void onDismiss() {}
                });
    }

    // ---------------------------------------------------------------- ייצוא

    /** כותב Playlists/&lt;שם&gt;.m3u8 באחסון הפנימי. */
    void export(PlaylistInfo p) {
        if (!host.ensureWritePermission()) return;
        host.showHint("מייצא…");
        lib.exportPlaylist(p.id, new Library.Callback<Library.PlaylistOp>() {
            @Override public void done(Library.PlaylistOp op) {
                if (op.ok) {
                    host.showHint("יוצא · Playlists/" + new File(op.path).getName() + " · " + op.added + " שירים");
                } else {
                    host.showHint(op.error == null ? "הייצוא נכשל" : op.error);
                }
            }
        });
    }

    // ---------------------------------------------------------------- ייבוא

    /** מייבא קובץ M3U כרשימה חדשה. done (אפשרי null) נקרא עם התוצאה אם הצליח. */
    void importFile(File f, final Library.Callback<Library.PlaylistOp> done) {
        host.showHint("מייבא…");
        lib.importM3u(f, new Library.Callback<Library.PlaylistOp>() {
            @Override public void done(Library.PlaylistOp op) {
                if (!op.ok) {
                    host.showHint(op.error == null ? "הייבוא נכשל" : op.error);
                    return;
                }
                host.showHint("יובאו " + op.added + " שירים · \"" + op.name + "\""
                        + (op.missing > 0 ? " · " + op.missing + " לא נמצאו" : ""));
                if (done != null) done.done(op);
            }
        });
    }
}
