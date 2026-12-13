package com.keyplayer.app.ui;

import android.content.Intent;
import android.net.Uri;

import com.keyplayer.app.data.Library;
import com.keyplayer.app.data.Song;
import com.keyplayer.app.data.SongDetails;
import com.keyplayer.app.service.PlaybackEngine;
import com.keyplayer.app.ui.widget.OverlayMenu;
import com.keyplayer.app.util.Fmt;
import com.keyplayer.app.util.Storage;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * שלב 11: פעולות על שירים שמשותפות לכל המסכים: תפריט ⋯ המלא של שיר, פרטי שיר, שיתוף, מחיקה לצמיתות (עם אישור),
 * העברה/העתקה לתיקייה, הוספה לתור אחר, מועדפים וניקוי היסטוריה לקבוצה.
 * מקבלים אותו מ-MainActivity.songOps(). פעולות שמכוסות כבר ב-PlaylistActions (מועדף בודד, הוספה לרשימה) נשארות שם.
 * פעולות כבדות שנדחו לשלב 17 מופיעות בתפריט כמושבתות (Entry.off).
 */
final class SongOps {
    /** שורה בתפריט. disabled = עמומה; OK עליה מציג את note ולא סוגר את התפריט. */
    static final class Entry {
        final String label;
        final Runnable run;
        final boolean disabled;
        final String note;

        Entry(String label, Runnable run) {
            this.label = label;
            this.run = run;
            this.disabled = false;
            this.note = null;
        }

        private Entry(String label, String note) {
            this.label = label;
            this.run = null;
            this.disabled = true;
            this.note = note;
        }

        /** פעולה שעוד לא קיימת. stage = השלב שבו תתווסף. */
        static Entry off(String label, int stage) {
            return new Entry(label + " \u00B7 שלב " + stage, "\"" + label + "\" תתווסף בשלב " + stage);
        }
    }

    /** נקרא אחרי שקבצים נמחקו, כדי שהמסך יסיר אותם מהרשימה שלו. */
    interface Gone {
        void gone(Set<Long> ids);
    }

    private final MainActivity host;
    private final PlaybackEngine engine;

    SongOps(MainActivity host) {
        this.host = host;
        this.engine = PlaybackEngine.get(host);
    }

    // ---------------------------------------------------------------- תפריט כללי

    /** מציג רשימת פעולות. כל Entry שאינו מושבת מורץ אחרי שהתפריט נסגר. */
    void showEntries(String title, final List<Entry> entries) {
        String[] labels = new String[entries.size()];
        boolean[] dis = new boolean[labels.length];
        boolean any = false;
        for (int i = 0; i < labels.length; i++) {
            labels[i] = entries.get(i).label;
            dis[i] = entries.get(i).disabled;
            any |= dis[i];
        }
        host.showMenu(title, labels, any ? dis : null, new OverlayMenu.DisabledListener() {
            @Override public void onDisabled(int index) { host.showHint(entries.get(index).note); }
        }, false, new OverlayMenu.Listener() {
            @Override public void onPick(int index) {
                Entry e = entries.get(index);
                if (e.run != null) e.run.run();
            }

            @Override public void onDismiss() {}
        });
    }

    /**
     * תפריט ⋯ של שיר אחד. הסדר: leading (פריטים של המסך, למשל "נגן מכאן"), מועדף, פרטי שיר, נגן אחרי הנוכחי,
     * הוסף לתור הנוכחי, הוסף לתור..., הוסף לרשימת השמעה, middle (פריטים של המסך, למשל "הסר מהרשימה"),
     * העבר, העתק, שתף, הפעולות המושבתות (שלב 17), ומחק לצמיתות. gone (או null) נקרא אחרי מחיקה.
     */
    void songMenu(final Song song, List<Entry> leading, List<Entry> middle, final Gone gone) {
        final List<Song> one = Collections.singletonList(song);
        ArrayList<Entry> e = new ArrayList<Entry>();
        if (leading != null) e.addAll(leading);
        e.add(new Entry("מועדף: הוסף / הסר", new Runnable() {
            @Override public void run() { host.actions().toggleFavorite(song); }
        }));
        e.add(new Entry("פרטי שיר", new Runnable() {
            @Override public void run() { showDetails(song); }
        }));
        e.add(new Entry("נגן אחרי הנוכחי", new Runnable() {
            @Override public void run() {
                engine.playNext(one);
                host.showHint("יתנגן אחרי הנוכחי");
            }
        }));
        e.add(new Entry("הוסף לתור הנוכחי", new Runnable() {
            @Override public void run() {
                engine.addToEnd(one);
                host.showHint("נוסף לסוף התור");
            }
        }));
        e.add(new Entry("הוסף לתור...", new Runnable() {
            @Override public void run() { queuePicker(one, null); }
        }));
        e.add(new Entry("הוסף לרשימת השמעה", new Runnable() {
            @Override public void run() { host.actions().addSong(song); }
        }));
        if (middle != null) e.addAll(middle);
        e.add(new Entry("העבר לתיקייה", new Runnable() {
            @Override public void run() { pickFolder(false, one, null); }
        }));
        e.add(new Entry("העתק לתיקייה", new Runnable() {
            @Override public void run() { pickFolder(true, one, null); }
        }));
        e.add(new Entry("שתף", new Runnable() {
            @Override public void run() { share(one); }
        }));
        e.add(Entry.off("תצוגה מקדימה", 17));
        e.add(Entry.off("ערוך תגיות", 17));
        e.add(Entry.off("חותך אודיו", 17));
        e.add(Entry.off("הגדר כרינגטון", 17));
        e.add(Entry.off("מהירות וגובה צליל", 17));
        e.add(new Entry("מחק לצמיתות", new Runnable() {
            @Override public void run() { confirmDelete(one, gone, null); }
        }));
        showEntries(song.displayTitle(), e);
    }

