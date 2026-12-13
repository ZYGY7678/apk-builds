package com.offline.audiostudio.engine;

import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;
import android.media.MediaMuxer;

import com.offline.audiostudio.dsp.AudioDecoder;
import com.offline.audiostudio.dsp.Effects;
import com.offline.audiostudio.dsp.TimePitch;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** ייצוא לקובץ: WAV (ללא דחיסה) או M4A (AAC), כולל כל העריכה, הסולם, המהירות והאפקטים. */
public final class Exporter {
    public static final int FORMAT_WAV = 0, FORMAT_M4A = 1;
    private static final int SR = AudioDecoder.SR, BLOCK = 1024;

    interface Sink { void write(float[] L, float[] R, int n) throws IOException; }

    private final Project project;
    private final MixSettings s;
    private final AudioDecoder.Progress pr;

    public Exporter(Project project, MixSettings settings, AudioDecoder.Progress pr) {
        this.project = project;
        this.s = settings;
        this.pr = pr;
    }

    public void export(File out, int format, int bitrateKbps, boolean normalize) throws IOException {
        float gain = 1f;
        if (normalize) {
            final float[] peak = {0f};
            render(new Sink() {
                @Override public void write(float[] L, float[] R, int n) {
                    float p = peak[0];
                    for (int i = 0; i < n; i++) {
                        float a = Math.abs(L[i]); if (a > p) p = a;
                        a = Math.abs(R[i]); if (a > p) p = a;
                    }
                    peak[0] = p;
                }
            }, 1f, 0f, 0.5f);
            if (peak[0] > 1e-4f) gain = Math.min(8f, 0.944f / peak[0]); // ‎-0.5dBFS
        }
        float p0 = normalize ? 0.5f : 0f;
        if (format == FORMAT_WAV) exportWav(out, gain, p0);
        else exportM4a(out, gain, bitrateKbps, p0);
    }

    /** רינדור כל ציר הזמן דרך שרשרת העיבוד. */
    private void render(Sink sink, final float gain, float progFrom, float progSpan) throws IOException {
        final Project.Edl e = project.edl;
        final TimelineRenderer tr = new TimelineRenderer();
        final int[] pos = {0};
        final float[] tl = new float[BLOCK], trr = new float[BLOCK];
        TimePitch.Source src = new TimePitch.Source() {
            @Override public void read(float[] l, float[] r, int n) {
                int done = 0;
                while (done < n) {
                    int c = Math.min(BLOCK, n - done);
                    tr.render(project, e, s, pos[0], tl, trr, c);
                    System.arraycopy(tl, 0, l, done, c);
                    System.arraycopy(trr, 0, r, done, c);
                    pos[0] += c;
                    done += c;
                }
            }
        };
        double tempo = s.tempo, pitch = s.pitchFactor();
        boolean bypass = Math.abs(tempo - 1) < 1e-4 && Math.abs(pitch - 1) < 1e-4;
        TimePitch tp = new TimePitch(src);
        tp.setParams(tempo, pitch);
        Effects fx = new Effects();
        long totalOut = (long) Math.ceil(e.length / tempo);
        long tail = (s.reverbOn || s.delayOn) ? SR * 2L : 0;
        long target = totalOut + tail;
        float[] L = new float[BLOCK], R = new float[BLOCK];
        long written = 0;
        while (written < target) {
            if (pr != null && pr.isCancelled()) throw new IOException("בוטל");
            int n = (int) Math.min(BLOCK, target - written);
            if (bypass) src.read(L, R, n); else tp.read(L, R, n);
            fx.process(L, R, n, s);
            if (gain != 1f) for (int i = 0; i < n; i++) { L[i] *= gain; R[i] *= gain; }
            fx.limit(L, R, n, s.limiterOn);
            sink.write(L, R, n);
            written += n;
            if (pr != null && (written & 0x3FFF) < BLOCK) pr.onProgress(progFrom + progSpan * written / (float) target);
        }
    }

