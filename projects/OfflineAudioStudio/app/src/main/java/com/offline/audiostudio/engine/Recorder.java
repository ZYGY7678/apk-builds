package com.offline.audiostudio.engine;

import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;

import com.offline.audiostudio.dsp.AudioDecoder;
import com.offline.audiostudio.dsp.PcmFile;
import com.offline.audiostudio.dsp.PcmWriter;

import java.io.File;
import java.io.IOException;

/** הקלטת מיקרופון (מונו) על גבי הפלייבק – Overdub. */
public final class Recorder implements Runnable {
    private final File file;
    private final int timelineStart;
    private int skip; // דגימות לדילוג כשההקלטה מתחילה לפני תחילת ציר הזמן
    private volatile boolean running;
    private Thread thread;
    private AudioRecord rec;
    private volatile String error;
    public volatile float level; // רמת קלט לתצוגה

    public Recorder(File file, int timelineStart) {
        this.file = file;
        this.skip = Math.max(0, -timelineStart);
        this.timelineStart = Math.max(0, timelineStart);
    }

    public void start() throws IOException {
        int min = AudioRecord.getMinBufferSize(AudioDecoder.SR, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        if (min <= 0) throw new IOException("המיקרופון אינו זמין");
        rec = new AudioRecord(MediaRecorder.AudioSource.MIC, AudioDecoder.SR, AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT, Math.max(min, 8192));
        if (rec.getState() != AudioRecord.STATE_INITIALIZED) {
            rec.release();
            throw new IOException("לא ניתן לפתוח את המיקרופון");
        }
        running = true;
        rec.startRecording();
        thread = new Thread(this, "Recorder");
        thread.start();
    }

    @Override
    public void run() {
        short[] buf = new short[2048];
        PcmWriter w = null;
        try {
            w = new PcmWriter(file);
            while (running) {
                int n = rec.read(buf, 0, buf.length);
                if (n <= 0) continue;
                int pk = 0;
                for (int i = 0; i < n; i++) {
                    if (skip > 0) { skip--; continue; }
                    w.writeShort(buf[i]);
                    int a = Math.abs(buf[i]);
                    if (a > pk) pk = a;
                }
                level = pk / 32768f;
            }
        } catch (IOException e) {
            error = e.getMessage();
        } finally {
            if (w != null) try { w.close(); } catch (IOException ignored) { }
        }
    }

    /** עוצר ומחזיר את ההקלטה כ-Take, או null אם ריקה. */
    public Project.Take stop() throws IOException {
        running = false;
        try { rec.stop(); } catch (Exception ignored) { }
        if (thread != null) try { thread.join(2000); } catch (InterruptedException ignored) { }
        rec.release();
        if (error != null) throw new IOException(error);
        if (!file.exists() || file.length() < 4410 * 2) return null;
        return new Project.Take(new PcmFile(file, 1), timelineStart);
    }
}
