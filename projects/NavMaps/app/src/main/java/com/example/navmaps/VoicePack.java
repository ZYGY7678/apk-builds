package com.example.navmaps;

import android.content.Context;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.MediaRecorder;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * הקלטות קוליות של הוראות הניווט הבסיסיות (כמו ב-Waze): שמירה, השמעה ברצף, והקלטה.
 * כל הוראה היא קובץ אחד, לפי מפתח (למשל turn_right).
 */
final class VoicePack {
    private VoicePack() {}

    static final class Phrase {
        final String key, text, group;
        Phrase(String group, String key, String text) { this.group = group; this.key = key; this.text = text; }
    }

    static final Phrase[] ALL = {
        new Phrase("מרחק לפני הפנייה", "lead_300", "בעוד שלוש מאות מטר"),
        new Phrase("מרחק לפני הפנייה", "lead_200", "בעוד מאתיים מטר"),
        new Phrase("מרחק לפני הפנייה", "lead_100", "בעוד מאה מטר"),

        new Phrase("פניות", "turn_right", "פנה ימינה"),
        new Phrase("פניות", "turn_left", "פנה שמאלה"),
        new Phrase("פניות", "slight_right", "פנה קלות ימינה"),
        new Phrase("פניות", "slight_left", "פנה קלות שמאלה"),
        new Phrase("פניות", "sharp_right", "פנה בחדות ימינה"),
        new Phrase("פניות", "sharp_left", "פנה בחדות שמאלה"),
        new Phrase("פניות", "straight", "המשך ישר"),
        new Phrase("פניות", "uturn", "פנה פניית פרסה"),
        new Phrase("פניות", "keep_right", "בפיצול, החזק ימינה"),
        new Phrase("פניות", "keep_left", "בפיצול, החזק שמאלה"),
        new Phrase("פניות", "merge_right", "השתלב ימינה"),
        new Phrase("פניות", "merge_left", "השתלב שמאלה"),

        new Phrase("כיכר", "roundabout_enter", "היכנס לכיכר"),
        new Phrase("כיכר", "roundabout_1", "בכיכר, צא ביציאה הראשונה"),
        new Phrase("כיכר", "roundabout_2", "בכיכר, צא ביציאה השנייה"),
        new Phrase("כיכר", "roundabout_3", "בכיכר, צא ביציאה השלישית"),
        new Phrase("כיכר", "roundabout_4", "בכיכר, צא ביציאה הרביעית"),
        new Phrase("כיכר", "roundabout_5", "בכיכר, צא ביציאה החמישית"),

        new Phrase("כללי", "start", "אנחנו מוכנים, בוא נצא לדרך"),
        new Phrase("כללי", "depart", "התחל בנסיעה"),
        new Phrase("כללי", "recalc", "מחשב מסלול מחדש"),
        new Phrase("כללי", "arrive", "הגעת ליעד"),
    };

    private static final String[] EXTS = {"m4a", "3gp"};

    static File dir(Context c) {
        File d = new File(c.getFilesDir(), "voices");
        if (!d.isDirectory()) d.mkdirs();
        return d;
    }

    static File find(Context c, String key) {
        for (String e : EXTS) {
            File f = new File(dir(c), key + "." + e);
            if (f.isFile() && f.length() > 500) return f;
        }
        return null;
    }

    static boolean hasAll(Context c, List<String> keys) {
        if (keys == null || keys.isEmpty()) return false;
        for (String k : keys) if (find(c, k) == null) return false;
        return true;
    }

    static int countRecorded(Context c) {
        int n = 0;
        for (Phrase p : ALL) if (find(c, p.key) != null) n++;
        return n;
    }

    static void delete(Context c, String key) {
        for (String e : EXTS) new File(dir(c), key + "." + e).delete();
    }

    // ===================== השמעה =====================
    static final class Player {
        private MediaPlayer mp;
        private final ArrayList<File> queue = new ArrayList<File>();

        /** משמיע את ההקלטות ברצף. מחזיר false אם חסרה הקלטה (ואז לא משמיע כלום). */
        boolean play(Context c, List<String> keys) {
            stop();
            ArrayList<File> files = new ArrayList<File>();
            for (String k : keys) {
                File f = find(c, k);
                if (f == null) return false;
                files.add(f);
            }
            queue.addAll(files);
            next();
            return true;
        }

        private void next() {
            release();
            if (queue.isEmpty()) return;
            File f = queue.remove(0);
            try {
                mp = new MediaPlayer();
                mp.setAudioStreamType(AudioManager.STREAM_MUSIC);
                mp.setDataSource(f.getAbsolutePath());
                mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                    public void onCompletion(MediaPlayer m) { next(); }
                });
                mp.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                    public boolean onError(MediaPlayer m, int what, int extra) { next(); return true; }
                });
                mp.prepare();
                mp.start();
            } catch (Throwable t) {
                next();
            }
        }

        private void release() {
            if (mp != null) {
                try { mp.setOnCompletionListener(null); mp.setOnErrorListener(null); mp.stop(); } catch (Throwable ignored) {}
                try { mp.release(); } catch (Throwable ignored) {}
                mp = null;
            }
        }

        void stop() {
            queue.clear();
            release();
        }
    }

    // ===================== הקלטה =====================
    static final class Recorder {
        private MediaRecorder mr;
        private File tmp;
        private boolean aac;

        /** מתחיל הקלטה לקובץ זמני. מנסה AAC, ואם המכשיר לא תומך – AMR. */
        boolean start(Context c, String key) {
            cancel();
            tmp = new File(dir(c), key + ".tmp");
            if (tryStart(true)) return true;
            return tryStart(false);
        }

        private boolean tryStart(boolean useAac) {
            try {
                tmp.delete();
                mr = new MediaRecorder();
                mr.setAudioSource(MediaRecorder.AudioSource.MIC);
                if (useAac) {
                    mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
                    mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
                    mr.setAudioSamplingRate(44100);
                    mr.setAudioEncodingBitRate(64000);
                } else {
                    mr.setOutputFormat(MediaRecorder.OutputFormat.THREE_GPP);
                    mr.setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB);
                }
                mr.setOutputFile(tmp.getAbsolutePath());
                mr.prepare();
                mr.start();
                aac = useAac;
                return true;
            } catch (Throwable t) {
                try { mr.release(); } catch (Throwable ignored) {}
                mr = null;
                return false;
            }
        }

        /** עוצר ושומר ל-key. מחזיר true אם נשמר קובץ תקין. */
        boolean stopAndSave(Context c, String key) {
            if (mr == null) return false;
            boolean ok = true;
            try { mr.stop(); } catch (Throwable t) { ok = false; }
            try { mr.release(); } catch (Throwable ignored) {}
            mr = null;
            if (!ok || tmp == null || !tmp.isFile() || tmp.length() < 500) {
                if (tmp != null) tmp.delete();
                return false;
            }
            delete(c, key);
            File dest = new File(dir(c), key + (aac ? ".m4a" : ".3gp"));
            if (!tmp.renameTo(dest)) { tmp.delete(); return false; }
            return true;
        }

        void cancel() {
            if (mr != null) {
                try { mr.stop(); } catch (Throwable ignored) {}
                try { mr.release(); } catch (Throwable ignored) {}
                mr = null;
            }
            if (tmp != null) tmp.delete();
        }
    }
}