package com.tzintuk.auto;

import android.content.Context;
import android.media.MediaRecorder;
import android.os.Environment;

import java.io.File;

public class Recorder {
    private MediaRecorder r;
    private File file;
    static String err = "";

    public static File dir(Context c) {
        File d;
        if (Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState())) {
            d = new File(Environment.getExternalStorageDirectory(), "TzintukRecordings");
        } else {
            d = c.getFilesDir();
        }
        d.mkdirs();
        return d;
    }

    public static File newFile(Context c, String num) {
        String d = Prefs.digits(num);
        if (d.length() == 0) d = "x";
        return new File(dir(c), "tz_" + d + "_" + System.currentTimeMillis() + ".m4a");
    }

    public static String senderName(Context c, File f) {
        String[] p = f.getName().split("_");
        if (p.length < 3 || p[1].equals("x")) return "קו לא מזוהה";
        return Prefs.nameFor(c, p[1]);
    }

    /** Records the call audio itself (VOICE_CALL). Needs CAPTURE_AUDIO_OUTPUT, i.e. a privileged system app. */
    public synchronized boolean start(Context c, File out) {
        try {
            r = new MediaRecorder();
            r.setAudioSource(MediaRecorder.AudioSource.VOICE_CALL);
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            r.setAudioSamplingRate(16000);
            r.setAudioEncodingBitRate(32000);
            r.setOutputFile(out.getAbsolutePath());
            r.prepare();
            r.start();
            file = out;
            err = "";
            return true;
        } catch (Exception e) {
            err = String.valueOf(e);
            try { r.release(); } catch (Exception ignored) {}
            r = null;
            out.delete();
            return false;
        }
    }

    public synchronized void stop(Context c) {
        if (r != null) {
            try { r.stop(); } catch (Exception e) { if (file != null) file.delete(); }
            try { r.release(); } catch (Exception ignored) {}
            r = null;
            if (file != null && file.exists() && file.length() < 2048) file.delete();
        }
        file = null;
    }
}