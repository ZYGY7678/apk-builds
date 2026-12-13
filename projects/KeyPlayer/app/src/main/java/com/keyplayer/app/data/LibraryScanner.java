package com.keyplayer.app.data;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteStatement;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.provider.MediaStore;

import com.keyplayer.app.util.Storage;

import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * הסריקה עצמה: קוראת את MediaStore, מסננת לפי ההגדרות, כותבת ל-SQLite ומחשבת מחדש את
 * טבלאות הסיכום. רצה תמיד בתהליכון רקע (ראו Library). לא נוגעת ב-UI.
 */
final class LibraryScanner {
    private LibraryScanner() {}

    interface Sink {
        void progress(String phase, int done, int total);
    }

    private static final Uri AUDIO = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;

    private static final String INSERT = "INSERT INTO songs(media_id,path,folder,file_name,title,artist,album,"
            + "album_id,album_artist,composer,genre,duration,size,track,year,date_added,date_modified)"
            + " VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
    private static final String UPDATE = "UPDATE songs SET media_id=?,folder=?,file_name=?,title=?,artist=?,"
            + "album=?,album_id=?,album_artist=?,composer=?,genre=?,duration=?,size=?,track=?,year=?,"
            + "date_added=?,date_modified=? WHERE _id=?";

    private static final class Old {
        long id, size, mod, mediaId;
        String genre;
        boolean seen;
    }

    // ---------------------------------------------------------------- סריקה רגילה

    static ScanResult run(Context ctx, LibraryDb helper, ScanSettings st, boolean force, Sink sink) {
        long t0 = System.currentTimeMillis();
        ScanResult r = new ScanResult();
        ContentResolver cr = ctx.getContentResolver();
        List<Storage.Root> roots = Storage.roots(ctx);

        sink.progress("קורא את MediaStore", 0, 0);
        Cursor c;
        try {
            c = openAudioCursor(cr, st.allAudio);
        } catch (SecurityException e) {
            r.error = ScanResult.ERR_NO_PERMISSION;
            r.ms = System.currentTimeMillis() - t0;
            return r;
        }
        if (c == null) {
            r.error = "MediaStore לא החזיר נתונים";
            r.ms = System.currentTimeMillis() - t0;
            return r;
        }

        try {
            HashMap<Long, String> genres = readGenres(cr);

            SQLiteDatabase db = helper.getWritableDatabase();
            HashMap<String, Old> old = new HashMap<String, Old>();
            Cursor oc = db.rawQuery("SELECT _id, path, size, date_modified, genre, media_id FROM songs", null);
            try {
                while (oc.moveToNext()) {
                    Old o = new Old();
                    o.id = oc.getLong(0);
                    o.size = oc.getLong(2);
                    o.mod = oc.getLong(3);
                    o.genre = oc.getString(4);
                    o.mediaId = oc.getLong(5);
                    old.put(oc.getString(1), o);
                }
            } finally {
                oc.close();
            }

            int iId = c.getColumnIndex(MediaStore.Audio.Media._ID);
            int iData = c.getColumnIndex(MediaStore.Audio.Media.DATA);
            int iTitle = c.getColumnIndex(MediaStore.Audio.Media.TITLE);
            int iArtist = c.getColumnIndex(MediaStore.Audio.Media.ARTIST);
            int iAlbum = c.getColumnIndex(MediaStore.Audio.Media.ALBUM);
            int iAlbumId = c.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID);
            int iAlbumArtist = c.getColumnIndex("album_artist"); // לא קבוע ב-API 19. -1 אם העמודה לא קיימת
            int iComposer = c.getColumnIndex(MediaStore.Audio.Media.COMPOSER);
            int iDur = c.getColumnIndex(MediaStore.Audio.Media.DURATION);
            int iSize = c.getColumnIndex(MediaStore.Audio.Media.SIZE);
            int iTrack = c.getColumnIndex(MediaStore.Audio.Media.TRACK);
            int iYear = c.getColumnIndex(MediaStore.Audio.Media.YEAR);
            int iAdded = c.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED);
            int iMod = c.getColumnIndex(MediaStore.Audio.Media.DATE_MODIFIED);

