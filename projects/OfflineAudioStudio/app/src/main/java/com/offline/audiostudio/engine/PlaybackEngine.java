package com.offline.audiostudio.engine;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Process;

import com.offline.audiostudio.dsp.AudioDecoder;
import com.offline.audiostudio.dsp.Effects;
import com.offline.audiostudio.dsp.TimePitch;

/** מנוע ניגון בזמן אמת: מיקס → סולם/מהירות → אפקטים → מטרונום → מגביל → AudioTrack. */
public final class PlaybackEngine implements Runnable {
    private static final int BLOCK = 1024;
    private static final int SR = AudioDecoder.SR;

    private final Session session;
    private final Object lock = new Object();
    private Thread thread;
    private volatile boolean running;
    private volatile boolean playing;
    private volatile int seekReq = -1;
    private volatile int readPos;      // מיקום הקריאה בציר הזמן
    private volatile int displayPos;   // הערכת המיקום הנשמע כעת
    private volatile boolean countInPending;
    private volatile boolean endReached;
    private int trackLatencyFrames;

    private final TimelineRenderer renderer = new TimelineRenderer();
    private final Effects fx = new Effects();
    private final TimePitch tp;

    // מטרונום
    private final float[] clickHi, clickLo;
    private double metroPhase;
    private int metroBeat;
    private int countInLeft;

    public PlaybackEngine(Session s) {
        session = s;
        tp = new TimePitch(new TimePitch.Source() {
            @Override public void read(float[] l, float[] r, int n) { readSource(l, r, n); }
        });
        clickHi = makeClick(1760);
        clickLo = makeClick(1320);
    }

    private static float[] makeClick(double freq) {
        int n = (int) (SR * 0.035);
        float[] c = new float[n];
        for (int i = 0; i < n; i++) {
            double env = Math.exp(-i / (SR * 0.006));
            c[i] = (float) (Math.sin(2 * Math.PI * freq * i / SR) * env);
        }
        return c;
    }

    public synchronized void start() {
        if (running) return;
        running = true;
        thread = new Thread(this, "AudioEngine");
        thread.start();
    }

    public synchronized void shutdown() {
        running = false;
        playing = false;
        synchronized (lock) { lock.notifyAll(); }
        if (thread != null) {
            try { thread.join(1500); } catch (InterruptedException ignored) { }
            thread = null;
        }
    }

    public boolean isPlaying() { return playing; }

    public void play() { play(true); }

    public void play(boolean allowCountIn) {
        Project p = session.project;
        if (p == null) return;
        MixSettings s = session.settings;
        if (readPos >= p.edl.length) seek(s.loopOn && s.loopValid() ? s.loopA : 0);
        countInPending = allowCountIn && s.metronomeOn && s.countIn;
        endReached = false;
        playing = true;
        synchronized (lock) { lock.notifyAll(); }
    }

    public void pause() { playing = false; }

    public void togglePlay() { if (playing) pause(); else play(); }

    public void seek(int timelinePos) {
        Project p = session.project;
        int len = p != null ? p.edl.length : 0;
        int v = Math.max(0, Math.min(timelinePos, len));
        seekReq = v;
        displayPos = v;
        if (!playing) readPos = v;
    }

    public int getPosition() { return displayPos; }

    /** קריאת מקור עם לולאת A-B. נקרא מתוך חוט השמע בלבד. */
    private final float[] tmpL = new float[BLOCK * 2], tmpR = new float[BLOCK * 2];

    private void readSource(float[] l, float[] r, int n) {
        Project p = session.project;
        MixSettings s = session.settings;
        if (p == null) { java.util.Arrays.fill(l, 0, n, 0); java.util.Arrays.fill(r, 0, n, 0); return; }
        Project.Edl e = p.edl;
        int filled = 0;
        while (filled < n) {
            boolean loop = s.loopOn && s.loopValid();
            int limit = e.length;
            if (loop) {
                int b = Math.min(s.loopB, e.length);
                if (readPos >= b) readPos = s.loopA;
                limit = b;
            }
            int chunk = Math.min(n - filled, limit - readPos);
            if (chunk <= 0) {
                java.util.Arrays.fill(l, filled, n, 0f);
                java.util.Arrays.fill(r, filled, n, 0f);
                endReached = true;
                return;
            }
            chunk = Math.min(chunk, tmpL.length);
            renderer.render(p, e, s, readPos, tmpL, tmpR, chunk);
            System.arraycopy(tmpL, 0, l, filled, chunk);
            System.arraycopy(tmpR, 0, r, filled, chunk);
            readPos += chunk;
            filled += chunk;
        }
    }

