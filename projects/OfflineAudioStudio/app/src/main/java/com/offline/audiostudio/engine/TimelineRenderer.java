package com.offline.audiostudio.engine;

import java.util.Arrays;
import java.util.List;

/** מרנדר קטע מציר הזמן: מיקס ערוצים, מעברים חלקים בין קטעים, Fade והקלטות. */
public final class TimelineRenderer {
    private static final int JOIN = 256; // דעיכה קצרה בנקודות חיתוך למניעת "קליקים"
    private final float[] g = new float[4];

    public void render(Project p, Project.Edl e, MixSettings ms, int pos, float[] L, float[] R, int n) {
        Arrays.fill(L, 0, n, 0f);
        Arrays.fill(R, 0, n, 0f);
        if (pos >= e.length || n <= 0) return;
        ms.effectiveGains(g);
        int end = pos + n;
        List<Project.Segment> segs = e.segs;
        int segPos = 0;
        int count = segs.size();
        for (int si = 0; si < count; si++) {
            Project.Segment s = segs.get(si);
            int s0 = segPos, s1 = segPos + s.length();
            segPos = s1;
            if (s1 <= pos) continue;
            if (s0 >= end) break;
            int x0 = Math.max(s0, pos), x1 = Math.min(s1, end);
            int len = x1 - x0;
            int srcStart = s.start + (x0 - s0);
            int off = x0 - pos;
            Project.Source src = s.src;
            com.offline.audiostudio.dsp.PcmFile[] stems = src.stems;
            if (stems != null) {
                for (int k = 0; k < 4; k++) stems[k].addTo(srcStart, L, R, off, len, g[k]);
            } else {
                src.mix.addTo(srcStart, L, R, off, len, 1f);
            }
            // מעברים חלקים בנקודות חיבור
            if (si > 0) ramp(L, R, off, len, x0 - s0, true);
            if (si < count - 1) ramp(L, R, off, len, s1 - x0, false);
        }
        // הקלטות
        if (!ms.overdubMute && ms.overdubGain > 0) {
            for (Project.Take t : p.takes) {
                int t0 = t.timelineStart, t1 = t0 + t.pcm.frames;
                if (t1 <= pos || t0 >= end) continue;
                int x0 = Math.max(t0, pos), x1 = Math.min(t1, end);
                t.pcm.addTo(x0 - t0, L, R, x0 - pos, x1 - x0, ms.overdubGain);
            }
        }
        // Fade in / out
        if (e.fadeIn > 0 && pos < e.fadeIn) {
            for (int i = 0; i < n; i++) {
                int t = pos + i;
                if (t >= e.fadeIn) break;
                float k = (float) t / e.fadeIn;
                L[i] *= k; R[i] *= k;
            }
        }
        if (e.fadeOut > 0 && end > e.length - e.fadeOut) {
            int fs = e.length - e.fadeOut;
            for (int i = 0; i < n; i++) {
                int t = pos + i;
                if (t < fs) continue;
                float k = Math.max(0f, (float) (e.length - t) / e.fadeOut);
                L[i] *= k; R[i] *= k;
            }
        }
    }

    /**
     * fadeIn=true: rel = מרחק מתחילת הקטע של הדגימה הראשונה בטווח.
     * fadeIn=false: rel = מרחק מהדגימה הראשונה בטווח עד סוף הקטע.
     */
    private static void ramp(float[] L, float[] R, int off, int len, int rel, boolean fadeIn) {
        for (int i = 0; i < len; i++) {
            int d = fadeIn ? rel + i : rel - i - 1;
            if (d >= JOIN) { if (fadeIn) break; else continue; }
            float k = (d + 0.5f) / JOIN;
            L[off + i] *= k; R[off + i] *= k;
        }
    }
}
