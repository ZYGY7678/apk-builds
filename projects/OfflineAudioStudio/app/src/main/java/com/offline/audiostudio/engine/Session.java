package com.offline.audiostudio.engine;

import android.content.Context;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;

import com.offline.audiostudio.dsp.AudioDecoder;
import com.offline.audiostudio.dsp.PcmFile;
import com.offline.audiostudio.dsp.StemSeparator;

import java.io.File;
import java.io.IOException;

/** מצב האפליקציה (יחיד) – שורד סיבוב מסך ומעבר בין מסכים. */
public final class Session {
    private static Session instance;

    public static synchronized Session get(Context c) {
        if (instance == null) instance = new Session(c.getApplicationContext());
        return instance;
    }

    public interface Listener { void onPlaybackEnded(); }

    private final Context app;
    private final Handler main = new Handler(Looper.getMainLooper());
    public volatile Project project;
    public final MixSettings settings = new MixSettings();
    public final PlaybackEngine engine;
    public volatile Listener listener;

    // מצב משימת רקע
    public volatile boolean taskRunning;
    public volatile String taskName = "";
    public volatile float taskProgress;
    public volatile boolean taskCancel;
    public volatile String taskMessage;   // הודעה לאחר סיום (להצגה פעם אחת)
    public volatile boolean taskFailed;

    public volatile boolean qualityMode = true;
    public volatile boolean cleanTails = true;
    private int counter;

    public volatile Recorder recorder;

    private Session(Context app) {
        this.app = app;
        engine = new PlaybackEngine(this);
        engine.start();
    }

    void onPlaybackEnded() {
        main.post(new Runnable() {
            @Override public void run() {
                Listener l = listener;
                if (l != null) l.onPlaybackEnded();
            }
        });
    }

