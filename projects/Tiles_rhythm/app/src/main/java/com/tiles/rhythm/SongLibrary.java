package com.tiles.rhythm;

import java.util.ArrayList;
import java.util.Collections;
import java.util.TreeSet;

public class SongLibrary {

    public static final String[] NAMES = {
        "אודה לשמחה",
        "נצנץ נצנץ",
        "צלצול פעמונים",
        "לאליזה"
    };

    private static final int[] BPM = { 100, 100, 110, 90 };

    // note format: NAME[#|b]OCTAVE[:beats]   R = rest
    private static final String[] DATA = {
        "E4 E4 F4 G4 G4 F4 E4 D4 C4 C4 D4 E4 E4:1.5 D4:.5 D4:2 "
            + "E4 E4 F4 G4 G4 F4 E4 D4 C4 C4 D4 E4 D4:1.5 C4:.5 C4:2",
        "C4 C4 G4 G4 A4 A4 G4:2 F4 F4 E4 E4 D4 D4 C4:2 "
            + "G4 G4 F4 F4 E4 E4 D4:2 G4 G4 F4 F4 E4 E4 D4:2 "
            + "C4 C4 G4 G4 A4 A4 G4:2 F4 F4 E4 E4 D4 D4 C4:2",
        "E4 E4 E4:2 E4 E4 E4:2 E4 G4 C4:1.5 D4:.5 E4:4 "
            + "F4 F4 F4:1.5 F4:.5 F4 E4 E4 E4:.5 E4:.5 G4 G4 F4 D4 C4:4",
        "E5:.5 D#5:.5 E5:.5 D#5:.5 E5:.5 B4:.5 D5:.5 C5:.5 A4:1.5 R:.5 "
            + "C4:.5 E4:.5 A4:.5 B4:1.5 R:.5 E4:.5 G#4:.5 B4:.5 C5:1.5 R:.5 "
            + "E4:.5 E5:.5 D#5:.5 E5:.5 D#5:.5 E5:.5 B4:.5 D5:.5 C5:.5 A4:1.5 R:.5 "
            + "C4:.5 E4:.5 A4:.5 B4:1.5 R:.5 E4:.5 C5:.5 B4:.5 A4:2"
    };

    public static int count() {
        return NAMES.length;
    }

    public static Song build(int index) {
        Song s = new Song();
        s.name = NAMES[index];
        s.bpm = BPM[index];
        double msPerBeat = 60000.0 / s.bpm;
        double t = 0;
        String[] tokens = DATA[index].trim().split("\\s+");
        for (String k : tokens) {
            String nm = k;
            double beats = 1;
            int c = k.indexOf(':');
            if (c > 0) {
                nm = k.substring(0, c);
                beats = Double.parseDouble(k.substring(c + 1));
            }
            double dur = beats * msPerBeat;
            if (!nm.equals("R")) {
                Song.Note n = new Song.Note();
                n.midi = parse(nm);
                n.timeMs = (long) t;
                n.durMs = (long) dur;
                n.hold = n.durMs >= 950;
                s.notes.add(n);
            }
            t += dur;
        }
        s.endMs = (long) t;
        assignColumns(s);
        return s;
    }

    private static int parse(String n) {
        int semi;
        switch (n.charAt(0)) {
            case 'C': semi = 0; break;
            case 'D': semi = 2; break;
            case 'E': semi = 4; break;
            case 'F': semi = 5; break;
            case 'G': semi = 7; break;
            case 'A': semi = 9; break;
            default: semi = 11; break;
        }
        int i = 1;
        if (n.charAt(i) == '#') { semi++; i++; }
        else if (n.charAt(i) == 'b') { semi--; i++; }
        int oct = Integer.parseInt(n.substring(i));
        return 12 * (oct + 1) + semi;
    }

    /** Splits the distinct pitches of the song evenly across the 3 columns (low / mid / high). */
    public static void assignColumns(Song s) {
        TreeSet<Integer> set = new TreeSet<Integer>();
        for (Song.Note n : s.notes) set.add(n.midi);
        ArrayList<Integer> distinct = new ArrayList<Integer>(set);
        Collections.sort(distinct);
        int d = distinct.size();
        for (Song.Note n : s.notes) {
            int rank = distinct.indexOf(n.midi);
            n.col = Math.min(2, (rank * 3) / Math.max(1, d));
        }
    }
}