    // ---------------------------------------------------------------- תור אחר

    /** בורר תורים (A, B...). מוסיף לסוף התור שנבחר בלי להפריע לניגון. done נקרא אחרי ההוספה. */
    void queuePicker(final List<Song> songs, final Runnable done) {
        if (songs == null || songs.isEmpty()) {
            host.showHint("אין שירים להוספה");
            return;
        }
        int n = engine.queueCount();
        String[] labels = new String[n];
        for (int i = 0; i < n; i++) {
            labels[i] = PlaybackEngine.queueName(i) + (i == engine.liveQueue() ? " (פעיל)" : "")
                    + " \u00B7 " + engine.slotSize(i) + " שירים";
        }
        String title = songs.size() == 1 ? "הוסף לתור \u00B7 " + songs.get(0).displayTitle()
                : "הוסף " + songs.size() + " שירים לתור";
        host.showMenu(title, labels, new OverlayMenu.Listener() {
            @Override public void onPick(int index) {
                engine.addToQueue(index, songs);
                host.showHint("נוסף ל" + PlaybackEngine.queueName(index));
                if (done != null) done.run();
            }

            @Override public void onDismiss() {}
        });
    }

    // ---------------------------------------------------------------- פרטי שיר

    void showDetails(final Song song) {
        Library.get(host).loadSongDetails(song.id, new Library.Callback<SongDetails>() {
            @Override public void done(SongDetails d) {
                if (d == null) {
                    host.showHint("השיר כבר לא בספרייה");
                    return;
                }
                Song s = d.song;
                ArrayList<String> rows = new ArrayList<String>();
                rows.add("שם: " + s.displayTitle());
                rows.add("אמן: " + s.displayArtist());
                rows.add("אלבום: " + s.displayAlbum());
                if (s.albumArtist.length() > 0) rows.add("אמן אלבום: " + s.albumArtist);
                if (d.composer.length() > 0) rows.add("מלחין: " + d.composer);
                if (s.genre.length() > 0) rows.add("סגנון: " + s.genre);
                if (s.year > 0) rows.add("שנה: " + s.year);
                if (s.track > 0) rows.add("רצועה: " + s.track);
                rows.add("משך: " + Fmt.duration(s.durationMs));
                String name = s.fileName.length() > 0 ? s.fileName : new File(s.path).getName();
                int dot = name.lastIndexOf('.');
                String ext = dot >= 0 && dot < name.length() - 1 ? name.substring(dot + 1).toUpperCase() : "";
                rows.add("פורמט וגודל: " + (ext.length() > 0 ? ext + " \u00B7 " : "") + Fmt.size(d.sizeBytes));
                rows.add("תיקייה: " + Fmt.ltr(s.folder));
                rows.add("קובץ: " + Fmt.ltr(name));
                if (d.addedSec > 0) rows.add("נוסף: " + Fmt.dateTime(d.addedSec * 1000L));
                if (d.modifiedSec > 0) rows.add("שונה: " + Fmt.dateTime(d.modifiedSec * 1000L));
                rows.add("הושמע: " + (d.playCount == 0 ? "מעולם לא"
                        : d.playCount + " פעמים \u00B7 לאחרונה " + Fmt.dateTime(d.lastPlayedMs)));
                rows.add("מועדף: " + (d.favorite ? "כן" : "לא"));
                if (!new File(s.path).exists()) rows.add("שים לב: הקובץ חסר או לא זמין כרגע");
                host.showMenu("פרטי שיר", rows.toArray(new String[rows.size()]), null, null, true,
                        new OverlayMenu.Listener() {
                            @Override public void onPick(int index) {}

                            @Override public void onDismiss() {}
                        });
            }
        });
    }

