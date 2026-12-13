package com.keyplayer.app.ui;

import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;

import com.keyplayer.app.data.Library;
import com.keyplayer.app.data.Song;
import com.keyplayer.app.service.PlaybackEngine;
import com.keyplayer.app.ui.widget.OverlayMenu;
import com.keyplayer.app.util.Fmt;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * שלב 11: כל הפעולות על שיר או על קבוצת שירים, במקום אחד. משמש גם את תפריט ה-⋯ של שורה וגם את פעולות הבחירה המרובה.
 * מקבלים אותו מ-MainActivity.songActions(). פרמטר after (יכול להיות null) נקרא רק כשהפעולה באמת בוצעה
 * (לא בביטול), כדי ש"סגור את הבחירה אחרי הפעולה" יסגור רק אז.
 */
final class SongActions {
    private static final String LATER = " (שלב 17)";

    private final MainActivity host;
    private final PlaybackEngine engine;

    SongActions(MainActivity host) {
        this.host = host;
        this.engine = PlaybackEngine.get(host);
    }

    private static void fire(Runnable r) {
        if (r != null) r.run();
    }

    private static String songsText(int n) {
        return n == 1 ? "שיר אחד" : Fmt.count(n) + " שירים";
    }

    // ---------------------------------------------------------------- תפריט שיר (⋯)

    /**
     * התפריט המלא של שיר. lead = פריטים ייחודיים למסך שנקראים לפני הפריטים הכלליים (נגן מכאן, הסר מהרשימה...),
     * ו-leadActs = מה לעשות בכל אחד. onDeleted נקרא אחרי מחיקה (המסך מסיר את השיר מהרשימה).
     * פעולות כבדות שנדחו לשלב 17 מוצגות כמושבתות בסוף התפריט.
     */
    void showSongMenu(final Song song, String[] lead, final Runnable[] leadActs,
                      final Library.Callback<Library.FileResult> onDeleted) {
        final int n = lead == null ? 0 : lead.length;
        final String[] common = {
                "נגן אחרי הנוכחי",
                "הוסף לתור הנוכחי",
                "הוסף לתור…",
                "הוסף לרשימת השמעה",
                "מועדף: הוסף / הסר",
                "פרטי שיר",
                "העבר לתיקייה",
                "שתף",
                "מחק לצמיתות",
                "תצוגה מקדימה" + LATER,
                "ערוך תגיות" + LATER,
                "חותך אודיו" + LATER,
                "הגדר כרינגטון" + LATER,
                "מהירות וגובה צליל" + LATER
        };
        String[] labels = new String[n + common.length];
        for (int i = 0; i < n; i++) labels[i] = lead[i];
        for (int i = 0; i < common.length; i++) labels[n + i] = common[i];
        host.showMenu(song.displayTitle(), labels, new OverlayMenu.Listener() {
            @Override public void onPick(int index) {
                if (index < n) {
                    leadActs[index].run();
                    return;
                }
                List<Song> one = Collections.singletonList(song);
                switch (index - n) {
                    case 0: playNext(one, null); break;
                    case 1: addToCurrentQueue(one, null); break;
                    case 2: addToQueuePicker(one, null); break;
                    case 3: host.actions().addSong(song); break;
                    case 4: host.actions().toggleFavorite(song); break;
                    case 5: showDetails(song); break;
                    case 6: moveOrCopy(one, false, null); break;
                    case 7: share(one, null); break;
                    case 8: delete(one, onDeleted); break;
                    default:
                        host.showHint(common[index - n].replace(LATER, "") + " \u00B7 יתווסף בשלב 17");
                        break;
                }
            }

            @Override public void onDismiss() {}
        });
    }

    // ---------------------------------------------------------------- ניגון ותור

    /** נגן / ערבב ונגן: מחליף את התור. */
    void play(List<Song> l, boolean shuffled, Runnable after) {
        if (l.isEmpty()) return;
        if (shuffled) {
            engine.playShuffled(l);
            host.showHint("ערבוב \u00B7 " + songsText(l.size()));
        } else {
            engine.playSongs(l, 0);
            host.showHint("מנגן \u00B7 " + songsText(l.size()));
        }
        fire(after);
    }