    private void exportWav(File out, float gain, float p0) throws IOException {
        final OutputStream os = new BufferedOutputStream(new FileOutputStream(out), 1 << 16);
        final long[] bytes = {0};
        try {
            os.write(new byte[44]);
            final byte[] b = new byte[BLOCK * 4];
            render(new Sink() {
                @Override public void write(float[] L, float[] R, int n) throws IOException {
                    int k = 0;
                    for (int i = 0; i < n; i++) {
                        int l = Math.round(L[i] * 32767f), r = Math.round(R[i] * 32767f);
                        b[k++] = (byte) l; b[k++] = (byte) (l >> 8);
                        b[k++] = (byte) r; b[k++] = (byte) (r >> 8);
                    }
                    os.write(b, 0, k);
                    bytes[0] += k;
                }
            }, gain, p0, 1f - p0);
        } finally {
            os.close();
        }
        RandomAccessFile raf = new RandomAccessFile(out, "rw");
        try {
            ByteBuffer h = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);
            h.put(new byte[]{'R', 'I', 'F', 'F'}).putInt((int) (36 + bytes[0]))
                    .put(new byte[]{'W', 'A', 'V', 'E', 'f', 'm', 't', ' '})
                    .putInt(16).putShort((short) 1).putShort((short) 2).putInt(SR).putInt(SR * 4)
                    .putShort((short) 4).putShort((short) 16)
                    .put(new byte[]{'d', 'a', 't', 'a'}).putInt((int) bytes[0]);
            raf.seek(0);
            raf.write(h.array());
        } finally {
            raf.close();
        }
    }

    private void exportM4a(File out, float gain, int kbps, float p0) throws IOException {
        MediaFormat fmt = MediaFormat.createAudioFormat("audio/mp4a-latm", SR, 2);
        fmt.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC);
        fmt.setInteger(MediaFormat.KEY_BIT_RATE, kbps * 1000);
        fmt.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, BLOCK * 4 * 4);
        final MediaCodec codec = MediaCodec.createEncoderByType("audio/mp4a-latm");
        codec.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
        final MediaMuxer muxer = new MediaMuxer(out.getAbsolutePath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
        codec.start();
        final M4aState st = new M4aState();
        st.inBufs = codec.getInputBuffers();
        st.outBufs = codec.getOutputBuffers();
        try {
            render(new Sink() {
                @Override public void write(float[] L, float[] R, int n) throws IOException {
                    int i = 0;
                    while (i < n) {
                        int ii = codec.dequeueInputBuffer(10000);
                        if (ii < 0) { drain(codec, muxer, st, false); continue; }
                        ByteBuffer b = st.inBufs[ii];
                        ((java.nio.Buffer) b).clear();
                        b.order(ByteOrder.nativeOrder());
                        int cap = Math.min(n - i, b.capacity() / 4);
                        for (int k = 0; k < cap; k++) {
                            b.putShort((short) Math.round(L[i + k] * 32767f));
                            b.putShort((short) Math.round(R[i + k] * 32767f));
                        }
                        long pts = st.frames * 1000000L / SR;
                        codec.queueInputBuffer(ii, 0, cap * 4, pts, 0);
                        st.frames += cap;
                        i += cap;
                        drain(codec, muxer, st, false);
                    }
                }
            }, gain, p0, 1f - p0);
            int ii;
            while ((ii = codec.dequeueInputBuffer(10000)) < 0) drain(codec, muxer, st, false);
            codec.queueInputBuffer(ii, 0, 0, st.frames * 1000000L / SR, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
            drain(codec, muxer, st, true);
        } finally {
            try { codec.stop(); } catch (Exception ignored) { }
            codec.release();
            try { if (st.started) muxer.stop(); } catch (Exception ignored) { }
            muxer.release();
        }
        if (!st.started) throw new IOException("קידוד AAC נכשל");
    }

    private static final class M4aState {
        ByteBuffer[] inBufs, outBufs;
        long frames;
        int track = -1;
        boolean started;
        final MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
    }

    private static void drain(MediaCodec codec, MediaMuxer muxer, M4aState st, boolean untilEos) {
        int guard = 0;
        while (true) {
            int oi = codec.dequeueOutputBuffer(st.info, untilEos ? 10000 : 0);
            if (oi == MediaCodec.INFO_TRY_AGAIN_LATER) {
                if (!untilEos || ++guard > 500) return;
            } else if (oi == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                st.track = muxer.addTrack(codec.getOutputFormat());
                muxer.start();
                st.started = true;
            } else if (oi == MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED) {
                st.outBufs = codec.getOutputBuffers();
            } else if (oi >= 0) {
                ByteBuffer b = st.outBufs[oi];
                if ((st.info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) st.info.size = 0;
                if (st.info.size > 0 && st.started) {
                    ((java.nio.Buffer) b).position(st.info.offset);
                    ((java.nio.Buffer) b).limit(st.info.offset + st.info.size);
                    muxer.writeSampleData(st.track, b, st.info);
                }
                codec.releaseOutputBuffer(oi, false);
                if ((st.info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) return;
            }
        }
    }
}