    public File workDir() {
        File base = app.getExternalFilesDir(null);
        if (base == null) base = app.getFilesDir();
        File d = new File(base, "work");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public File takesDir() {
        File d = new File(workDir(), "takes");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public File defaultExportDir() {
        File music = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC);
        File d = new File(music, "סטודיו אודיו");
        if ((d.exists() || d.mkdirs()) && d.canWrite()) return d;
        File f = app.getExternalFilesDir(Environment.DIRECTORY_MUSIC);
        if (f == null) f = app.getFilesDir();
        if (!f.exists()) f.mkdirs();
        return f;
    }

    private static void deleteRec(File f) {
        File[] ch = f.listFiles();
        if (ch != null) for (File c : ch) deleteRec(c);
        f.delete();
    }

    private final AudioDecoder.Progress progress = new AudioDecoder.Progress() {
        @Override public void onProgress(float p) { taskProgress = p; }
        @Override public boolean isCancelled() { return taskCancel; }
    };

    private interface Job { String run() throws Exception; }

    private boolean runTask(final String name, final Job job) {
        if (taskRunning) return false;
        taskRunning = true;
        taskCancel = false;
        taskName = name;
        taskProgress = 0;
        taskMessage = null;
        taskFailed = false;
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    taskMessage = job.run();
                } catch (Throwable t) {
                    taskFailed = true;
                    String m = t.getMessage();
                    if (t instanceof OutOfMemoryError) m = "אין מספיק זיכרון לביצוע הפעולה";
                    taskMessage = taskCancel ? "הפעולה בוטלה" : ("שגיאה: " + (m != null ? m : t.getClass().getSimpleName()));
                } finally {
                    taskRunning = false;
                }
            }
        }, "Task").start();
        return true;
    }

    private Project.Source loadSource(String path, String stage) throws IOException {
        File f = new File(path);
        taskName = stage + f.getName();
        File out = new File(workDir(), "src" + (++counter) + "_" + System.currentTimeMillis() + ".pcm");
        AudioDecoder.Result r = AudioDecoder.decode(path, out, progress);
        PcmFile pcm = new PcmFile(out, 2);
        byte[] peaks = computePeaks(pcm);
        String name = f.getName();
        int dot = name.lastIndexOf('.');
        if (dot > 0) name = name.substring(0, dot);
        return new Project.Source(name, path, pcm, r.mono, peaks);
    }

    private static byte[] computePeaks(PcmFile pcm) {
        int blocks = (pcm.frames + Project.PEAK_BLOCK - 1) / Project.PEAK_BLOCK;
        byte[] p = new byte[Math.max(1, blocks)];
        for (int b = 0; b < blocks; b++) {
            int s = b * Project.PEAK_BLOCK, e = Math.min(pcm.frames, s + Project.PEAK_BLOCK);
            float m = 0;
            for (int i = s; i < e; i += 2) {
                float a = Math.max(Math.abs(pcm.left(i)), Math.abs(pcm.right(i)));
                if (a > m) m = a;
            }
            p[b] = (byte) Math.min(127, Math.round(m * 127));
        }
        return p;
    }

    /** פתיחת קובץ חדש כפרויקט. */
    public boolean openFile(final String path) {
        return runTask("טוען…", new Job() {
            @Override public String run() throws Exception {
                engine.pause();
                stopRecordingQuietly();
                File wd = workDir();
                File[] old = wd.listFiles();
                if (old != null) for (File f : old) deleteRec(f);
                Project.Source s = loadSource(path, "מפענח: ");
                project = new Project(s, workDir());
                settings.loopA = -1; settings.loopB = -1; settings.loopOn = false;
                engine.seek(0);
                return null;
            }
        });
    }

    private void separateSource(Project.Source s, int idx, int count) throws IOException {
        File[] out = new File[4];
        String[] tag = {"voc", "oth", "bas", "drm"};
        long t = System.currentTimeMillis();
        for (int i = 0; i < 4; i++) out[i] = new File(workDir(), "stem" + (++counter) + "_" + tag[i] + "_" + t + ".pcm");
        taskName = count > 1 ? ("מפריד ערוצים (" + idx + "/" + count + "): " + s.name) : ("מפריד ערוצים: " + s.name);
        taskProgress = 0;
        StemSeparator.separate(s.mix, out, qualityMode, cleanTails, new StemSeparator.ModelSource() {
            @Override public java.io.InputStream open() throws IOException { return app.getAssets().open(StemSeparator.MODEL_ASSET); }
        }, progress);
        PcmFile[] stems = new PcmFile[4];
        for (int i = 0; i < 4; i++) stems[i] = new PcmFile(out[i], 2);
        s.stems = stems;
    }

    private void separateMissing(Project p) throws IOException {
        int count = 0;
        for (Project.Source s : p.sources) if (s.stems == null) count++;
        int i = 0;
        for (Project.Source s : p.sources) {
            if (s.stems != null) continue;
            separateSource(s, ++i, count);
        }
    }

    /** הפרדת קול ומוזיקה לכל המקורות שטרם הופרדו. applyPlayback = השתקת השירה לאחר ההפרדה. */
    public boolean separateAll(final boolean applyPlayback) {
        final Project p = project;
        if (p == null) return false;
        return runTask("מפריד קול ומוזיקה…", new Job() {
            @Override public String run() throws Exception {
                separateMissing(p);
                if (applyPlayback) applyMode(MODE_PLAYBACK);
                return "ההפרדה הושלמה – אפשר לשמור קול או מוזיקה";
            }
        });
    }

    /** מיזוג קובץ נוסף לסוף ציר הזמן (ומפריד גם אותו אם הפרויקט מופרד). */
    public boolean appendFile(final String path) {
        final Project p = project;
        if (p == null) return false;
        return runTask("טוען…", new Job() {
            @Override public String run() throws Exception {
                Project.Source s = loadSource(path, "מפענח: ");
                if (p.anySeparated()) separateSource(s, 1, 1);
                p.append(s);
                return "הקובץ צורף לסוף הרצועה";
            }
        });
    }

    public static final int PART_MIX = 0, PART_MUSIC = 1, PART_VOCALS = 2;

    /**
     * ייצוא. part: PART_MIX = לפי המערבל, PART_MUSIC = מוזיקה בלבד (ללא קול), PART_VOCALS = קול בלבד.
     * אם נבחר קול/מוזיקה והקובץ עוד לא הופרד – ההפרדה מתבצעת קודם, באותה פעולה.
     */
    public boolean export(final File out, final int format, final int kbps, final boolean normalize, final int part) {
        final Project p = project;
        if (p == null) return false;
        return runTask("מייצא: " + out.getName(), new Job() {
            @Override public String run() throws Exception {
                if (part != PART_MIX && !p.isSeparated()) separateMissing(p);
                MixSettings es = settings.copy();
                if (part == PART_MUSIC) {
                    for (int i = 0; i < 4; i++) { es.solo[i] = false; es.mute[i] = false; }
                    es.mute[StemSeparator.VOCALS] = true;
                    es.overdubMute = true;
                } else if (part == PART_VOCALS) {
                    for (int i = 0; i < 4; i++) { es.solo[i] = false; es.mute[i] = false; }
                    es.solo[StemSeparator.VOCALS] = true;
                    if (es.gain[StemSeparator.VOCALS] <= 0f) es.gain[StemSeparator.VOCALS] = 1f;
                    es.overdubMute = true;
                }
                taskName = "מייצא: " + out.getName();
                taskProgress = 0;
                try {
                    new Exporter(p, es, progress).export(out, format, kbps, normalize);
                } catch (Exception e) {
                    out.delete();
                    throw e;
                }
                return "נשמר: " + out.getAbsolutePath();
            }
        });
    }

    public static final int MODE_PLAYBACK = 0, MODE_RHYTHM = 1, MODE_HARMONIC = 2, MODE_ACAPELLA = 3, MODE_ALL = 4;

    public void applyMode(int mode) {
        MixSettings s = settings;
        for (int i = 0; i < 4; i++) { s.solo[i] = false; s.mute[i] = false; }
        switch (mode) {
            case MODE_PLAYBACK: s.mute[StemSeparator.VOCALS] = true; break;
            case MODE_RHYTHM:
                s.mute[StemSeparator.VOCALS] = true; s.mute[StemSeparator.OTHER] = true; break;
            case MODE_HARMONIC:
                s.mute[StemSeparator.VOCALS] = true; s.mute[StemSeparator.DRUMS] = true; break;
            case MODE_ACAPELLA: s.solo[StemSeparator.VOCALS] = true; break;
            default: break;
        }
    }

    // ---------------- הקלטה ----------------
    public void startRecording() throws IOException {
        Project p = project;
        if (p == null || recorder != null) return;
        settings.tempo = 1f; // ההקלטה מיושרת לציר הזמן במהירות מקורית
        boolean wasPlaying = engine.isPlaying();
        int inLat = settings.latencyMs * AudioDecoder.SR / 1000;
        int start = wasPlaying ? engine.getPosition() - inLat
                : engine.getPosition() - engine.outputLatencyFrames() - inLat;
        File f = new File(takesDir(), "take_" + System.currentTimeMillis() + ".pcm");
        Recorder r = new Recorder(f, start);
        r.start();
        recorder = r;
        if (!wasPlaying) engine.play(false);
    }

    public Project.Take stopRecording() throws IOException {
        Recorder r = recorder;
        recorder = null;
        if (r == null) return null;
        Project.Take t = r.stop();
        Project p = project;
        if (t != null && p != null) p.takes.add(t);
        return t;
    }

    private void stopRecordingQuietly() {
        try { stopRecording(); } catch (Exception ignored) { }
    }
}
