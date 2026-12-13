package com.chordengine;

/** One detected chord over a time span. */
public final class ChordSegment {
    public final double startSec, endSec;
    /** Raw label from the model, e.g. "C:min7", "F#", "N" (no chord), "X" (unknown). */
    public final String label;

    public ChordSegment(double startSec, double endSec, String label) {
        this.startSec = startSec; this.endSec = endSec; this.label = label;
    }

    /** Guitar-style name: C:min7 -> Cm7, C:hdim7 -> Cm7b5, C:7 -> C7, C -> C. */
    public String display() {
        int c = label.indexOf(':');
        if (c < 0) return label;
        String root = label.substring(0, c), q = label.substring(c + 1);
        switch (q) {
            case "min": return root + "m";
            case "min6": return root + "m6";
            case "min7": return root + "m7";
            case "minmaj7": return root + "mMaj7";
            case "maj6": return root + "6";
            case "maj7": return root + "maj7";
            case "hdim7": return root + "m7b5";
            default: return root + q;      // 7, dim, dim7, aug, sus2, sus4
        }
    }

    @Override public String toString() { return String.format("%.2f-%.2f %s", startSec, endSec, display()); }
}