    /** מנגן בסדר הנתון בדיוק. ערבוב המנוע מכובה, אחרת הוא היה מסדר מחדש. */
    void playExact(List<Song> l, Runnable after) {
        if (l.isEmpty()) return;
        boolean wasShuffle = engine.isShuffle();
        if (wasShuffle) engine.setShuffle(false);
        engine.playSongs(l, 0);
        host.showHint("מנגן \u00B7 " + songsText(l.size()) + (wasShuffle ? " (ערבוב כבוי)" : ""));
        fire(after);
    }

    void playNext(List<Song> l, Runnable after) {
        if (l.isEmpty()) return;
        engine.playNext(l);
        host.showHint("יתנגן אחרי הנוכחי \u00B7 " + songsText(l.size()));
        fire(after);
    }

    void addToCurrentQueue(List<Song> l, Runnable after) {
        if (l.isEmpty()) return;
        engine.addToEnd(l);
        host.showHint("נוסף לתור \u00B7 " + songsText(l.size()));
        fire(after);
    }

    /** בורר תורים (A, B...) עם מיקום ומספר שירים. התור החי מסומן ב-●. */
    void addToQueuePicker(final List<Song> l, final Runnable after) {
        if (l.isEmpty()) return;
        int n = engine.queueCount();
        String[] labels = new String[n];
        for (int i = 0; i < n; i++) {
            labels[i] = (i == engine.liveQueue() ? "\u25CF " : "") + PlaybackEngine.queueName(i)
                    + " \u00B7 " + engine.slotSize(i);
        }
        host.showMenu("הוסף " + songsText(l.size()) + " לתור", labels, new OverlayMenu.Listener() {
            @Override public void onPick(int index) {
                engine.addToQueue(index, l);
                host.showHint("נוסף ל" + PlaybackEngine.queueName(index) + " \u00B7 " + songsText(l.size()));
                fire(after);
            }

            @Override public void onDismiss() {}
        });
    }

    /** "ערבב ואז": מערבב את הקבוצה פעם אחת, ואז בוחרים מה לעשות איתה. */
    void shuffleThenMenu(final List<Song> l, final Runnable after) {
        final ArrayList<Song> c = new ArrayList<Song>(l);
        Collections.shuffle(c);
        String[] labels = {"נגן", "נגן אחרי הנוכחי", "הוסף לסוף התור", "הוסף לרשימת השמעה"};
        host.showMenu("ערבב ואז", labels, new OverlayMenu.Listener() {
            @Override public void onPick(int index) {
                if (index == 0) playExact(c, after);
                else if (index == 1) playNext(c, after);
                else if (index == 2) addToCurrentQueue(c, after);
                else {
                    host.actions().addSongs(c);
                    fire(after);
                }
            }

            @Override public void onDismiss() {}
        });
    }

    /** ערבוב מתקדם: מערבב קבוצות (אלבומים / אמנים / תיקיות) ושומר את סדר השירים בתוך כל קבוצה. */
    void advancedShuffleMenu(final List<Song> l, final Runnable after) {
        String[] labels = {"לפי אלבומים", "לפי אמנים", "לפי תיקיות"};
        host.showMenu("ערבוב מתקדם", labels, new OverlayMenu.Listener() {
            @Override public void onPick(int index) {
                LinkedHashMap<String, ArrayList<Song>> groups = new LinkedHashMap<String, ArrayList<Song>>();
                for (Song s : l) {
                    String key = index == 0 ? s.albumId + "|" + s.album
                            : (index == 1 ? s.displayArtist() : s.folder);
                    ArrayList<Song> g = groups.get(key);
                    if (g == null) {
                        g = new ArrayList<Song>();
                        groups.put(key, g);
                    }
                    g.add(s);
                }
                ArrayList<ArrayList<Song>> order = new ArrayList<ArrayList<Song>>(groups.values());
                Collections.shuffle(order);
                ArrayList<Song> flat = new ArrayList<Song>(l.size());
                for (ArrayList<Song> g : order) {
                    if (index == 0) {
                        Collections.sort(g, new Comparator<Song>() {
                            @Override public int compare(Song a, Song b) { return a.track - b.track; }
                        });
                    }
                    flat.addAll(g);
                }
                playExact(flat, after);
            }

            @Override public void onDismiss() {}
        });
    }

