package com.voicelock;

import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;

import java.util.Arrays;
import java.util.LinkedList;

public class Mic {
    public interface Level { void onLevel(int pct); }

    public int rate;
    private AudioRecord rec;
    private volatile boolean cancelled;
    private double noise = -1;

    public static int pickRate() {
        int[] rates = {16000, 8000, 22050, 44100, 11025};
        for (int r : rates) {
            int min = AudioRecord.getMinBufferSize(r, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
            if (min > 0) return r;
        }
        return 0;
    }

    public boolean open(int rate) {
        this.rate = rate;
        cancelled = false;
        int min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        if (min <= 0) return false;
        int buf = Math.max(min, rate / 100 * 2 * 30);
        try {
            rec = new AudioRecord(MediaRecorder.AudioSource.MIC, rate,
                    AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, buf);
            if (rec.getState() != AudioRecord.STATE_INITIALIZED) {
                rec.release();
                rec = null;
                return false;
            }
            rec.startRecording();
            if (rec.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) {
                close();
                return false;
            }
            return true;
        } catch (Throwable t) {
            rec = null;
            return false;
        }
    }

    public void cancel() { cancelled = true; }
    public boolean isCancelled() { return cancelled; }

    public void close() {
        if (rec != null) {
            try { rec.stop(); } catch (Throwable t) { }
            try { rec.release(); } catch (Throwable t) { }
            rec = null;
        }
    }

    /** Blocks until one utterance is captured. timeoutMs=0: no timeout. Returns null on timeout/cancel/error. */
    public short[] capture(long timeoutMs, Level cb) {
        if (rec == null) return null;
        final int hop = rate / 100;
        short[] h = new short[hop];
        LinkedList<short[]> pre = new LinkedList<short[]>();
        short[] out = new short[rate * 3];
        int outLen = 0, above = 0, quiet = 0, tick = 0, calib = 0;
        boolean speech = false;
        double calibSum = 0;
        long t0 = System.currentTimeMillis();
        while (!cancelled) {
            if (timeoutMs > 0 && System.currentTimeMillis() - t0 > timeoutMs) return null;
            int n = rec.read(h, 0, hop);
            if (n < 0) return null;
            if (n == 0) continue;
            double s = 0;
            for (int i = 0; i < n; i++) s += (double) h[i] * h[i];
            double e = 10 * Math.log10(s / n + 1);
            if (cb != null && (++tick % 3) == 0)
                cb.onLevel((int) Math.max(0, Math.min(100, (e - 30) * 2.2)));

            if (noise < 0) {                       // initial noise-floor calibration (~200ms)
                calibSum += e;
                if (++calib >= 20) noise = calibSum / calib;
                continue;
            }
            if (!speech) {
                if (e < noise + 10) noise = 0.95 * noise + 0.05 * e;
                pre.addLast(h.clone());
                if (pre.size() > 20) pre.removeFirst();
                if (e > Math.max(noise + 10, 40)) above++; else above = 0;
                if (above >= 3) {
                    speech = true;
                    quiet = 0;
                    for (short[] p : pre) {
                        if (outLen + p.length <= out.length) {
                            System.arraycopy(p, 0, out, outLen, p.length);
                            outLen += p.length;
                        }
                    }
                }
            } else {
                if (outLen + n > out.length) return Arrays.copyOf(out, outLen);
                System.arraycopy(h, 0, out, outLen, n);
                outLen += n;
                if (e < Math.max(noise + 7, 36)) quiet++; else quiet = 0;
                if (quiet >= 35) {
                    outLen = Math.max(0, outLen - Math.max(0, quiet - 10) * hop);
                    if (outLen >= hop * 25) return Arrays.copyOf(out, outLen);
                    speech = false; outLen = 0; above = 0; quiet = 0;   // too short = noise burst
                    pre.clear();
                }
            }
        }
        return null;
    }
}