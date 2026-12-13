package com.offline.audiostudio.engine;

import com.offline.audiostudio.dsp.PcmFile;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** פרויקט: מקורות שמע, רשימת עריכה (EDL) עם ביטול/חזרה, והקלטות Overdub. */
public final class Project {

    /** מקור שמע מפוענח (ואופציונלית – מופרד ל-4 ערוצים). */
    public static final class Source {
        public final String name;
        public final String path;
        public final PcmFile mix;
        public volatile PcmFile[] stems; // null = לא הופרד
        public final boolean mono;
        public final byte[] peaks;       // שיא לכל PEAK_BLOCK פריימים (0..127)

        public Source(String name, String path, PcmFile mix, boolean mono, byte[] peaks) {
            this.name = name; this.path = path; this.mix = mix; this.mono = mono; this.peaks = peaks;
        }
    }

    public static final int PEAK_BLOCK = 256;

    /** קטע בציר הזמן – טווח [start,end) בתוך מקור. */
    public static final class Segment {
        public final Source src;
        public final int start, end;
        public Segment(Source src, int start, int end) { this.src = src; this.start = start; this.end = end; }
        public int length() { return end - start; }
    }

    /** תמונת מצב בלתי ניתנת לשינוי של העריכה. */
    public static final class Edl {
        public final List<Segment> segs;
        public final int fadeIn, fadeOut;
        public final int length;

        public Edl(List<Segment> segs, int fadeIn, int fadeOut) {
            this.segs = Collections.unmodifiableList(new ArrayList<Segment>(segs));
            int l = 0;
            for (Segment s : segs) l += s.length();
            this.length = l;
            this.fadeIn = Math.max(0, Math.min(fadeIn, l / 2));
            this.fadeOut = Math.max(0, Math.min(fadeOut, l / 2));
        }
    }

    /** הקלטה על גבי הפלייבק (מונו). */
    public static final class Take {
        public final PcmFile pcm;
        public final int timelineStart;
        public Take(PcmFile pcm, int timelineStart) { this.pcm = pcm; this.timelineStart = timelineStart; }
    }

    public final List<Source> sources = new CopyOnWriteArrayList<Source>();
    public final List<Take> takes = new CopyOnWriteArrayList<Take>();
    public volatile Edl edl;
    public final File workDir;

    private final ArrayList<Edl> undo = new ArrayList<Edl>();
    private final ArrayList<Edl> redo = new ArrayList<Edl>();
    private static final int MAX_UNDO = 100;

    public Project(Source first, File workDir) {
        this.workDir = workDir;
        sources.add(first);
        List<Segment> l = new ArrayList<Segment>();
        l.add(new Segment(first, 0, first.mix.frames));
        edl = new Edl(l, 0, 0);
    }

    public String title() { return sources.isEmpty() ? "" : sources.get(0).name; }

    public boolean isSeparated() {
        for (Source s : sources) if (s.stems == null) return false;
        return true;
    }

    public boolean anySeparated() {
        for (Source s : sources) if (s.stems != null) return true;
        return false;
    }

    public synchronized boolean canUndo() { return !undo.isEmpty(); }
    public synchronized boolean canRedo() { return !redo.isEmpty(); }

    private synchronized void push(Edl next) {
        undo.add(edl);
        if (undo.size() > MAX_UNDO) undo.remove(0);
        redo.clear();
        edl = next;
    }

    public synchronized boolean undo() {
        if (undo.isEmpty()) return false;
        redo.add(edl);
        edl = undo.remove(undo.size() - 1);
        return true;
    }

    public synchronized boolean redo() {
        if (redo.isEmpty()) return false;
        undo.add(edl);
        edl = redo.remove(redo.size() - 1);
        return true;
    }

    /** מחיקת הטווח [a,b) מציר הזמן. */
    public boolean cut(int a, int b) {
        Edl e = edl;
        a = Math.max(0, a); b = Math.min(e.length, b);
        if (b - a < 1 || b - a >= e.length) return false;
        List<Segment> out = new ArrayList<Segment>();
        int pos = 0;
        for (Segment s : e.segs) {
            int s0 = pos, s1 = pos + s.length();
            if (s1 <= a || s0 >= b) out.add(s);
            else {
                if (s0 < a) out.add(new Segment(s.src, s.start, s.start + (a - s0)));
                if (s1 > b) out.add(new Segment(s.src, s.start + (b - s0), s.end));
            }
            pos = s1;
        }
        push(new Edl(out, e.fadeIn, e.fadeOut));
        return true;
    }

    /** השארת הטווח [a,b) בלבד. */
    public boolean trim(int a, int b) {
        Edl e = edl;
        a = Math.max(0, a); b = Math.min(e.length, b);
        if (b - a < 441 || (a == 0 && b == e.length)) return false;
        List<Segment> out = new ArrayList<Segment>();
        int pos = 0;
        for (Segment s : e.segs) {
            int s0 = pos, s1 = pos + s.length();
            int x0 = Math.max(s0, a), x1 = Math.min(s1, b);
            if (x1 > x0) out.add(new Segment(s.src, s.start + (x0 - s0), s.start + (x1 - s0)));
            pos = s1;
        }
        push(new Edl(out, e.fadeIn, e.fadeOut));
        return true;
    }

    /** הוספת מקור חדש בסוף ציר הזמן (מיזוג/מחרוזת). */
    public void append(Source s) {
        sources.add(s);
        Edl e = edl;
        List<Segment> out = new ArrayList<Segment>(e.segs);
        out.add(new Segment(s, 0, s.mix.frames));
        push(new Edl(out, e.fadeIn, e.fadeOut));
    }

    public void setFades(int fadeIn, int fadeOut) {
        Edl e = edl;
        if (e.fadeIn == fadeIn && e.fadeOut == fadeOut) return;
        push(new Edl(e.segs, fadeIn, fadeOut));
    }
}
