package com.example.keypadorgan;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import com.example.separator.ChannelSeparator;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;

/** Decodes a song (MP3/AAC/OGG/...) in a background thread, runs it through ChannelSeparator, plays it. */
public class SongPlayer {
    public volatile int mode = ChannelSeparator.BOTH;   // VOCALS / MUSIC / BOTH - changeable while playing
    public volatile String state = "";
    public Runnable onChange;
    volatile boolean run;
    Thread th;

    void st(String s) {
        state = s;
        if (onChange != null) onChange.run();
    }

    public void play(final String path) {
        stop();
        run = true;
        th = new Thread(new Runnable() { public void run() { decode(path); } });
        th.start();
    }

    public void stop() {
        run = false;
        if (th != null) {
            try { th.join(2000); } catch (Exception e) { }
            th = null;
        }
        st("");
    }

    void decode(String path) {
        MediaExtractor ex = new MediaExtractor();
        MediaCodec codec = null;
        AudioTrack track = null;
        try {
            ex.setDataSource(path);
            int ti = -1;
            MediaFormat f = null;
            for (int i = 0; i < ex.getTrackCount(); i++) {
                MediaFormat tf = ex.getTrackFormat(i);
                if (tf.getString(MediaFormat.KEY_MIME).startsWith("audio/")) { ti = i; f = tf; break; }
            }
            if (ti < 0) { st("קובץ לא נתמך"); return; }
            ex.selectTrack(ti);
            codec = MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME));
            codec.configure(f, null, null, 0);
            codec.start();
            ByteBuffer[] inB = codec.getInputBuffers(), outB = codec.getOutputBuffers();
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            int sr = f.getInteger(MediaFormat.KEY_SAMPLE_RATE), ch = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            ChannelSeparator sep = null;
            boolean inDone = false, outDone = false;
            while (run && !outDone) {
                if (!inDone) {
                    int ii = codec.dequeueInputBuffer(10000);
                    if (ii >= 0) {
                        int sz = ex.readSampleData(inB[ii], 0);
                        if (sz < 0) {
                            codec.queueInputBuffer(ii, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inDone = true;
                        } else {
                            codec.queueInputBuffer(ii, 0, sz, ex.getSampleTime(), 0);
                            ex.advance();
                        }
                    }
                }
                int oi = codec.dequeueOutputBuffer(info, 10000);
                if (oi >= 0) {
                    if (info.size > 0) {
                        ByteBuffer b = outB[oi];
                        b.position(info.offset);
                        b.limit(info.offset + info.size);
                        ShortBuffer sb = b.order(ByteOrder.nativeOrder()).asShortBuffer();
                        short[] raw = new short[sb.remaining()];
                        sb.get(raw);
                        if (sep == null) {
                            sep = new ChannelSeparator(sr);
                            int mb = AudioTrack.getMinBufferSize(sr, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT);
                            track = new AudioTrack(AudioManager.STREAM_MUSIC, sr, AudioFormat.CHANNEL_OUT_STEREO,
                                    AudioFormat.ENCODING_PCM_16BIT, Math.max(mb, sr), AudioTrack.MODE_STREAM);
                            track.setStereoVolume(.7f, .7f);
                            track.play();
                            st(ch == 1 ? "מונו - אין הפרדה" : "מנגן");
                        }
                        int frames = raw.length / ch;
                        short[] s = new short[frames * 2], o = new short[frames * 2];
                        for (int i = 0; i < frames; i++) {
                            s[2 * i] = raw[i * ch];
                            s[2 * i + 1] = ch > 1 ? raw[i * ch + 1] : raw[i * ch];
                        }
                        sep.setMode(mode);
                        sep.process(s, frames, o);
                        track.write(o, 0, o.length);
                    }
                    codec.releaseOutputBuffer(oi, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outDone = true;
                } else if (oi == MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED) {
                    outB = codec.getOutputBuffers();
                } else if (oi == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat nf = codec.getOutputFormat();
                    int nsr = nf.getInteger(MediaFormat.KEY_SAMPLE_RATE), nch = nf.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                    if (nsr != sr || nch != ch) {
                        sr = nsr; ch = nch; sep = null;
                        if (track != null) { track.stop(); track.release(); track = null; }
                    }
                }
            }
            if (run) {
                Thread.sleep(300);
                st("נגמר");
            }
        } catch (Exception e) {
            st("שגיאה");
        } finally {
            try { if (track != null) { if (!run) { track.pause(); track.flush(); } track.stop(); track.release(); } } catch (Exception e) { }
            try { if (codec != null) { codec.stop(); codec.release(); } } catch (Exception e) { }
            try { ex.release(); } catch (Exception e) { }
        }
    }
}