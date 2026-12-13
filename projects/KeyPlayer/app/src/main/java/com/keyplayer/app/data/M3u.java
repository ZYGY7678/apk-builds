package com.keyplayer.app.data;

import com.keyplayer.app.util.Storage;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URLDecoder;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

/**
 * שלב 9: קריאה וכתיבה של רשימות M3U / M3U8 ("רשימות חיצוניות"). אין כאן גישה למסד ול-UI.
 *
 * קריאה: זיהוי קידוד (UTF-8 קודם; אם הקובץ לא UTF-8 תקין: windows-1255, ואחרת ISO-8859-1), שורות הערה
 * (#EXTINF...) מדולגות, נתיבים יחסיים נפתרים לפי תיקיית הקובץ, "file://" ו-%XX מפוענחים, נתיבי ווינדוס
 * (C:\Music\a.mp3) נקראים כנתיב רגיל. כתובות רשת (http...) לא נתמכות.
 * התאמה לספרייה: נתיב מדויק, כינויי האחסון הפנימי (/sdcard, /storage/emulated/0...), ואחרון חביב שם קובץ
 * (רק אם הוא ייחודי בספרייה, או שלפחות שני החלקים האחרונים של הנתיב זהים).
 * כתיבה: UTF-8, #EXTM3U ו-#EXTINF לכל שיר. נתיב יחסי לתיקיית הקובץ כשהשיר באותו אחסון, אחרת מוחלט.
 */
public final class M3u {
    private M3u() {}

    private static final int MAX_BYTES = 8 * 1024 * 1024;
    private static final int MAX_DEPTH = 8;

    /** קובץ M3U שנמצא באחסון, עם מספר הרצועות שבו. */
    public static final class Found {
        public final File file;
        public final int tracks;

        Found(File file, int tracks) {
            this.file = file;
            this.tracks = tracks;
        }
    }

    public static boolean isPlaylistFile(String name) {
        String n = name.toLowerCase(Locale.US);
        return n.endsWith(".m3u") || n.endsWith(".m3u8");
    }

    /** שם הרשימה מתוך שם הקובץ: בלי סיומת. */
    public static String nameOf(File f) {
        String n = f.getName();
        int dot = n.lastIndexOf('.');
        return dot > 0 ? n.substring(0, dot) : n;
    }

    // ---------------------------------------------------------------- קריאה

    /** כל הרצועות בקובץ (שורות שאינן הערה), כפי שכתובות. */
    public static List<String> readEntries(File f) throws IOException {
        return parse(decode(readBytes(f)));
    }

