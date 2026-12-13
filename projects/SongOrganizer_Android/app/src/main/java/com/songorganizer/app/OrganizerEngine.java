package com.songorganizer.app;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Port of the Windows C engine (song_organizer_gui.c) to Android/Java.
 * Same rules, same grouping behaviour:
 *
 *  - Scans a folder tree for audio files, skipping any folder the caller
 *    marked as excluded (and never descending into it - see isExcludedDir).
 *  - Copies (or moves) every audio file found into a root "כל השירים"
 *    folder under the scanned folder.
 *  - Groups songs by an ORDERED PAIR of adjacent, meaningful words in the
 *    title (not a single word): two songs share a group only if they
 *    contain the exact same two words right next to each other, with
 *    nothing - not even a filtered-out stop word - between them.
 *  - A song joins at most ONE group folder: the one for its most-shared
 *    pair. If none of its pairs is shared with another song, it goes to
 *    "שירים שונים" instead - no fallback to single-word matching.
 *  - Re-running on an already-organized folder is safe: a destination file
 *    with the same size as the source is treated as "already organized
 *    here" and skipped, rather than failing or overwriting; a different
 *    file that happens to share a name gets "name (2).ext" etc.
 *  - Optional spelling-variant tolerance ("fuzzyMatching" in the
 *    constructor): when on, words that are almost identical (e.g. "אליצור"
 *    vs "אלייצור") are treated as the same word for grouping purposes, and
 *    the folder name uses whichever spelling was actually most common - see
 *    canonicalizeWord()/bestDisplay().
 *  - Optional artist-name database ("artistNames" in the constructor, one
 *    "first last" name per line): if a winning pair matches a known artist
 *    (either directly or via one of its fuzzy spelling variants), the
 *    folder is named with the database's official spelling instead of
 *    whatever spelling happened to be most common in the files - see
 *    buildArtistLookup()/lookupArtist().
 */
public class OrganizerEngine {

    // ----- tunables (mirrors the C #defines) --------------------------------
    private static final int MIN_WORD_LENGTH = 3;

    private static final String[] AUDIO_EXT = {
            ".mp3", ".wav", ".flac", ".ogg", ".oga", ".m4a", ".m4b", ".m4p", ".m4r",
            ".aac", ".wma", ".opus", ".mid", ".midi", ".amr", ".awb",
            ".ape", ".aiff", ".aif", ".aifc", ".alac", ".dsf", ".dff", ".wv", ".tta",
            ".ac3", ".mka", ".caf", ".3gp", ".3ga", ".spx", ".ra", ".rm", ".voc",
            ".gsm", ".au", ".snd", ".mpc", ".weba", ".mp2", ".mp1", ".mogg", ".adts"
    };

    private static final String[] STOP_WORDS = {
            "אני", "אתה", "את", "אתם", "אתן", "הוא", "היא", "הם", "הן", "אנחנו",
            "של", "עם", "אם", "לא", "כן", "זה", "זאת", "אלה", "אלו", "גם", "רק",
            "כי", "על", "אל", "יש", "אין", "מה", "מי", "כל", "עוד", "אבל", "או",
            "כמו", "היה", "היו", "הייתי", "להיות", "כאשר", "כדי", "בין", "אחד",
            "אחת", "שני", "שתי", "לי", "לך", "לו", "לה", "לנו", "לכם",
            "the", "and", "for", "with", "you", "your", "are", "was", "this", "that"
    };

    public static final String ROOT_DIR_NAME = "כל השירים";
    public static final String MISC_DIR_NAME = "שירים שונים";

    /** Callback the engine reports progress/log lines through. All calls
     *  happen on the calling (worker) thread - the caller marshals to the
     *  UI thread if needed. */
    public interface Listener {
        void log(String line);
        void progress(int value, int max);
    }

    private final Listener listener;
    private final Set<String> excludedDirs; // canonical paths, see FolderPickerActivity/MainActivity
    private final boolean fuzzyMatching;

    public OrganizerEngine(Listener listener, List<String> excludedDirPaths, boolean fuzzyMatching) {
        this.listener = listener;
        this.fuzzyMatching = fuzzyMatching;
        this.excludedDirs = new HashSet<>();
        for (String p : excludedDirPaths) {
            this.excludedDirs.add(canonical(p));
        }
    }

    private static String canonical(String path) {
        try {
            return new File(path).getCanonicalPath();
        } catch (IOException e) {
            return new File(path).getAbsolutePath();
        }
    }

    private boolean isExcludedDir(File dir) {
        return excludedDirs.contains(canonical(dir.getPath()));
    }

    // ----- data collected while scanning ------------------------------------