            int n = c.getCount();
            r.mediaRows = n;
            long lastReport = 0;
            int i = 0;

            db.beginTransaction();
            try {
                SQLiteStatement ins = db.compileStatement(INSERT);
                SQLiteStatement upd = db.compileStatement(UPDATE);

                while (c.moveToNext()) {
                    i++;
                    long now = System.currentTimeMillis();
                    if (now - lastReport > 120) {
                        lastReport = now;
                        sink.progress("סורק", i, n);
                    }

                    String path = str(c, iData);
                    if (path.length() == 0) continue;
                    File file = new File(path);
                    String fileName = file.getName();
                    String folder = file.getParent() == null ? "" : file.getParent();

                    if (!st.folderAllowed(folder)) {
                        r.excluded++;
                        continue;
                    }
                    long size = lng(c, iSize);
                    long dur = lng(c, iDur);
                    if (st.tooSmall(size, dur)) {
                        r.small++;
                        continue;
                    }
                    if (!file.exists()) {
                        r.missing++;
                        continue;
                    }

                    long mediaId = lng(c, iId);
                    String title = clean(str(c, iTitle));
                    if (title.length() == 0) title = stripExt(fileName);
                    String artist = clean(str(c, iArtist));
                    String album = clean(str(c, iAlbum));
                    long albumId = lng(c, iAlbumId);
                    String albumArtist = clean(str(c, iAlbumArtist));
                    String composer = clean(str(c, iComposer));
                    String genre = genres.containsKey(mediaId) ? genres.get(mediaId) : "";
                    long track = lng(c, iTrack);
                    long year = lng(c, iYear);
                    long added = lng(c, iAdded);
                    long mod = lng(c, iMod);

                    Old o = old.get(path);
                    if (o == null) {
                        ins.clearBindings();
                        ins.bindLong(1, mediaId);
                        ins.bindString(2, path);
                        ins.bindString(3, folder);
                        ins.bindString(4, fileName);
                        ins.bindString(5, title);
                        ins.bindString(6, artist);
                        ins.bindString(7, album);
                        ins.bindLong(8, albumId);
                        ins.bindString(9, albumArtist);
                        ins.bindString(10, composer);
                        ins.bindString(11, genre);
                        ins.bindLong(12, dur);
                        ins.bindLong(13, size);
                        ins.bindLong(14, track);
                        ins.bindLong(15, year);
                        ins.bindLong(16, added);
                        ins.bindLong(17, mod);
                        ins.executeInsert();
                        r.added++;
                    } else {
                        o.seen = true;
                        boolean same = !force && o.size == size && o.mod == mod
                                && o.mediaId == mediaId && genre.equals(o.genre == null ? "" : o.genre);
                        if (!same) {
                            upd.clearBindings();
                            upd.bindLong(1, mediaId);
                            upd.bindString(2, folder);
                            upd.bindString(3, fileName);
                            upd.bindString(4, title);
                            upd.bindString(5, artist);
                            upd.bindString(6, album);
                            upd.bindLong(7, albumId);
                            upd.bindString(8, albumArtist);
                            upd.bindString(9, composer);
                            upd.bindString(10, genre);
                            upd.bindLong(11, dur);
                            upd.bindLong(12, size);
                            upd.bindLong(13, track);
                            upd.bindLong(14, year);
                            upd.bindLong(15, added);
                            upd.bindLong(16, mod);
                            upd.bindLong(17, o.id);
                            upd.executeUpdateDelete();
                            r.updated++;
                        }
                    }
                }

                // שירים שנעלמו. שיר מאחסון שלא מחובר (כרטיס שנשלף) נשמר, כדי שמועדפים/רשימות/ספירות לא יאבדו.
                sink.progress("מנקה שירים שנעלמו", n, n);
                ArrayList<Long> del = new ArrayList<Long>();
                for (Map.Entry<String, Old> e : old.entrySet()) {
                    Old o = e.getValue();
                    if (o.seen) continue;
                    String p = e.getKey();
                    if (!new File(p).exists() && !Storage.isMounted(roots, p)) {
                        r.offline++;
                        continue;
                    }
                    del.add(Long.valueOf(o.id));
                }
                for (int from = 0; from < del.size(); from += 400) {
                    int to = Math.min(del.size(), from + 400);
                    StringBuilder in = new StringBuilder();
                    for (int k = from; k < to; k++) {
                        if (k > from) in.append(',');
                        in.append(del.get(k).longValue());
                    }
                    db.execSQL("DELETE FROM songs WHERE _id IN (" + in + ")");
                }
                r.removed = del.size();

                if (r.changed() || force) {
                    sink.progress("בונה אמנים, אלבומים ותיקיות", n, n);
                    rebuildAggregates(db, roots);
                }
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }

