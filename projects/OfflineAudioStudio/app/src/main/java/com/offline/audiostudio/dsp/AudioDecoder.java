package com.offline.audiostudio.dsp;

import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.os.Build;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * מפענח כל קובץ שמע שהמכשיר תומך בו (MP3, WAV, M4A, AAC, FLAC, OGG) לקובץ PCM
 * סטריאו 16 ביט 44.1kHz – באופן מקומי לחלוטין בעזרת MediaCodec.
 */
public final class AudioDecoder {
    public static final int SR = 44100;

    public interface Progress {
        void onProgress(float p);
        boolean isCancelled();
    }

    public static final class Result {
        public int frames;
        public boolean mono; // האם הערוצים זהים (מקור מונו)
    }

    public static Result decode(String path, File out, final Progress pr) throws IOException {
        MediaExtractor ex = new MediaExtractor();
        MediaCodec codec = null;
        final PcmWriter w = new PcmWriter(out);
        final Result res = new Result();
        final double[] diff = new double[2];
        try {
            ex.setDataSource(path);
            int track = -1;
            MediaFormat fmt = null;
            for (int i = 0; i < ex.getTrackCount(); i++) {
                MediaFormat f = ex.getTrackFormat(i);
                String mime = f.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) { track = i; fmt = f; break; }
            }
            if (track < 0) throw new IOException("לא נמצא ערוץ שמע בקובץ");
            ex.selectTrack(track);
            String mime = fmt.getString(MediaFormat.KEY_MIME);
            long durUs = fmt.containsKey(MediaFormat.KEY_DURATION) ? fmt.getLong(MediaFormat.KEY_DURATION) : 0;
            int srcRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE);
            int ch = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            boolean isFloat = false;

            codec = MediaCodec.createDecoderByType(mime);
            codec.configure(fmt, null, null, 0);
            codec.start();
            ByteBuffer[] inBufs = codec.getInputBuffers();
            ByteBuffer[] outBufs = codec.getOutputBuffers();
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();

            StreamResampler rs = srcRate != SR ? new StreamResampler(srcRate, SR) : null;
            final StreamResampler.Sink sink = new StreamResampler.Sink() {
                @Override public void put(float l, float r) throws IOException {
                    w.write(l); w.write(r);
                    diff[0] += Math.abs(l - r);
                    diff[1] += Math.abs(l) + Math.abs(r);
                }
            };
            float[] tl = new float[4096], tr = new float[4096];
            boolean inEos = false;
            int idle = 0;
            while (true) {
                if (pr != null && pr.isCancelled()) throw new IOException("בוטל");
                if (!inEos) {
                    int ii = codec.dequeueInputBuffer(10000);
                    if (ii >= 0) {
                        ByteBuffer b = inBufs[ii];
                        ((java.nio.Buffer) b).clear();
                        int sz = ex.readSampleData(b, 0);
                        if (sz < 0) {
                            codec.queueInputBuffer(ii, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inEos = true;
                        } else {
                            long t = ex.getSampleTime();
                            codec.queueInputBuffer(ii, 0, sz, Math.max(0, t), 0);
                            ex.advance();
                            if (pr != null && durUs > 0) pr.onProgress(Math.min(1f, (float) t / durUs));
                        }
                    }
                }
                int oi = codec.dequeueOutputBuffer(info, 10000);
                if (oi >= 0) {
                    idle = 0;
                    ByteBuffer b = outBufs[oi];
                    if (info.size > 0) {
                        ((java.nio.Buffer) b).position(info.offset);
                        ((java.nio.Buffer) b).limit(info.offset + info.size);
                        ByteBuffer bb = b.slice().order(ByteOrder.nativeOrder());
                        int bytesPerSample = isFloat ? 4 : 2;
                        int frames = info.size / (bytesPerSample * ch);
                        if (tl.length < frames) { tl = new float[frames]; tr = new float[frames]; }
                        for (int f = 0; f < frames; f++) {
                            float l, r;
                            int base = f * ch * bytesPerSample;
                            if (isFloat) {
                                l = bb.getFloat(base);
                                r = ch > 1 ? bb.getFloat(base + 4) : l;
                            } else {
                                l = bb.getShort(base) / 32768f;
                                r = ch > 1 ? bb.getShort(base + 2) / 32768f : l;
                            }
                            tl[f] = l; tr[f] = r;
                        }
                        if (rs != null) rs.push(tl, tr, frames, sink);
                        else for (int f = 0; f < frames; f++) sink.put(tl[f], tr[f]);
                    }
                    ((java.nio.Buffer) b).clear();
                    codec.releaseOutputBuffer(oi, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break;
                } else if (oi == MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED) {
                    outBufs = codec.getOutputBuffers();
                } else if (oi == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat of = codec.getOutputFormat();
                    if (of.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        int nr = of.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                        if (nr != srcRate) {
                            srcRate = nr;
                            rs = srcRate != SR ? new StreamResampler(srcRate, SR) : null;
                        }
                    }
                    if (of.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) ch = of.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                    if (Build.VERSION.SDK_INT >= 24 && of.containsKey("pcm-encoding")) {
                        isFloat = of.getInteger("pcm-encoding") == 4;
                    }
                } else if (inEos && ++idle > 300) {
                    break; // הגנה מפני מפענח שלא מחזיר EOS
                }
            }
            if (rs != null) rs.flush(sink);
        } finally {
            try { w.close(); } catch (IOException ignored) { }
            if (codec != null) {
                try { codec.stop(); } catch (Exception ignored) { }
                codec.release();
            }
            ex.release();
        }
        res.frames = (int) (w.samplesWritten / 2);
        res.mono = diff[1] > 0 && diff[0] / diff[1] < 0.002;
        if (res.frames == 0) throw new IOException("לא ניתן לפענח את הקובץ");
        return res;
    }
}