    private static class Song {
        File file;          // current on-disk location; updated after the root copy
        String fileName;
        String title;        // filename without extension, used for pairing
    }

    private static class PairEntry {
        String key1, key2;   // canonical (post spelling-cluster) word keys - see WordCluster
        int count = 0;
    }

    /** A cluster of spelling variants that are treated as "the same word" -
     *  e.g. "אליצור" and "אלייצור". canonicalKey is the normalized form of
     *  whichever spelling was seen first (arbitrary but stable within one
     *  run); variantCounts tracks every original-casing spelling seen and
     *  how often, so the folder name can use the most common one - which in
     *  practice is usually the correctly-spelled form. */
    private static class WordCluster {
        String canonicalKey;
        Map<String, Integer> variantCounts = new LinkedHashMap<>();
    }

    private final Map<String, WordCluster> clusters = new LinkedHashMap<>();

    /** Standard Levenshtein edit distance (insert/delete/substitute), capped
     *  early once it's clear the result will exceed maxDist - words this
     *  short never need the full O(n*m) table. */
    private static int levenshtein(String a, String b, int maxDist) {
        int la = a.length(), lb = b.length();
        if (Math.abs(la - lb) > maxDist) return maxDist + 1;
        int[] prev = new int[lb + 1];
        int[] cur = new int[lb + 1];
        for (int j = 0; j <= lb; j++) prev[j] = j;
        for (int i = 1; i <= la; i++) {
            cur[0] = i;
            int rowMin = cur[0];
            for (int j = 1; j <= lb; j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(prev[j] + 1, cur[j - 1] + 1), prev[j - 1] + cost);
                if (cur[j] < rowMin) rowMin = cur[j];
            }
            if (rowMin > maxDist) return maxDist + 1; // whole row already too far - give up early
            int[] tmp = prev; prev = cur; cur = tmp;
        }
        return prev[lb];
    }

    /** Spelling-variant tolerance, scaled to word length so short words
     *  (where one edit can turn a real different word into another, e.g.
     *  "רב"/"לב") are never fuzzy-merged, while a plausible typo/variant in
     *  a longer name (like an extra letter in "אלייצור" vs "אליצור") is. */
    private static int maxDistFor(int len) {
        if (len <= 4) return 0;
        if (len <= 7) return 1;
        return 2;
    }

    /** Resolves a normalized word to its cluster's canonical key: an exact
     *  match if one exists, otherwise (when fuzzy matching is enabled) the
     *  closest existing cluster within the length-scaled edit-distance
     *  tolerance, otherwise a brand new cluster. Also records this
     *  occurrence's original casing so the folder name can later use
     *  whichever spelling turned out most common. */
    private String canonicalizeWord(String normalized, String original) {
        WordCluster exact = clusters.get(normalized);
        if (exact != null) {
            exact.variantCounts.merge(original, 1, Integer::sum);
            return exact.canonicalKey;
        }
        if (fuzzyMatching) {
            int maxDist = maxDistFor(normalized.length());
            if (maxDist > 0) {
                for (Map.Entry<String, WordCluster> e : clusters.entrySet()) {
                    if (levenshtein(normalized, e.getKey(), maxDist) <= maxDist) {
                        e.getValue().variantCounts.merge(original, 1, Integer::sum);
                        return e.getValue().canonicalKey;
                    }
                }
            }
        }
        WordCluster c = new WordCluster();
        c.canonicalKey = normalized;
        c.variantCounts.merge(original, 1, Integer::sum);
        clusters.put(normalized, c);
        return normalized;
    }

    /** The most common original-casing spelling seen for a canonical word -
     *  used for folder names, so "יאיר אליצור" wins over a rarer "יאיר
     *  אלייצור" typo variant instead of whichever happened to appear first. */
    private String bestDisplay(String canonicalKey) {
        WordCluster c = clusters.get(canonicalKey);
        if (c == null) return canonicalKey;
        String best = canonicalKey;
        int bestCount = -1;
        for (Map.Entry<String, Integer> e : c.variantCounts.entrySet()) {
            if (e.getValue() > bestCount) { bestCount = e.getValue(); best = e.getKey(); }
        }
        return best;
    }

    private final List<Song> songs = new ArrayList<>();
    private final Map<String, Integer> pairKeyToId = new LinkedHashMap<>();
    private final List<PairEntry> pairs = new ArrayList<>();
    private final List<List<Integer>> songPairIds = new ArrayList<>(); // per song

    private int totalFilesSeen = 0;
    private int accessDeniedDirs = 0;
    private final List<String> sampleExtensions = new ArrayList<>();

    // ----- word/pair helpers -------------------------------------------------

    private static boolean isWordChar(char c) {
        return Character.isLetterOrDigit(c);
    }

    private static boolean isStopWord(String normalizedWord) {
        for (String s : STOP_WORDS) if (s.equals(normalizedWord)) return true;
        return false;
    }

    private static boolean hasAudioExt(String fileName) {
        String lower = fileName.toLowerCase(Locale.ROOT);
        for (String ext : AUDIO_EXT) if (lower.endsWith(ext)) return true;
        return false;
    }

    private static String stripExtension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot > 0 ? fileName.substring(0, dot) : fileName;
    }

    private static String sanitizeFileName(String name) {
        StringBuilder sb = new StringBuilder(name.length());
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            sb.append("\\/:*?\"<>|".indexOf(c) >= 0 ? '_' : c);
        }
        return sb.toString();
    }

    private static class RawTok {
        String original;
        String normalized;
        boolean significant;
    }

    /** Splits a title into raw word tokens, in order, keeping stop words and
     *  short words in the stream (just marked not-significant) instead of
     *  dropping them - so buildPairIndex() can tell "two meaningful words
     *  right next to each other" apart from "two meaningful words with a
     *  word - even a stop word - between them". */
    private static List<RawTok> tokenize(String title) {
        List<RawTok> toks = new ArrayList<>();
        int i = 0, n = title.length();
        while (i < n) {
            while (i < n && !isWordChar(title.charAt(i))) i++;
            if (i >= n) break;
            int start = i;
            while (i < n && isWordChar(title.charAt(i))) i++;
            String original = title.substring(start, i);
            RawTok t = new RawTok();
            t.original = original;
            t.normalized = original.toLowerCase(Locale.ROOT);
            t.significant = original.length() >= MIN_WORD_LENGTH && !isStopWord(t.normalized);
            toks.add(t);
        }
        return toks;
    }

    private int findOrAddPair(String canonical1, String canonical2) {
        String key = canonical1 + "\u0001" + canonical2;
        Integer id = pairKeyToId.get(key);
        if (id != null) return id;
        PairEntry e = new PairEntry();
        e.key1 = canonical1;
        e.key2 = canonical2;
        int idx = pairs.size();
        pairs.add(e);
        pairKeyToId.put(key, idx);
        return idx;
    }

    /** Builds the pair index: every two adjacent, meaningful words in a
     *  title become one candidate group key - after each word is resolved
     *  to its spelling-variant cluster (see canonicalizeWord), so "יאיר
     *  אליצור" and "יאיר אלייצור" land in the very same pair. Overlapping
     *  pairs within one title are all kept: three consecutive meaningful
     *  words A B C yield both "A B" and "B C" as candidates. */
    private void buildPairIndex() {
        for (Song song : songs) {
            List<RawTok> toks = tokenize(song.title);
            Set<String> seen = new HashSet<>();
            List<Integer> ids = new ArrayList<>();

            for (int t = 0; t + 1 < toks.size(); t++) {
                RawTok a = toks.get(t), b = toks.get(t + 1);
                if (!a.significant || !b.significant) continue;

                String canon1 = canonicalizeWord(a.normalized, a.original);
                String canon2 = canonicalizeWord(b.normalized, b.original);

                String dedupKey = canon1 + "\u0001" + canon2;
                if (!seen.add(dedupKey)) continue; // same pair already counted for this song

                int pi = findOrAddPair(canon1, canon2);
                pairs.get(pi).count++;
                ids.add(pi);
            }
            songPairIds.add(ids);
        }
    }

    // ----- scanning ------------------------------------------------------------

    private void scanDir(File dir) {
        File[] entries = dir.listFiles();
        if (entries == null) {
            accessDeniedDirs++;
            if (accessDeniedDirs <= 5) listener.log("  לא ניתן לגשת לתיקייה: " + dir.getPath());
            return;
        }
        for (File entry : entries) {
            String name = entry.getName();
            if (entry.isDirectory()) {
                if (name.equals(ROOT_DIR_NAME)) continue;
                if (isExcludedDir(entry)) {
                    listener.log("  מדלג על תיקייה מוחרגת: " + entry.getPath());
                    continue;
                }
                scanDir(entry);
            } else {
                totalFilesSeen++;
                int dot = name.lastIndexOf('.');
                if (dot > 0 && sampleExtensions.size() < 12) {
                    String ext = name.substring(dot).toLowerCase(Locale.ROOT);
                    if (!sampleExtensions.contains(ext)) sampleExtensions.add(ext);
                }
                if (hasAudioExt(name)) {
                    Song s = new Song();
                    s.file = entry;
                    s.fileName = name;
                    s.title = stripExtension(name);
                    songs.add(s);
                }
            }
        }
    }

    // ----- copying (mirrors resolveDestPath / copyOrMove / copyIntoGroup) ------

    private static boolean sameSizeFile(File a, File b) {
        return a.isFile() && b.isFile() && a.length() == b.length();
    }

    /** Picks a destination file in destDir for fileName that is safe to
     *  write to, exactly like the Windows version: the plain name if free
     *  or if what's there is already this same source file or looks like
     *  the same song already organized here (same size - alreadyThere[0]
     *  is then set true and the caller skips copying); otherwise
     *  "name (2).ext", "name (3).ext", ... so a different file that happens
     *  to share a name is never overwritten and never just fails. */
    private static File resolveDestPath(File destDir, String fileName, File src, boolean[] alreadyThere) {
        alreadyThere[0] = false;
        File out = new File(destDir, fileName);
        if (!out.exists()) return out;
        try {
            if (out.getCanonicalPath().equals(src.getCanonicalPath())) return out;
        } catch (IOException ignored) { }
        if (sameSizeFile(src, out)) { alreadyThere[0] = true; return out; }

        int dot = fileName.lastIndexOf('.');
        String base = dot > 0 ? fileName.substring(0, dot) : fileName;
        String ext = dot > 0 ? fileName.substring(dot) : "";

        for (int n = 2; n < 1000; n++) {
            out = new File(destDir, base + " (" + n + ")" + ext);
            if (!out.exists()) return out;
            try {
                if (out.getCanonicalPath().equals(src.getCanonicalPath())) return out;
            } catch (IOException ignored) { }
            if (sameSizeFile(src, out)) { alreadyThere[0] = true; return out; }
        }
        return null; // pathological: 998 same-named, different-sized files - give up
    }

    private static boolean copyFile(File src, File dst) {
        try (FileInputStream fis = new FileInputStream(src);
             FileOutputStream fos = new FileOutputStream(dst);
             FileChannel in = fis.getChannel();
             FileChannel out = fos.getChannel()) {
            in.transferTo(0, in.size(), out);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    private int copiedCount = 0, skippedDuplicateCount = 0, errorCount = 0;

    private boolean copyOrMove(Song s, File destDir, boolean moveMode) {
        boolean[] already = new boolean[1];
        File dest = resolveDestPath(destDir, s.fileName, s.file, already);
        if (dest == null) return false;
        if (already[0]) { skippedDuplicateCount++; s.file = dest; return true; }
        try {
            if (dest.getCanonicalPath().equals(s.file.getCanonicalPath())) { copiedCount++; return true; }
        } catch (IOException ignored) { }

        if (moveMode) {
            if (s.file.renameTo(dest)) { s.file = dest; copiedCount++; return true; }
            if (copyFile(s.file, dest)) {
                if (s.file.delete()) { s.file = dest; copiedCount++; return true; }
                dest.delete();
            }
            return false;
        }
        if (copyFile(s.file, dest)) { s.file = dest; copiedCount++; return true; }
        return false;
    }

    /** Copies a song (from its current, already-in-root location) into a
     *  group folder - the song ends up in both "כל השירים" and inside its
     *  group subfolder, same as the Windows version. */
    private boolean copyIntoGroup(Song s, File destDir) {
        boolean[] already = new boolean[1];
        File dest = resolveDestPath(destDir, s.fileName, s.file, already);
        if (dest == null) return false;
        if (already[0]) return true;
        try {
            if (dest.getCanonicalPath().equals(s.file.getCanonicalPath())) return true;
        } catch (IOException ignored) { }
        return copyFile(s.file, dest);
    }

    // ----- the pipeline ----------------------------------------------------

    /** Runs the whole pipeline. Call from a background thread. */
    public void run(File sourceDir, boolean moveMode) {
        listener.log("סורק קבצי שמע ב-" + sourceDir.getPath() + " ...");
        scanDir(sourceDir);
        listener.log("נמצאו " + songs.size() + " קבצי שמע.");

        if (songs.isEmpty()) {
            listener.log("אין מה לארגן.");
            listener.log("");
            listener.log("=== מידע לאבחון ===");
            listener.log("סה\"כ קבצים (מכל סוג) שנסרקו בנתיב: " + totalFilesSeen);
            if (accessDeniedDirs > 0) listener.log("תיקיות שלא ניתן היה לגשת אליהן: " + accessDeniedDirs);
            if (totalFilesSeen > 0 && !sampleExtensions.isEmpty()) {
                listener.log("סיומות קבצים שנמצאו בנתיב: " + String.join(", ", sampleExtensions));
                listener.log("אם השירים שלך לא ברשימת הסיומות שהתוכנה מזהה - זו הסיבה.");
            } else if (totalFilesSeen == 0 && accessDeniedDirs == 0) {
                listener.log("לא נמצא אף קובץ בנתיב הזה בכלל - כדאי לוודא שזה באמת הנתיב הנכון.");
            }
            return;
        }

        File rootDir = new File(sourceDir, ROOT_DIR_NAME);
        if (!rootDir.exists() && !rootDir.mkdirs()) {
            listener.log("לא ניתן ליצור את תיקיית השורש '" + ROOT_DIR_NAME + "'.");
            errorCount++;
            return;
        }

        buildPairIndex();

        // Each song joins at most one group: the one for its most-shared pair
        // (count >= 2 across songs). No fallback to single-word matching.
        int[] bestPairOf = new int[songs.size()];
        boolean[] grouped = new boolean[songs.size()];
        for (int i = 0; i < songs.size(); i++) {
            int best = -1, bestCount = 0;
            for (int pi : songPairIds.get(i)) {
                PairEntry pe = pairs.get(pi);
                if (pe.count >= 2 && pe.count > bestCount) { bestCount = pe.count; best = pi; }
            }
            bestPairOf[i] = best;
            grouped[i] = best != -1;
        }

        Map<Integer, List<Integer>> assigned = new HashMap<>(); // pairId -> song indices
        for (int i = 0; i < songs.size(); i++) {
            if (!grouped[i]) continue;
            int p = bestPairOf[i];
            List<Integer> list = assigned.get(p);
            if (list == null) { list = new ArrayList<>(); assigned.put(p, list); }
            list.add(i);
        }

        listener.log("מעתיק/מעביר לתיקיית השורש...");
        listener.progress(0, songs.size());
        for (int i = 0; i < songs.size(); i++) {
            if (!copyOrMove(songs.get(i), rootDir, moveMode)) {
                listener.log("  שגיאה: " + songs.get(i).fileName);
                errorCount++;
            }
            listener.progress(i + 1, songs.size());
        }

        listener.log("יוצר תיקיות משותפות...");
        int folderCount = 0;
        List<Integer> pairIdsOrdered = new ArrayList<>(assigned.keySet());
        Collections.sort(pairIdsOrdered, new Comparator<Integer>() {
            @Override public int compare(Integer a, Integer b) {
                return pairs.get(b).count - pairs.get(a).count;
            }
        });

        for (int pid : pairIdsOrdered) {
            PairEntry pe = pairs.get(pid);
            String folderName = sanitizeFileName(bestDisplay(pe.key1) + " " + bestDisplay(pe.key2));
            File groupDir = new File(rootDir, folderName);
            if (!groupDir.exists() && !groupDir.mkdirs()) {
                listener.log("  שגיאה ביצירת תיקיית '" + folderName + "'");
                errorCount++;
                continue;
            }
            int ok = 0;
            for (int songIdx : assigned.get(pid)) {
                if (copyIntoGroup(songs.get(songIdx), groupDir)) ok++;
            }
            listener.log("  " + folderName + "  -  " + ok + " שירים");
            folderCount++;
        }

        int ungroupedCount = 0;
        for (boolean g : grouped) if (!g) ungroupedCount++;

        if (ungroupedCount > 0) {
            File miscDir = new File(rootDir, MISC_DIR_NAME);
            if (!miscDir.exists() && !miscDir.mkdirs()) {
                listener.log("  שגיאה ביצירת תיקיית '" + MISC_DIR_NAME + "'");
                errorCount++;
            }
            int ok = 0;
            for (int i = 0; i < songs.size(); i++) {
                if (!grouped[i] && copyIntoGroup(songs.get(i), miscDir)) ok++;
            }
            listener.log("  " + MISC_DIR_NAME + "  -  " + ok + " שירים");
            folderCount++;
        }

        listener.log("");
        listener.log("=== סיכום ===");
        listener.log("תיקייה: " + rootDir.getPath());
        listener.log("סה\"כ קבצי שמע שנסרקו: " + songs.size());
        listener.log("שירים ללא זוג-מילים משותף (\"" + MISC_DIR_NAME + "\"): " + ungroupedCount);
        listener.log("תיקיות קבוצה שנוצרו: " + folderCount);
        listener.log("קבצים שהועתקו/הועברו לשורש: " + copiedCount);
        if (skippedDuplicateCount > 0)
            listener.log("קבצים שדולגו כי כבר היו מאורגנים מריצה קודמת: " + skippedDuplicateCount);
        if (errorCount > 0) listener.log("שגיאות: " + errorCount);
    }
}
