package com.tiles.rhythm;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;

/** Turns a MIDI file into a playable Song: picks the melody automatically and builds the tiles. */
public class MidiSongBuilder {
    private static final long[] GAPS = {170, 220, 280, 360, 450};
    private static final double MAX_DENSITY = 4.0; // tiles per second

    public static Song build(byte[] data, String name) throws Exception {
        ArrayList<MidiParser.MNote> all = MidiParser.parse(data);

        // group notes by (track, channel), skipping drums (channel 10)
        HashMap<Integer, ArrayList<MidiParser.MNote>> groups = new HashMap<Integer, ArrayList<MidiParser.MNote>>();
        for (MidiParser.MNote n : all) {
            if (n.channel == 9) continue;
            int key = n.track * 16 + n.channel;
            ArrayList<MidiParser.MNote> g = groups.get(key);
            if (g == null) {
                g = new ArrayList<MidiParser.MNote>();
                groups.put(key, g);
            }
            g.add(n);
        }
        if (groups.isEmpty()) throw new Exception("no melodic notes");

        // pick the group that most looks like a melody
        int bestKey = -1;
        double bestScore = -1;
        for (HashMap.Entry<Integer, ArrayList<MidiParser.MNote>> e : groups.entrySet()) {
            ArrayList<MidiParser.MNote> g = e.getValue();
            sortByTime(g);
            int overlaps = 0;
            long sumPitch = 0;
            long prevEnd = -1;
            for (MidiParser.MNote n : g) {
                if (prevEnd > 0 && n.startMs < prevEnd - 40) overlaps++;
                prevEnd = Math.max(prevEnd, n.endMs);
                sumPitch += n.midi;
            }
            double avg = sumPitch / (double) g.size();
            double overlap = overlaps / (double) g.size();
            double pitchFactor = (avg >= 60 && avg <= 86) ? 1.0 : 0.6;
            double score = g.size() * (1.0 - 0.8 * overlap) * pitchFactor;
            if (score > bestScore) {
                bestScore = score;
                bestKey = e.getKey();
            }
        }
        ArrayList<MidiParser.MNote> melody = groups.get(bestKey);

        // thin out the melody until it is playable with 3 keys
        ArrayList<MidiParser.MNote> kept = null;
        for (int gi = 0; gi < GAPS.length; gi++) {
            kept = thin(melody, GAPS[gi]);
            if (kept.size() < 2) break;
            double span = (kept.get(kept.size() - 1).startMs - kept.get(0).startMs) / 1000.0;
            if (span <= 0 || kept.size() / span <= MAX_DENSITY) break;
        }
        if (kept == null || kept.size() < 6) throw new Exception("melody too short");

        Song s = new Song();
        s.name = name;
        long off = kept.get(0).startMs;
        for (int i = 0; i < kept.size(); i++) {
            MidiParser.MNote m = kept.get(i);
            long dur = m.endMs - m.startMs;
            if (i + 1 < kept.size()) dur = Math.min(dur, kept.get(i + 1).startMs - m.startMs - 40);
            dur = Math.max(100, Math.min(dur, 4000));
            Song.Note n = new Song.Note();
            n.midi = m.midi;
            n.timeMs = m.startMs - off;
            n.durMs = dur;
            n.hold = dur >= 950;
            s.notes.add(n);
        }
        Song.Note last = s.notes.get(s.notes.size() - 1);
        s.endMs = last.timeMs + last.durMs;
        SongLibrary.assignColumns(s);

        // accompaniment: every other melodic group, thinned
        ArrayList<MidiParser.MNote> others = new ArrayList<MidiParser.MNote>();
        for (HashMap.Entry<Integer, ArrayList<MidiParser.MNote>> e : groups.entrySet()) {
            if (e.getKey() != bestKey) others.addAll(e.getValue());
        }
        sortByTime(others);
        long lastBack = Long.MIN_VALUE;
        for (MidiParser.MNote m : others) {
            long t = m.startMs - off;
            if (t < -GameView.LEAD) continue;
            if (m.midi < 28 || m.midi > 100) continue;
            if (t - lastBack < 100) continue;
            Song.Note b = new Song.Note();
            b.midi = m.midi;
            b.timeMs = t;
            s.backing.add(b);
            lastBack = t;
            if (s.backing.size() >= 4000) break;
        }
        return s;
    }

    private static ArrayList<MidiParser.MNote> thin(ArrayList<MidiParser.MNote> src, long gap) {
        ArrayList<MidiParser.MNote> out = new ArrayList<MidiParser.MNote>();
        long lastStart = Long.MIN_VALUE / 2;
        for (MidiParser.MNote n : src) {
            if (n.startMs - lastStart >= gap) {
                out.add(n);
                lastStart = n.startMs;
            }
        }
        return out;
    }

    /** Sort by start time; for simultaneous notes the higher pitch first (melody tends to be on top). */
    private static void sortByTime(ArrayList<MidiParser.MNote> list) {
        Collections.sort(list, new Comparator<MidiParser.MNote>() {
            @Override
            public int compare(MidiParser.MNote a, MidiParser.MNote b) {
                if (a.startMs != b.startMs) return a.startMs < b.startMs ? -1 : 1;
                return b.midi - a.midi;
            }
        });
    }
}