    // ---------------------------------------------------------------- מועדפים והיסטוריה

    void setFavorites(final List<Song> l, final boolean add, final Runnable after) {
        if (l.isEmpty()) return;
        ArrayList<Long> ids = idsOf(l);
        Library.get(host).setFavorites(ids, add, new Library.Callback<Integer>() {
            @Override public void done(Integer n) {
                if (n == null) {
                    host.showHint("לא ניתן לעדכן מועדפים");
                    return;
                }
                host.showHint((add ? "נוספו למועדפים \u00B7 " : "הוסרו ממועדפים \u00B7 ") + n.intValue());
                fire(after);
            }
        });
    }

    void clearHistory(final List<Song> l, final Runnable after) {
        if (l.isEmpty()) return;
        final ArrayList<Long> ids = idsOf(l);
        confirm("לנקות היסטוריית השמעה של " + songsText(l.size()) + "?", "נקה היסטוריה", new Runnable() {
            @Override public void run() {
                Library.get(host).clearHistory(ids, new Library.Callback<Integer>() {
                    @Override public void done(Integer n) {
                        if (n == null) {
                            host.showHint("לא ניתן לנקות היסטוריה");
                            return;
                        }
                        host.showHint("ההיסטוריה נוקתה");
                        fire(after);
                    }
                });
            }
        });
    }

    // ---------------------------------------------------------------- קבצים: העבר / העתק / שתף / מחק

    void moveOrCopy(final List<Song> l, final boolean copy, final Runnable after) {
        if (l.isEmpty()) return;
        new FolderPicker(host).show(copy ? "העתק לתיקייה" : "העבר לתיקייה", new FolderPicker.Listener() {
            @Override public void onPick(String dir) {
                host.showHint(copy ? "מעתיק…" : "מעביר…");
                Library.get(host).moveSongs(l, dir, copy, new Library.Callback<Library.FileResult>() {
                    @Override public void done(Library.FileResult r) {
                        String verb = copy ? "הועתקו" : "הועברו";
                        if (r.failed > 0) host.showHint(verb + " " + r.ids.size() + " \u00B7 נכשלו " + r.failed);
                        else host.showHint(verb + " " + songsText(r.ids.size()));
                        fire(after);
                    }
                });
            }
        });
    }