    // ---------------------------------------------------------------- שיתוף

    void share(List<Song> songs) {
        if (songs == null || songs.isEmpty()) {
            host.showHint("אין שירים לשיתוף");
            return;
        }
        Library.get(host).shareUris(idsOf(songs), new Library.Callback<ArrayList<Uri>>() {
            @Override public void done(ArrayList<Uri> uris) {
                if (uris == null || uris.isEmpty()) {
                    host.showHint("אין קבצים לשיתוף");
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
                } catch (RuntimeException e) {
                    host.showHint("אין אפליקציה לשיתוף");
                }
            }
        });
    }

    // ---------------------------------------------------------------- מועדפים וניקוי היסטוריה לקבוצה

    void setFavorites(List<Song> songs, final boolean add, final Runnable done) {
        Library.get(host).setFavorites(idsOf(songs), add, new Library.Callback<Integer>() {
            @Override public void done(Integer n) {
                if (n == null) {
                    host.showHint("לא ניתן לעדכן מועדפים");
                    return;
                }
                int c = n.intValue();
                if (add) host.showHint(c == 0 ? "כולם כבר במועדפים" : "נוספו " + c + " שירים למועדפים");
                else host.showHint(c == 0 ? "אף שיר לא היה במועדפים" : "הוסרו " + c + " שירים ממועדפים");
                if (done != null) done.run();
            }
        });
    }

    void confirmClearHistory(final List<Song> songs, final Runnable done) {
        String title = songs.size() == 1 ? "לנקות היסטוריית השמעה של השיר?"
                : "לנקות היסטוריית השמעה של " + songs.size() + " שירים?";
        host.showMenu(title, new String[]{"ביטול", "נקה היסטוריה"}, new OverlayMenu.Listener() {
            @Override public void onPick(int index) {
                if (index != 1) return;
                Library.get(host).clearHistory(idsOf(songs), new Library.Callback<Integer>() {
                    @Override public void done(Integer n) {
                        if (n == null) {
                            host.showHint("לא ניתן לנקות היסטוריה");
                            return;
                        }
                        host.showHint("היסטוריית ההשמעה נוקתה");
                        if (done != null) done.run();
                    }
                });
            }

            @Override public void onDismiss() {}
        });
    }

    // ---------------------------------------------------------------- מחיקה לצמיתות

    /** אישור ("ביטול" ברירת המחדל) ואז מחיקת הקבצים מהמכשיר. */
    void confirmDelete(final List<Song> songs, final Gone gone, final Runnable done) {
        if (songs == null || songs.isEmpty()) {
            host.showHint("אין שירים למחיקה");
            return;
        }
        String title = songs.size() == 1 ? "למחוק לצמיתות? " + songs.get(0).displayTitle()
                : "למחוק לצמיתות " + songs.size() + " שירים?";
        host.showMenu(title, new String[]{"ביטול", "מחק לצמיתות מהמכשיר"}, new OverlayMenu.Listener() {
            @Override public void onPick(int index) {
                if (index == 1) doDelete(songs, gone, done);
            }

            @Override public void onDismiss() {}
        });
    }

    private void doDelete(List<Song> songs, final Gone gone, final Runnable done) {
        Library.get(host).deleteSongs(songs, new Library.Callback<Library.DeleteResult>() {
            @Override public void done(Library.DeleteResult r) {
                if (r == null) {
                    host.showHint("המחיקה נכשלה");
                    return;
                }
                if (!r.deletedIds.isEmpty()) {
                    HashSet<Long> ids = new HashSet<Long>(r.deletedIds);
                    engine.removeSongs(ids);
                    if (gone != null) gone.gone(ids);
                }
                String msg = r.deleted == 0 ? "" : (r.deleted == 1 ? "נמחק שיר אחד" : "נמחקו " + r.deleted + " שירים");
                if (r.failed > 0) {
                    msg += (msg.length() > 0 ? " \u00B7 " : "") + r.failed + " לא נמחקו (האחסון לקריאה בלבד?)";
                }
                host.showHint(msg);
                if (r.deleted > 0 && done != null) done.run();
            }
        });
    }

    // ---------------------------------------------------------------- העברה והעתקה לתיקייה

    /** בורר תיקיות לפי מערכת הקבצים. מתחיל בתיקייה של השיר הראשון. OK על "לכאן" מבצע. */
    void pickFolder(boolean copy, List<Song> songs, Runnable done) {
        if (songs == null || songs.isEmpty()) {
            host.showHint("אין שירים");
            return;
        }
        List<Storage.Root> roots = Storage.roots(host);
        File start = new File(songs.get(0).folder);
        if (!start.isDirectory()) start = roots.isEmpty() ? null : roots.get(0).dir;
        if (start == null) {
            host.showHint("לא נמצא אחסון");
            return;
        }
        browse(start, copy, songs, done);
    }

