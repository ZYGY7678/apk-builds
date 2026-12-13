package com.chordengine;

import java.util.ArrayList;
import java.util.List;

/** Pure-Java post-processing of model logits (no Android / ONNX dependency). */
public final class Decoder {
    public static final int WINDOW = 108, CLASSES = 170;

    /**
     * @param logits [windows][108][170]; windows are consecutive, non-overlapping
     * @param smooth true for ChordNet 2E1D: uniform moving average (kernel 9) over time inside each window
     * @return one class index per frame, trimmed to totalFrames
     */
    public static int[] argmaxFrames(float[][][] logits, int totalFrames, boolean smooth) {
        int[] res = new int[totalFrames];
        for (int w = 0; w < logits.length; w++) {
            float[][] L = logits[w];
            for (int t = 0; t < WINDOW; t++) {
                int f = w * WINDOW + t;
                if (f >= totalFrames) return res;
                int best = 0; float bv = -Float.MAX_VALUE;
                for (int c = 0; c < CLASSES; c++) {
                    float v;
                    if (smooth) {
                        float s = 0;
                        for (int d = -4; d <= 4; d++) { int u = t + d; if (u >= 0 && u < WINDOW) s += L[u][c]; }
                        v = s / 9f;
                    } else v = L[t][c];
                    if (v > bv) { bv = v; best = c; }
                }
                res[f] = best;
            }
        }
        return res;
    }

    /** Merges equal consecutive frames; segments shorter than minFrames are absorbed by the previous one. */
    public static List<ChordSegment> toSegments(int[] frames, String[] labels, double frameSec, int minFrames) {
        List<int[]> runs = new ArrayList<>();      // {label, startFrame, endFrameExclusive}
        for (int i = 0; i < frames.length; ) {
            int j = i; while (j < frames.length && frames[j] == frames[i]) j++;
            runs.add(new int[]{frames[i], i, j}); i = j;
        }
        List<int[]> merged = new ArrayList<>();
        for (int[] r : runs) {
            if (!merged.isEmpty() && (r[2] - r[1] < minFrames || merged.get(merged.size() - 1)[0] == r[0])) {
                merged.get(merged.size() - 1)[2] = r[2];
            } else merged.add(r.clone());
        }
        List<ChordSegment> out = new ArrayList<>();
        for (int[] r : merged) out.add(new ChordSegment(r[1] * frameSec, r[2] * frameSec, labels[r[0]]));
        return out;
    }
}