    void share(List<Song> l, Runnable after) {
        ArrayList<Uri> uris = new ArrayList<Uri>();
        for (Song s : l) {
            Uri u = uriOf(s);
            if (u != null) uris.add(u);
        }
        if (uris.isEmpty()) {
            host.showHint("לא ניתן לשתף");
            return;
        }
        Intent i;
        if (uris.size() == 1) {
            i = new Intent(Intent.ACTION_SEND);
            i.putExtra(Intent.EXTRA_STREAM, uris.get(0));
        } else {
            i = new Intent(Intent.ACTION_SEND_MULTIPLE);
            i.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris);
        }
        i.setType("audio/*");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            host.startActivity(Intent.createChooser(i, "שתף"));
            fire(after);
        } catch (RuntimeException e) {
            host.showHint("אין אפליקציה לשיתוף");
        }
    }

    /** כתובת content של השיר ב-MediaStore (ב-API 24+ אסור לשתף file://). ב-API נמוך נופלים ל-file://. */
    private Uri uriOf(Song s) {
        Cursor c = null;
        try {
            c = host.getContentResolver().query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    new String[]{MediaStore.Audio.Media._ID}, MediaStore.Audio.Media.DATA + "=?",
                    new String[]{s.path}, null);
            if (c != null && c.moveToFirst()) {
                return Uri.withAppendedPath(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        String.valueOf(c.getLong(0)));
            }
        } catch (RuntimeException ignored) {
        } finally {
            if (c != null) c.close();
        }
        return Build.VERSION.SDK_INT < 24 ? Uri.fromFile(new File(s.path)) : null;
    }

    /** מחיקה לצמיתות, עם אישור ("ביטול" ראשון = ברירת מחדל). קודם מוציאים מהתור החי, אחר כך מוחקים קבצים. */
    void delete(final List<Song> l, final Library.Callback<Library.FileResult> after) {
        if (l.isEmpty()) return;
        String title = l.size() == 1 ? "למחוק לצמיתות? " + l.get(0).displayTitle()
                : "למחוק לצמיתות " + songsText(l.size()) + "?";
        confirm(title, "מחק לצמיתות", new Runnable() {
            @Override public void run() {
                HashSet<Long> ids = new HashSet<Long>(idsOf(l));
                for (int i = engine.queueSize() - 1; i >= 0; i--) {
                    Song q = engine.songAt(i);
                    if (q != null && ids.contains(Long.valueOf(q.id))) engine.removeAt(i);
                }
                Library.get(host).deleteSongs(l, new Library.Callback<Library.FileResult>() {
                    @Override public void done(Library.FileResult r) {
                        if (r.failed > 0) host.showHint("נמחקו " + r.ids.size() + " \u00B7 נכשלו " + r.failed);
                        else host.showHint(r.ids.size() == 1 ? "השיר נמחק" : "נמחקו " + songsText(r.ids.size()));
                        if (after != null) after.done(r);
                    }
                });
            }
        });
    }

    // ---------------------------------------------------------------- פרטי שיר

    void showDetails(Song s) {
        ArrayList<String> rows = new ArrayList<String>();
        rows.add("שם: " + s.displayTitle());
        rows.add("אמן: " + s.displayArtist());
        rows.add("אלבום: " + s.displayAlbum());
        if (s.albumArtist.length() > 0) rows.add("אמן אלבום: " + s.albumArtist);
        if (s.genre.length() > 0) rows.add("סגנון: " + s.genre);
        if (s.year > 0) rows.add("שנה: " + s.year);
        if (s.track > 0) rows.add("רצועה: " + s.track);
        rows.add("משך: " + Fmt.duration(s.durationMs));
        File f = new File(s.path);
        String name = f.getName();
        int dot = name.lastIndexOf('.');
        if (dot > 0 && dot < name.length() - 1) rows.add("סוג: " + name.substring(dot + 1).toLowerCase());
        if (f.exists()) {
            rows.add("גודל: " + Fmt.size(f.length()));
            rows.add("עודכן: " + Fmt.dateTime(f.lastModified()));
        } else {
            rows.add("הקובץ לא נמצא");
        }
        rows.add("קובץ: " + Fmt.ltr(name));
        rows.add("תיקייה: " + Fmt.ltr(s.folder));
        host.showMenu("פרטי שיר", rows.toArray(new String[rows.size()]), new OverlayMenu.Listener() {
            @Override public void onPick(int index) {}

            @Override public void onDismiss() {}
        });
    }

    // ---------------------------------------------------------------- עזרים

    private static ArrayList<Long> idsOf(List<Song> l) {
        ArrayList<Long> ids = new ArrayList<Long>(l.size());
        for (Song s : l) ids.add(Long.valueOf(s.id));
        return ids;
    }

    private void confirm(String title, String yesLabel, final Runnable yes) {
        host.showMenu(title, new String[]{"ביטול", yesLabel}, new OverlayMenu.Listener() {
            @Override public void onPick(int index) {
                if (index == 1) yes.run();
            }

            @Override public void onDismiss() {}
        });
    }
}