            Cursor tc = db.rawQuery("SELECT COUNT(*) FROM songs", null);
            try {
                if (tc.moveToFirst()) r.total = tc.getInt(0);
            } finally {
                tc.close();
            }
        } catch (RuntimeException e) {
            r.error = "שגיאה בסריקה: " + e;
        } finally {
            c.close();
        }
        r.ms = System.currentTimeMillis() - t0;
        r.time = System.currentTimeMillis();
        return r;
    }

    private static Cursor openAudioCursor(ContentResolver cr, boolean allAudio) {
        String selection = allAudio ? null : MediaStore.Audio.Media.IS_MUSIC + " != 0";
        String[] base = {
                MediaStore.Audio.Media._ID, MediaStore.Audio.Media.DATA, MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST, MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.ALBUM_ID,
                MediaStore.Audio.Media.COMPOSER, MediaStore.Audio.Media.DURATION, MediaStore.Audio.Media.SIZE,
                MediaStore.Audio.Media.TRACK, MediaStore.Audio.Media.YEAR, MediaStore.Audio.Media.DATE_ADDED,
                MediaStore.Audio.Media.DATE_MODIFIED
        };
        String[] withAlbumArtist = new String[base.length + 1];
        System.arraycopy(base, 0, withAlbumArtist, 0, base.length);
        withAlbumArtist[base.length] = "album_artist";
        try {
            return cr.query(AUDIO, withAlbumArtist, selection, null, MediaStore.Audio.Media.DATA);
        } catch (SecurityException e) {
            throw e;
        } catch (RuntimeException e) {
            // בחלק מהמכשירים אין עמודת album_artist
            return cr.query(AUDIO, base, selection, null, MediaStore.Audio.Media.DATA);
        }
    }

    /** מזהה שיר ב-MediaStore -> שם סגנון. */
    private static HashMap<Long, String> readGenres(ContentResolver cr) {
        HashMap<Long, String> map = new HashMap<Long, String>();
        Cursor g = null;
        try {
            g = cr.query(MediaStore.Audio.Genres.EXTERNAL_CONTENT_URI,
                    new String[]{MediaStore.Audio.Genres._ID, MediaStore.Audio.Genres.NAME}, null, null, null);
            if (g == null) return map;
            while (g.moveToNext()) {
                long gid = g.getLong(0);
                String name = clean(g.getString(1));
                if (name.length() == 0) continue;
                Cursor m = null;
                try {
                    m = cr.query(MediaStore.Audio.Genres.Members.getContentUri("external", gid),
                            new String[]{MediaStore.Audio.Genres.Members.AUDIO_ID}, null, null, null);
                    if (m == null) continue;
                    while (m.moveToNext()) {
                        Long id = Long.valueOf(m.getLong(0));
                        if (!map.containsKey(id)) map.put(id, name);
                    }
                } catch (RuntimeException ignored) {
                } finally {
                    if (m != null) m.close();
                }
            }
        } catch (RuntimeException ignored) {
            // סגנונות הם בונוס. בלעדיהם הספרייה עדיין תקינה.
        } finally {
            if (g != null) g.close();
        }
        return map;
    }

    // ---------------------------------------------------------------- טבלאות סיכום

    static void rebuildAggregates(SQLiteDatabase db, List<Storage.Root> roots) {
        String albumKey = "album || '|' || album_id";
        db.execSQL("DELETE FROM artists");
        db.execSQL("INSERT INTO artists SELECT artist, COUNT(*), COUNT(DISTINCT " + albumKey
                + "), SUM(duration) FROM songs GROUP BY artist");
        db.execSQL("DELETE FROM album_artists");
        db.execSQL("INSERT INTO album_artists SELECT album_artist, COUNT(*), COUNT(DISTINCT " + albumKey
                + "), SUM(duration) FROM songs GROUP BY album_artist");
        db.execSQL("DELETE FROM composers");
        db.execSQL("INSERT INTO composers SELECT composer, COUNT(*), COUNT(DISTINCT " + albumKey
                + "), SUM(duration) FROM songs GROUP BY composer");
        db.execSQL("DELETE FROM genres");
        db.execSQL("INSERT INTO genres SELECT genre, COUNT(*), SUM(duration) FROM songs GROUP BY genre");

        String who = "CASE WHEN album_artist <> '' THEN album_artist ELSE artist END";
        db.execSQL("DELETE FROM albums");
        db.execSQL("INSERT INTO albums(name, artist, various, album_id, song_count, duration, year) "
                + "SELECT album, MIN(" + who + "), CASE WHEN COUNT(DISTINCT " + who + ") > 1 THEN 1 ELSE 0 END, "
                + "album_id, COUNT(*), SUM(duration), MAX(year) FROM songs GROUP BY album, album_id");

        rebuildFolders(db, roots);
    }

    /** מערך לכל תיקייה: [0]=שירים ישירים, [1]=משך ישיר, [2]=סה"כ שירים, [3]=סה"כ משך, [4]=תתי תיקיות. */
    private static void rebuildFolders(SQLiteDatabase db, List<Storage.Root> roots) {
        HashMap<String, long[]> f = new HashMap<String, long[]>();
        Cursor fc = db.rawQuery("SELECT folder, COUNT(*), COALESCE(SUM(duration),0) FROM songs GROUP BY folder", null);
        try {
            while (fc.moveToNext()) {
                String p = fc.getString(0);
                if (p == null || p.length() == 0) continue;
                long cnt = fc.getLong(1);
                long dur = fc.getLong(2);
                long[] direct = entry(f, p);
                direct[0] += cnt;
                direct[1] += dur;
                String top = Storage.rootOf(roots, p);
                String q = p;
                while (q != null && q.length() > 0) {
                    long[] e = entry(f, q);
                    e[2] += cnt;
                    e[3] += dur;
                    if (top != null && q.equals(top)) break;
                    String par = parentOf(q);
                    if (par == null) break;
                    q = par;
                }
            }
        } finally {
            fc.close();
        }
        for (String k : f.keySet()) {
            String par = parentOf(k);
            if (par != null && f.containsKey(par)) f.get(par)[4]++;
        }
        db.execSQL("DELETE FROM folders");
        SQLiteStatement ins = db.compileStatement("INSERT INTO folders(path,parent,name,song_count,duration,"
                + "subfolder_count,total_songs,total_duration) VALUES(?,?,?,?,?,?,?,?)");
        for (Map.Entry<String, long[]> e : f.entrySet()) {
            String path = e.getKey();
            long[] v = e.getValue();
            String par = parentOf(path);
            ins.clearBindings();
            ins.bindString(1, path);
            ins.bindString(2, par != null && f.containsKey(par) ? par : "");
            ins.bindString(3, path.substring(path.lastIndexOf('/') + 1));
            ins.bindLong(4, v[0]);
            ins.bindLong(5, v[1]);
            ins.bindLong(6, v[4]);
            ins.bindLong(7, v[2]);
            ins.bindLong(8, v[3]);
            ins.executeInsert();
        }
    }

    private static long[] entry(HashMap<String, long[]> m, String k) {
        long[] v = m.get(k);
        if (v == null) {
            v = new long[5];
            m.put(k, v);
        }
        return v;
    }

    /** תיקיית האב. null כשהאב הוא השורש "/" (לא רוצים להכניס אותו לטבלה). */
    private static String parentOf(String p) {
        int i = p.lastIndexOf('/');
        if (i <= 0) return null;
        return p.substring(0, i);
    }

    // ---------------------------------------------------------------- סריקה עמוקה

    private static final HashSet<String> AUDIO_EXT = new HashSet<String>();

    static {
        String[] e = {"mp3", "m4a", "aac", "ogg", "oga", "opus", "wav", "flac", "wma", "mka"};
        for (String s : e) AUDIO_EXT.add(s);
    }

    /**
     * עוברת על האחסון, מוצאת קבצי שמע ש-MediaStore לא מכיר, ומבקשת מהמערכת לסרוק אותם.
     * חוסכת מקרה שבו קבצים הועתקו למכשיר והמערכת לא עדכנה את MediaStore.
     * מחזירה כמה קבצים נשלחו לסריקה.
     */
    static int deepScan(Context ctx, ScanSettings st, Sink sink) {
        ContentResolver cr = ctx.getContentResolver();
        HashSet<String> known = new HashSet<String>();
        Cursor c = null;
        try {
            c = cr.query(AUDIO, new String[]{MediaStore.Audio.Media.DATA}, null, null, null);
            while (c != null && c.moveToNext()) {
                String p = c.getString(0);
                if (p != null) known.add(p);
            }
        } catch (RuntimeException e) {
            return 0;
        } finally {
            if (c != null) c.close();
        }

        ArrayDeque<File> stack = new ArrayDeque<File>();
        if (st.includes.isEmpty()) {
            for (Storage.Root r : Storage.roots(ctx)) stack.push(r.dir);
        } else {
            for (String d : st.includes) stack.push(new File(d));
        }

        ArrayList<String> missing = new ArrayList<String>();
        int visited = 0;
        long lastReport = 0;
        while (!stack.isEmpty()) {
            File dir = stack.pop();
            String name = dir.getName();
            if (name.startsWith(".") && dir.getParentFile() != null) continue;
            File parent = dir.getParentFile();
            if (parent != null && parent.getName().equals("Android")
                    && (name.equals("data") || name.equals("obb"))) continue;
            if (!st.folderAllowed(dir.getAbsolutePath())) continue;

            File[] kids = dir.listFiles();
            if (kids == null) continue;
            boolean noMedia = false;
            for (File k : kids) {
                if (k.getName().equals(".nomedia")) {
                    noMedia = true;
                    break;
                }
            }
            if (noMedia) continue;

            for (File k : kids) {
                if (k.isDirectory()) {
                    stack.push(k);
                    continue;
                }
                visited++;
                String kn = k.getName();
                int dot = kn.lastIndexOf('.');
                if (dot < 0) continue;
                String ext = kn.substring(dot + 1).toLowerCase();
                if (!AUDIO_EXT.contains(ext)) continue;
                String p = k.getAbsolutePath();
                if (!known.contains(p)) missing.add(p);
            }
            long now = System.currentTimeMillis();
            if (now - lastReport > 150) {
                lastReport = now;
                sink.progress("מחפש קבצים שלא ב-MediaStore", visited, 0);
            }
        }

        for (int from = 0; from < missing.size(); from += 40) {
            int to = Math.min(missing.size(), from + 40);
            List<String> chunk = missing.subList(from, to);
            final CountDownLatch latch = new CountDownLatch(chunk.size());
            sink.progress("מבקש מהמערכת לסרוק", from, missing.size());
            MediaScannerConnection.scanFile(ctx, chunk.toArray(new String[chunk.size()]), null,
                    new MediaScannerConnection.OnScanCompletedListener() {
                        @Override public void onScanCompleted(String path, Uri uri) {
                            latch.countDown();
                        }
                    });
            try {
                latch.await(30, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        return missing.size();
    }

    // ---------------------------------------------------------------- עזרים

    private static String str(Cursor c, int idx) {
        if (idx < 0) return "";
        String s = c.getString(idx);
        return s == null ? "" : s;
    }

    private static long lng(Cursor c, int idx) {
        if (idx < 0 || c.isNull(idx)) return 0;
        return c.getLong(idx);
    }

    /** מנקה רווחים, ו-"<unknown>" של המערכת הופך למחרוזת ריקה. */
    private static String clean(String s) {
        if (s == null) return "";
        s = s.trim();
        if (s.equals("<unknown>")) return "";
        return s;
    }

    private static String stripExt(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot > 0 ? fileName.substring(0, dot) : fileName;
    }
}