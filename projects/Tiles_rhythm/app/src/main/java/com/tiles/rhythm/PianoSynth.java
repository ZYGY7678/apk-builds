package com.tiles.rhythm;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.util.SparseArray;

import java.util.ArrayList;

/** Tiny software piano: renders notes to PCM and mixes them on a background thread. */
public class PianoSynth implements Runnable {
    private static final int RATE = 22050;
    private static final int CHUNK = 256;
    private static final int TBL = 4096;
    private static final float[] SIN = new float[TBL];

    static {
        for (int i = 0; i < TBL; i++) SIN[i] = (float) Math.sin(2 * Math.PI * i / TBL);
    }

    private static class Voice {
        short[] data;
        int pos;
        float gain = 1f;
    }

    private final SparseArray<short[]> cache = new SparseArray<short[]>();
    private final ArrayList<Voice> voices = new ArrayList<Voice>();
    private AudioTrack track;
    private Thread thread;
    private volatile boolean running = true;

    public PianoSynth() {
        try {
            int min = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT);
            track = new AudioTrack(AudioManager.STREAM_MUSIC, RATE, AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, Math.max(min, CHUNK * 4), AudioTrack.MODE_STREAM);
            track.play();
            thread = new Thread(this, "synth");
            thread.start();
        } catch (Exception e) {
            track = null;
        }
    }

    /** Pre-renders every pitch used by the song (call from a background thread). */
    public void prepare(Song song) {
        for (Song.Note n : song.notes) ensure(n.midi);
        for (Song.Note n : song.backing) ensure(n.midi);
    }

    private synchronized short[] ensure(int midi) {
        short[] d = cache.get(midi);
        if (d == null) {
            d = render(midi);
            cache.put(midi, d);
        }
        return d;
    }

    /** Melody note (full volume). */
    public void play(int midi) {
        add(ensure(midi), 1f, false);
    }

    /** Accompaniment note (quiet, dropped when the mixer is busy). */
    public void playBacking(int midi) {
        add(ensure(midi), 0.3f, true);
    }

    private void add(short[] data, float gain, boolean optional) {
        Voice v = new Voice();
        v.data = data;
        v.gain = gain;
        synchronized (voices) {
            if (optional) {
                if (voices.size() >= 8) return;
            } else if (voices.size() >= 12) {
                voices.remove(0);
            }
            voices.add(v);
        }
    }

    private static short[] render(int midi) {
        double f = 440.0 * Math.pow(2.0, (midi - 69) / 12.0);
        int len = (int) (RATE * 1.3);
        short[] out = new short[len];
        for (int i = 0; i < len; i++) {
            double t = i / (double) RATE;
            double env = Math.exp(-t * 3.2) * Math.min(1.0, t * 250.0);
            double c1 = f * t, c2 = 2 * f * t, c3 = 3 * f * t, c4 = 4 * f * t;
            double w = SIN[(int) (c1 * TBL) & (TBL - 1)]
                    + 0.5 * SIN[(int) (c2 * TBL) & (TBL - 1)] * Math.exp(-t * 2.0)
                    + 0.25 * SIN[(int) (c3 * TBL) & (TBL - 1)] * Math.exp(-t * 3.0)
                    + 0.12 * SIN[(int) (c4 * TBL) & (TBL - 1)] * Math.exp(-t * 4.0);
            out[i] = (short) (w * env * 0.28 * 32767);
        }
        return out;
    }

    @Override
    public void run() {
        short[] buf = new short[CHUNK];
        int[] mix = new int[CHUNK];
        while (running && track != null) {
            for (int i = 0; i < CHUNK; i++) mix[i] = 0;
            synchronized (voices) {
                for (int v = voices.size() - 1; v >= 0; v--) {
                    Voice vo = voices.get(v);
                    int n = Math.min(CHUNK, vo.data.length - vo.pos);
                    for (int i = 0; i < n; i++) mix[i] += (int) (vo.data[vo.pos + i] * vo.gain);
                    vo.pos += n;
                    if (vo.pos >= vo.data.length) voices.remove(v);
                }
            }
            for (int i = 0; i < CHUNK; i++) {
                int m = mix[i];
                if (m > 32767) m = 32767;
                if (m < -32768) m = -32768;
                buf[i] = (short) m;
            }
            try {
                track.write(buf, 0, CHUNK);
            } catch (Exception e) {
                break;
            }
        }
    }

    public void release() {
        running = false;
        try {
            if (thread != null) thread.join(500);
        } catch (InterruptedException ignored) {
        }
        try {
            if (track != null) {
                track.stop();
                track.release();
            }
        } catch (Exception ignored) {
        }
    }
}