package app.offlinetts;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.ArrayBlockingQueue;

/**
 * Pipeline for slow phones: one thread synthesizes sentences ahead (at most 2 buffered, to cap RAM),
 * another plays them. While sentence N plays, N+1 is already being generated.
 */
public class NeuralEngine implements ReaderEngine {

    private static final class Chunk {
        final int index;
        final short[] pcm;

        Chunk(int index, short[] pcm) {
            this.index = index;
            this.pcm = pcm;
        }
    }

    private static final Chunk END = new Chunk(-1, null);

    private final Synthesizer synth;
    private volatile Listener listener;
    private volatile float speed = 1f;
    private Session session;

    public NeuralEngine(Synthesizer synth) {
        this.synth = synth;
    }

    @Override
    public void setListener(Listener l) {
        listener = l;
        if (l != null) l.onReady(true, "מוכן");
    }

    @Override
    public void setLanguage(Locale locale) {
        // The voice (and its language) is decided by the loaded model.
    }

    @Override
    public void setSpeed(float s) {
        speed = s;
    }

    @Override
    public synchronized void speak(List<String> sentences, int startIndex) {
        stop();
        session = new Session(sentences, startIndex);
        session.start();
    }

    @Override
    public synchronized void stop() {
        if (session != null) {
            session.cancel();
            session = null;
        }
    }

    @Override
    public synchronized void shutdown() {
        stop();
        synchronized (synth) {
            synth.release();
        }
    }

    private final class Session {
        final List<String> sentences;
        final int start;
        final ArrayBlockingQueue<Chunk> queue = new ArrayBlockingQueue<Chunk>(2);
        volatile boolean cancelled = false;
        volatile AudioTrack track;
        Thread producer;
        Thread player;

        Session(List<String> sentences, int start) {
            this.sentences = sentences;
            this.start = start;
        }

        void start() {
            producer = new Thread(new Runnable() {
                @Override
                public void run() {
                    produce();
                }
            }, "tts-producer");
            player = new Thread(new Runnable() {
                @Override
                public void run() {
                    play();
                }
            }, "tts-player");
            producer.start();
            player.start();
        }

        void cancel() {
            cancelled = true;
            if (producer != null) producer.interrupt();
            if (player != null) player.interrupt();
            AudioTrack t = track;
            if (t != null) {
                try {
                    t.pause();
                    t.flush();
                } catch (Exception ignored) {
                }
            }
        }

        void fail(String msg) {
            if (cancelled) return;
            cancel();
            Listener l = listener;
            if (l != null) l.onError(msg);
        }

        void produce() {
            try {
                for (int i = start; i < sentences.size() && !cancelled; i++) {
                    short[] pcm;
                    synchronized (synth) {
                        if (cancelled) return;
                        pcm = synth.synthesize(sentences.get(i), speed);
                    }
                    if (pcm == null || pcm.length == 0) continue;
                    queue.put(new Chunk(i, pcm));
                }
                if (!cancelled) queue.put(END);
            } catch (InterruptedException e) {
                // cancelled
            } catch (OutOfMemoryError e) {
                fail("חסר זיכרון");
            } catch (Exception e) {
                fail("שגיאת הקראה: " + e.getMessage());
            }
        }

        void play() {
            int rate = synth.sampleRate();
            int min = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT);
            int bufBytes = Math.max(min, rate);
            AudioTrack t = new AudioTrack(AudioManager.STREAM_MUSIC, rate,
                    AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT,
                    bufBytes, AudioTrack.MODE_STREAM);
            if (t.getState() != AudioTrack.STATE_INITIALIZED) {
                try {
                    t.release();
                } catch (Exception ignored) {
                }
                fail("שגיאת אודיו");
                return;
            }
            track = t;
            try {
                t.play();
                while (!cancelled) {
                    Chunk c = queue.take();
                    if (c == END) break;
                    if (cancelled) break;
                    Listener l = listener;
                    if (l != null) l.onSentenceStart(c.index);
                    int off = 0;
                    while (off < c.pcm.length && !cancelled) {
                        int n = t.write(c.pcm, off, Math.min(c.pcm.length - off, 4096));
                        if (n <= 0) break;
                        off += n;
                    }
                }
                if (!cancelled) {
                    Thread.sleep(bufBytes * 1000L / (rate * 2L) + 100);
                }
            } catch (InterruptedException e) {
                // cancelled
            } catch (Exception e) {
                fail("שגיאת השמעה");
            } finally {
                track = null;
                try {
                    t.stop();
                } catch (Exception ignored) {
                }
                try {
                    t.release();
                } catch (Exception ignored) {
                }
            }
            if (!cancelled) {
                Listener l = listener;
                if (l != null) l.onFinished();
            }
        }
    }
}
