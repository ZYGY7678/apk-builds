package com.tiles.rhythm;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;

/** Minimal standard MIDI file reader (formats 0 and 1) that returns timed notes. */
public class MidiParser {
    public static class MNote {
        public int midi, channel, track;
        public long startTick, endTick, startMs, endMs;
    }

    private final byte[] d;
    private int ip;
    private int division = 480;
    private final ArrayList<long[]> tempos = new ArrayList<long[]>();
    private final ArrayList<MNote> notes = new ArrayList<MNote>();
    private double[] segMs;

    private MidiParser(byte[] data) {
        d = data;
    }

    public static ArrayList<MNote> parse(byte[] data) throws Exception {
        MidiParser m = new MidiParser(data);
        m.run();
        return m.notes;
    }

    private int i32(int p) {
        return ((d[p] & 0xFF) << 24) | ((d[p + 1] & 0xFF) << 16) | ((d[p + 2] & 0xFF) << 8) | (d[p + 3] & 0xFF);
    }

    private int u16(int p) {
        return ((d[p] & 0xFF) << 8) | (d[p + 1] & 0xFF);
    }

    private void run() throws Exception {
        if (d.length < 14 || d[0] != 'M' || d[1] != 'T' || d[2] != 'h' || d[3] != 'd') {
            throw new Exception("not a midi file");
        }
        int hdr = i32(4);
        division = u16(12);
        if ((division & 0x8000) != 0 || division == 0) division = 480;
        int pos = 8 + hdr;
        int track = 0;
        while (pos + 8 <= d.length) {
            int len = i32(pos + 4);
            int start = pos + 8;
            int end = (len < 0 || start + len > d.length) ? d.length : start + len;
            if (d[pos] == 'M' && d[pos + 1] == 'T' && d[pos + 2] == 'r' && d[pos + 3] == 'k') {
                parseTrack(start, end, track);
                track++;
            }
            pos = end;
        }
        if (notes.isEmpty()) throw new Exception("no notes");
        convert();
    }

    private int varlen() {
        int v = 0, b;
        do {
            b = d[ip++] & 0xFF;
            v = (v << 7) | (b & 0x7F);
        } while ((b & 0x80) != 0);
        return v;
    }

    private void closeNote(MNote n, long tick) {
        n.endTick = tick <= n.startTick ? n.startTick + 1 : tick;
        notes.add(n);
    }

    private void parseTrack(int start, int end, int track) {
        MNote[] open = new MNote[16 * 128];
        long tick = 0;
        int running = 0;
        ip = start;
        try {
            while (ip < end) {
                tick += varlen();
                int st = d[ip] & 0xFF;
                if (st < 0x80) {
                    if (running == 0) break;
                    st = running;
                } else {
                    ip++;
                    if (st < 0xF0) running = st;
                    else if (st < 0xF8) running = 0;
                }
                if (st == 0xFF) {
                    int type = d[ip++] & 0xFF;
                    int len = varlen();
                    if (type == 0x51 && len == 3) {
                        long us = ((d[ip] & 0xFF) << 16) | ((d[ip + 1] & 0xFF) << 8) | (d[ip + 2] & 0xFF);
                        if (us > 0) tempos.add(new long[]{tick, us});
                    }
                    ip += len;
                    if (type == 0x2F) break;
                } else if (st == 0xF0 || st == 0xF7) {
                    int len = varlen();
                    ip += len;
                } else if (st >= 0xF1) {
                    // other system messages: no data we care about
                } else {
                    int hi = st & 0xF0, ch = st & 0x0F;
                    if (hi == 0xC0 || hi == 0xD0) {
                        ip += 1;
                    } else {
                        int a = d[ip] & 0x7F, v = d[ip + 1] & 0x7F;
                        ip += 2;
                        int idx = ch * 128 + a;
                        if (hi == 0x90 && v > 0) {
                            if (open[idx] != null) closeNote(open[idx], tick);
                            MNote n = new MNote();
                            n.midi = a;
                            n.channel = ch;
                            n.track = track;
                            n.startTick = tick;
                            open[idx] = n;
                        } else if (hi == 0x80 || hi == 0x90) {
                            if (open[idx] != null) {
                                closeNote(open[idx], tick);
                                open[idx] = null;
                            }
                        }
                    }
                }
            }
        } catch (RuntimeException e) {
            // truncated / damaged track: keep what we have
        }
        for (MNote n : open) if (n != null) closeNote(n, tick);
    }

    private void convert() {
        Collections.sort(tempos, new Comparator<long[]>() {
            @Override
            public int compare(long[] a, long[] b) {
                return a[0] < b[0] ? -1 : (a[0] > b[0] ? 1 : 0);
            }
        });
        if (tempos.isEmpty() || tempos.get(0)[0] > 0) tempos.add(0, new long[]{0, 500000});
        int n = tempos.size();
        segMs = new double[n];
        for (int i = 1; i < n; i++) {
            segMs[i] = segMs[i - 1]
                    + (tempos.get(i)[0] - tempos.get(i - 1)[0]) * (double) tempos.get(i - 1)[1] / division / 1000.0;
        }
        for (MNote m : notes) {
            m.startMs = toMs(m.startTick);
            m.endMs = toMs(m.endTick);
        }
    }

    private long toMs(long tick) {
        int i = tempos.size() - 1;
        while (i > 0 && tempos.get(i)[0] > tick) i--;
        return (long) (segMs[i] + (tick - tempos.get(i)[0]) * (double) tempos.get(i)[1] / division / 1000.0);
    }
}