    private static String canon(File f) {
        try {
            return f.getCanonicalPath();
        } catch (Exception e) {
            return f.getAbsolutePath();
        }
    }

    private static boolean isRoot(File d, List<Storage.Root> roots) {
        String c = canon(d);
        for (Storage.Root r : roots) {
            if (r.canon.equals(c)) return true;
        }
        return false;
    }

    private static String nameOf(File d, List<Storage.Root> roots) {
        String c = canon(d);
        for (Storage.Root r : roots) {
            if (r.canon.equals(c)) return r.label;
        }
        return d.getName().length() > 0 ? d.getName() : d.getAbsolutePath();
    }

    private void browse(final File dir, final boolean copy, final List<Song> songs, final Runnable done) {
        final List<Storage.Root> roots = Storage.roots(host);
        final ArrayList<String> labels = new ArrayList<String>();
        final ArrayList<Integer> kinds = new ArrayList<Integer>();    // 0 = בחר כאן, 1 = למעלה, 2 = כניסה לתיקייה
        final ArrayList<File> targets = new ArrayList<File>();
        final String verb = copy ? "העתק" : "העבר";

        if (dir != null) {
            labels.add("\u2713 " + verb + " לכאן");
            kinds.add(Integer.valueOf(0));
            targets.add(dir);
            if (isRoot(dir, roots)) {
                if (roots.size() > 1) {
                    labels.add(".. בחירת אחסון");
                    kinds.add(Integer.valueOf(1));
                    targets.add(null);
                }
            } else if (dir.getParentFile() != null) {
                labels.add(".. תיקייה עליונה");
                kinds.add(Integer.valueOf(1));
                targets.add(dir.getParentFile());
            }
            File[] kids = dir.listFiles();
            if (kids != null) {
                ArrayList<File> dirs = new ArrayList<File>();
                for (File k : kids) {
                    if (k.isDirectory() && !k.getName().startsWith(".")) dirs.add(k);
                }
                Collections.sort(dirs, new Comparator<File>() {
                    @Override public int compare(File a, File b) { return a.getName().compareToIgnoreCase(b.getName()); }
                });
                for (File k : dirs) {
                    labels.add(k.getName());
                    kinds.add(Integer.valueOf(2));
                    targets.add(k);
                }
            }
        } else {
            for (Storage.Root r : roots) {
                if (!r.mounted()) continue;
                labels.add(r.label);
                kinds.add(Integer.valueOf(2));
                targets.add(r.dir);
            }
        }
        String title = dir == null ? verb + " אל... בחר אחסון" : verb + " אל \u00B7 " + nameOf(dir, roots);
        host.showMenu(title, labels.toArray(new String[labels.size()]), new OverlayMenu.Listener() {
            @Override public void onPick(int index) {
                int kind = kinds.get(index).intValue();
                if (kind == 0) transfer(targets.get(index), copy, songs, done);
                else browse(targets.get(index), copy, songs, done);
            }

            @Override public void onDismiss() {}
        });
    }

    private void transfer(File dest, final boolean copy, List<Song> songs, final Runnable done) {
        host.showHint((copy ? "מעתיק " : "מעביר ") + songs.size() + (songs.size() == 1 ? " שיר..." : " שירים..."));
        Library.get(host).transferSongs(songs, dest, copy, new Library.Callback<Library.TransferResult>() {
            @Override public void done(Library.TransferResult r) {
                if (r == null) {
                    host.showHint("הפעולה נכשלה");
                    return;
                }
                StringBuilder msg = new StringBuilder();
                if (r.ok > 0) msg.append(copy ? "הועתקו " : "הועברו ").append(r.ok).append(r.ok == 1 ? " שיר" : " שירים");
                if (r.same > 0) {
                    if (msg.length() > 0) msg.append(" \u00B7 ");
                    msg.append(r.ok == 0 && r.failed == 0 ? "השירים כבר בתיקייה הזו" : r.same + " כבר בתיקייה");
                }
                if (r.failed > 0) {
                    if (msg.length() > 0) msg.append(" \u00B7 ");
                    msg.append("נכשלו ").append(r.failed).append(" (בדוק הרשאת כתיבה)");
                }
                host.showHint(msg.toString());
                if (!copy && !r.movedIds.isEmpty()) engine.refreshSongs(r.movedIds);
                if ((r.ok > 0 || r.same > 0) && done != null) done.run();
            }
        });
    }

    // ---------------------------------------------------------------- עזרים

    static ArrayList<Long> idsOf(List<Song> songs) {
        ArrayList<Long> ids = new ArrayList<Long>(songs.size());
        for (Song s : songs) ids.add(Long.valueOf(s.id));
        return ids;
    }
}