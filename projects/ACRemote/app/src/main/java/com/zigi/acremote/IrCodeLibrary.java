package com.zigi.acremote;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds a list of candidate "power toggle" IR codes to brute-force scan through.
 * Each candidate is a distinct raw pattern generated from the known protocol
 * families (varied across temp/mode so the resulting bit patterns differ),
 * so scanning has a reasonable chance of hitting a code the AC responds to.
 */
public class IrCodeLibrary {

    public static class Candidate {
        public final String label;
        public final int freq;
        public final int[] pattern;

        public Candidate(String label, int freq, int[] pattern) {
            this.label = label;
            this.freq = freq;
            this.pattern = pattern;
        }
    }

    public static List<Candidate> buildCandidates() {
        List<Candidate> list = new ArrayList<>();

        int[] temps = { 18, 20, 22, 24, 26, 28 };
        int[] modes = { IrProtocol.MODE_COOL, IrProtocol.MODE_AUTO, IrProtocol.MODE_FAN, IrProtocol.MODE_HEAT };

        for (String family : IrProtocol.ALL_FAMILIES) {
            for (int t : temps) {
                for (int m : modes) {
                    IrProtocol.Options o = new IrProtocol.Options();
                    o.power = true;
                    o.tempC = t;
                    o.mode = m;
                    int[] pattern = IrProtocol.buildFamily(family, o);
                    // Try this pattern shape on every common carrier frequency,
                    // since the same bit pattern can be transmitted at different
                    // frequencies depending on the AC's actual receiver.
                    for (int freq : IrProtocol.COMMON_FREQS) {
                        String label = family + " @" + freq + "Hz (" + t + "°, מצב " + m + ")";
                        list.add(new Candidate(label, freq, pattern));
                    }
                }
            }
        }

        return list;
    }
}