    @Override
    public void run() {
        try { Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO); } catch (Exception ignored) { }
        int minBuf = AudioTrack.getMinBufferSize(SR, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT);
        int bufBytes = Math.max(minBuf, BLOCK * 4 * 4);
        AudioTrack track = new AudioTrack(AudioManager.STREAM_MUSIC, SR, AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT, bufBytes, AudioTrack.MODE_STREAM);
        trackLatencyFrames = bufBytes / 4;
        float[] L = new float[BLOCK], R = new float[BLOCK];
        short[] out = new short[BLOCK * 2];
        boolean trackPlaying = false;
        boolean lastBypass = true;
        double lastTempo = 1, lastPitch = 1;
        try {
            while (running) {
                if (!playing) {
                    if (trackPlaying) { track.pause(); track.flush(); trackPlaying = false; }
                    int sr = seekReq;
                    if (sr >= 0) { readPos = sr; seekReq = -1; tp.reset(); }
                    synchronized (lock) { try { lock.wait(40); } catch (InterruptedException ignored) { } }
                    continue;
                }
                MixSettings s = session.settings;
                int sr = seekReq;
                if (sr >= 0) {
                    seekReq = -1;
                    readPos = sr;
                    tp.reset();
                    metroPhase = 0; metroBeat = 0;
                    if (trackPlaying) { track.pause(); track.flush(); trackPlaying = false; }
                }
                if (countInPending) {
                    countInPending = false;
                    countInLeft = 4;
                    metroPhase = 0; metroBeat = 0;
                }
                double tempo = s.tempo, pitch = s.pitchFactor();
                boolean bypass = Math.abs(tempo - 1) < 1e-4 && Math.abs(pitch - 1) < 1e-4;
                if (bypass != lastBypass) { tp.reset(); lastBypass = bypass; }
                if (!bypass && (tempo != lastTempo || pitch != lastPitch)) tp.setParams(tempo, pitch);
                lastTempo = tempo; lastPitch = pitch;

                boolean inCountIn = countInLeft > 0;
                if (inCountIn) {
                    java.util.Arrays.fill(L, 0f);
                    java.util.Arrays.fill(R, 0f);
                } else if (bypass) {
                    readSource(L, R, BLOCK);
                } else {
                    tp.read(L, R, BLOCK);
                }
                fx.process(L, R, BLOCK, s);
                if (s.metronomeOn || inCountIn) addMetronome(L, R, s, tempo, inCountIn);
                fx.limit(L, R, BLOCK, s.limiterOn);
                for (int i = 0; i < BLOCK; i++) {
                    out[2 * i] = (short) (L[i] * 32767f);
                    out[2 * i + 1] = (short) (R[i] * 32767f);
                }
                if (!trackPlaying) { track.play(); trackPlaying = true; }
                track.write(out, 0, out.length);

                int lat = trackLatencyFrames + (bypass ? 0 : tp.latencySourceFrames());
                if (!inCountIn) {
                    int dp = readPos - lat;
                    if (s.loopOn && s.loopValid() && dp < s.loopA) dp = Math.max(s.loopA, dp);
                    displayPos = Math.max(0, dp);
                }
                if (endReached && !inCountIn) {
                    // ממתינים לסיום השמעת הבאפר ואז עוצרים וחוזרים להתחלה
                    try { Thread.sleep(trackLatencyFrames * 1000L / SR); } catch (InterruptedException ignored) { }
                    playing = false;
                    endReached = false;
                    int back = s.loopOn && s.loopValid() ? s.loopA : 0;
                    readPos = back;
                    displayPos = back;
                    tp.reset();
                    session.onPlaybackEnded();
                }
            }
        } finally {
            try { track.stop(); } catch (Exception ignored) { }
            track.release();
        }
    }

    public int outputLatencyFrames() { return trackLatencyFrames; }

    private void addMetronome(float[] L, float[] R, MixSettings s, double tempo, boolean inCountIn) {
        double beat = SR * 60.0 / (Math.max(20, s.bpm) * Math.max(0.25, tempo));
        float vol = s.metronomeVolume;
        for (int i = 0; i < BLOCK; i++) {
            int idx = (int) metroPhase;
            float[] click = (metroBeat % 4 == 0) ? clickHi : clickLo;
            if (idx < click.length) {
                float v = click[idx] * vol * 0.8f;
                L[i] += v; R[i] += v;
            }
            metroPhase += 1;
            if (metroPhase >= beat) {
                metroPhase -= beat;
                metroBeat++;
                if (countInLeft > 0) {
                    countInLeft--;
                    if (countInLeft == 0) {
                        metroBeat = 0;
                        if (inCountIn) return; // שאר הבלוק – שקט; המוזיקה מתחילה בבלוק הבא
                    }
                }
            }
        }
    }
}