    static byte[] readBytes(File f) throws IOException {
        if (f.length() > MAX_BYTES) throw new IOException("הקובץ גדול מדי");
        InputStream in = new FileInputStream(f);
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream((int) Math.max(f.length(), 32));
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                bos.write(buf, 0, n);
                if (bos.size() > MAX_BYTES) throw new IOException("הקובץ גדול מדי");
            }
            return bos.toByteArray();
        } finally {
            try {
                in.close();
            } catch (IOException ignored) {
            }
        }
    }

    public static String decode(byte[] data) {
        int off = 0;
        if (data.length >= 3 && (data[0] & 0xFF) == 0xEF && (data[1] & 0xFF) == 0xBB && (data[2] & 0xFF) == 0xBF) {
            off = 3;
        } else if (data.length >= 2 && (data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xFE) {
            return new String(data, 2, data.length - 2, Charset.forName("UTF-16LE"));
        } else if (data.length >= 2 && (data[0] & 0xFF) == 0xFE && (data[1] & 0xFF) == 0xFF) {
            return new String(data, 2, data.length - 2, Charset.forName("UTF-16BE"));
        }
        try {
            return Charset.forName("UTF-8").newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(data, off, data.length - off)).toString();
        } catch (CharacterCodingException e) {
            String cs = Charset.isSupported("windows-1255") ? "windows-1255" : "ISO-8859-1";
            return new String(data, off, data.length - off, Charset.forName(cs));
        }
    }

    static List<String> parse(String text) {
        ArrayList<String> out = new ArrayList<String>();
        for (String line : text.split("\r\n|\r|\n")) {
            String t = line.trim();
            if (t.length() == 0 || t.charAt(0) == '#') continue;
            out.add(t);
        }
        return out;
    }

    /**
     * הופך שורת רצועה לנתיב מוחלט מנורמל, או null אם אינה קובץ מקומי (http וכד').
     * baseDir = התיקייה של קובץ ה-M3U (לנתיבים יחסיים).
     */
    public static String resolve(String entry, String baseDir) {
        String e = entry.trim();
        if (e.length() == 0) return null;
        if (e.toLowerCase(Locale.US).startsWith("file://")) {
            e = e.substring(7);
            if (e.startsWith("localhost/")) e = e.substring(9);
            e = urlDecode(e);
        } else if (e.indexOf("://") > 0) {
            return null;
        }
        e = e.replace('\\', '/');
        // כונן ווינדוס: C:/Music/a.mp3 -> /Music/a.mp3 (ההתאמה תיפול לשם הקובץ)
        if (e.length() >= 2 && e.charAt(1) == ':' && Character.isLetter(e.charAt(0))) e = e.substring(2);
        String full = e.startsWith("/") ? e : baseDir + "/" + e;
        return normalize(full);
    }

    private static String urlDecode(String s) {
        if (s.indexOf('%') < 0) return s;
        try {
            return URLDecoder.decode(s.replace("+", "%2B"), "UTF-8");
        } catch (Exception ex) {
            return s;
        }
    }

    /** מסיר "." ו-".." וסלשים כפולים. תמיד מתחיל ב-"/". */
    public static String normalize(String path) {
        ArrayList<String> out = new ArrayList<String>();
        for (String p : path.split("/")) {
            if (p.length() == 0 || p.equals(".")) continue;
            if (p.equals("..")) {
                if (!out.isEmpty()) out.remove(out.size() - 1);
                continue;
            }
            out.add(p);
        }
        if (out.isEmpty()) return "/";
        StringBuilder sb = new StringBuilder();
        for (String p : out) sb.append('/').append(p);
        return sb.toString();
    }

    // ---------------------------------------------------------------- התאמה לספרייה

    /** אינדקס שירי הספרייה לפי נתיב ולפי שם קובץ. */
    public static final class Index {
        private static final class Ref {
            final long id;
            final String path;

            Ref(long id, String path) {
                this.id = id;
                this.path = path;
            }
        }

        private static final String[] ALIASES = {
                "/sdcard/", "/mnt/sdcard/", "/storage/sdcard0/", "/storage/emulated/0/",
                "/storage/emulated/legacy/", "/storage/self/primary/", "/mnt/shell/emulated/0/", "/sdcard0/"};

        private final HashMap<String, Long> byPath = new HashMap<String, Long>();
        private final HashMap<String, ArrayList<Ref>> byName = new HashMap<String, ArrayList<Ref>>();
        private final List<String> roots;

        /** roots = נתיבי שורש האחסונים (לכינויים של האחסון הפנימי). */
        public Index(List<String> roots) {
            this.roots = roots;
        }

        public void add(long id, String path) {
            byPath.put(path, Long.valueOf(id));
            String name = path.substring(path.lastIndexOf('/') + 1).toLowerCase(Locale.getDefault());
            ArrayList<Ref> l = byName.get(name);
            if (l == null) {
                l = new ArrayList<Ref>(1);
                byName.put(name, l);
            }
            l.add(new Ref(id, path));
        }

        /** מזהה השיר שמתאים לנתיב המנורמל, או null. */
        public Long find(String p) {
            Long id = byPath.get(p);
            if (id != null) return id;
            for (String a : ALIASES) {
                if (!p.startsWith(a)) continue;
                String tail = p.substring(a.length());
                for (String r : roots) {
                    id = byPath.get(r + "/" + tail);
                    if (id != null) return id;
                }
            }
            String name = p.substring(p.lastIndexOf('/') + 1).toLowerCase(Locale.getDefault());
            ArrayList<Ref> c = byName.get(name);
            if (c == null || c.isEmpty()) return null;
            if (c.size() == 1) return Long.valueOf(c.get(0).id);
            Ref best = null;
            int bestScore = 0;
            boolean tie = false;
            for (Ref r : c) {
                int s = commonTailSegments(p, r.path);
                if (s > bestScore) {
                    best = r;
                    bestScore = s;
                    tie = false;
                } else if (s == bestScore) {
                    tie = true;
                }
            }
            if (best == null || bestScore < 2 || tie) return null;
            return Long.valueOf(best.id);
        }
    }

    /** כמה חלקי נתיב אחרונים זהים (שם הקובץ, אחריו שם התיקייה וכו'), בלי רגישות לאותיות. */
    static int commonTailSegments(String a, String b) {
        String[] x = a.split("/");
        String[] y = b.split("/");
        int n = 0;
        while (n < x.length && n < y.length
                && x[x.length - 1 - n].equalsIgnoreCase(y[y.length - 1 - n])) n++;
        return n;
    }

    /** תוצאת פענוח: מזהי שירים בסדר הקובץ (בלי כפילויות), וספירת מה שלא נמצא. */
    public static final class Resolved {
        public final ArrayList<Long> ids = new ArrayList<Long>();
        public int missing, duplicates;
    }

    public static Resolved match(List<String> entries, String baseDir, Index index) {
        Resolved r = new Resolved();
        java.util.HashSet<Long> seen = new java.util.HashSet<Long>();
        for (String e : entries) {
            String p = resolve(e, baseDir);
            Long id = p == null ? null : index.find(p);
            if (id == null) {
                r.missing++;
            } else if (!seen.add(id)) {
                r.duplicates++;
            } else {
                r.ids.add(id);
            }
        }
        return r;
    }

    // ---------------------------------------------------------------- כתיבה

    /** שם קובץ בטוח (בלי תווים אסורים). לעולם לא ריק. */
    public static String safeFileName(String name) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (c < 32 || "\\/:*?\"<>|".indexOf(c) >= 0) sb.append('_');
            else sb.append(c);
        }
        String s = sb.toString().trim();
        while (s.endsWith(".")) s = s.substring(0, s.length() - 1).trim();
        return s.length() == 0 ? "playlist" : s;
    }

    /** נתיב יחסי מתיקייה (fromDir) אל קובץ (target). שניהם מוחלטים ומנורמלים. */
    public static String relative(String fromDir, String target) {
        String[] a = segs(fromDir);
        String[] b = segs(target);
        int i = 0;
        while (i < a.length && i < b.length - 1 && a[i].equals(b[i])) i++;
        StringBuilder sb = new StringBuilder();
        for (int k = i; k < a.length; k++) sb.append("../");
        for (int k = i; k < b.length; k++) {
            if (k > i) sb.append('/');
            sb.append(b[k]);
        }
        return sb.toString();
    }

    private static String[] segs(String p) {
        ArrayList<String> out = new ArrayList<String>();
        for (String s : p.split("/")) {
            if (s.length() > 0) out.add(s);
        }
        return out.toArray(new String[out.size()]);
    }

    /** תוכן קובץ ה-M3U. */
    public static String build(List<Song> songs, String fromDir, String fromRoot, List<Storage.Root> roots) {
        StringBuilder sb = new StringBuilder("#EXTM3U\n");
        for (Song s : songs) {
            String title = oneLine(s.displayTitle());
            String artist = oneLine(s.artist);
            sb.append("#EXTINF:").append(Math.round(s.durationMs / 1000f)).append(',')
                    .append(artist.length() > 0 ? artist + " - " + title : title).append('\n');
            String p = s.path;
            if (fromRoot != null && fromRoot.equals(Storage.rootOf(roots, p))) {
                p = relative(fromDir, normalize(p));
            }
            sb.append(p).append('\n');
        }
        return sb.toString();
    }

    private static String oneLine(String s) {
        return s.replace('\r', ' ').replace('\n', ' ').trim();
    }

    /** כותב את הקובץ (UTF-8, בלי BOM). יוצר את התיקייה אם חסרה. */
    public static void write(File out, List<Song> songs, List<Storage.Root> roots) throws IOException {
        File dir = out.getParentFile();
        if (dir != null && !dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory()) {
            throw new IOException("לא ניתן ליצור את התיקייה");
        }
        String fromDir = normalize(dir == null ? "/" : dir.getAbsolutePath());
        String text = build(songs, fromDir, Storage.rootOf(roots, fromDir), roots);
        FileOutputStream os = new FileOutputStream(out);
        try {
            os.write(text.getBytes(Charset.forName("UTF-8")));
        } finally {
            try {
                os.close();
            } catch (IOException ignored) {
            }
        }
    }

    // ---------------------------------------------------------------- חיפוש קבצים באחסון

    private static final class Node {
        final File dir;
        final int depth;

        Node(File dir, int depth) {
            this.dir = dir;
            this.depth = depth;
        }
    }

    /**
     * מחפש קבצי M3U/M3U8 תחת שורשי האחסון (עומק עד 8, בלי תיקיות נסתרות ובלי Android/ בשורש).
     * רץ בתהליכון רקע. מוגבל ל-maxFiles תוצאות, ממוין לפי שם.
     */
    public static List<Found> find(List<File> roots, int maxFiles) {
        ArrayList<Found> out = new ArrayList<Found>();
        ArrayList<Node> stack = new ArrayList<Node>();
        for (File r : roots) stack.add(new Node(r, 0));
        while (!stack.isEmpty() && out.size() < maxFiles) {
            Node n = stack.remove(stack.size() - 1);
            File[] kids = n.dir.listFiles();
            if (kids == null) continue;
            for (File k : kids) {
                String name = k.getName();
                if (name.startsWith(".")) continue;
                if (k.isDirectory()) {
                    if (n.depth >= MAX_DEPTH) continue;
                    if (n.depth == 0 && name.equals("Android")) continue;
                    stack.add(new Node(k, n.depth + 1));
                } else if (isPlaylistFile(name) && k.length() <= MAX_BYTES) {
                    try {
                        out.add(new Found(k, readEntries(k).size()));
                    } catch (IOException ignored) {
                    } catch (RuntimeException ignored) {
                    }
                    if (out.size() >= maxFiles) break;
                }
            }
        }
        final Collator col = Collator.getInstance();
        Collections.sort(out, new Comparator<Found>() {
            @Override public int compare(Found a, Found b) {
                int r = col.compare(nameOf(a.file), nameOf(b.file));
                return r != 0 ? r : a.file.getAbsolutePath().compareTo(b.file.getAbsolutePath());
            }
        });
        return out;
    }
}
