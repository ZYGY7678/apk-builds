package com.simple.contacts;

import android.app.Notification;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.MediaRecorder;
import android.os.Environment;
import android.os.IBinder;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Records the active phone call to a file while the call is connected. */
public class CallRecordService extends Service {
    private static final int NOTIF = 4102;
    private MediaRecorder recorder;
    private File file;

    static boolean enabled(Context c) {
        return c.getApplicationContext().getSharedPreferences("settings", 0).getInt("rec_auto", 0) != 0;
    }

    static int source(Context c) {
        return c.getApplicationContext().getSharedPreferences("settings", 0).getInt("rec_source", 0);
    }

    static void startIfEnabled(Context c, String number, int dir) {
        if (!enabled(c)) {
            return;
        }
        try {
            Intent s = new Intent(c, CallRecordService.class);
            s.putExtra("number", number);
            s.putExtra("dir", dir);
            c.startService(s);
        } catch (Throwable ignored) {
        }
    }

    static void stop(Context c) {
        try {
            c.stopService(new Intent(c, CallRecordService.class));
        } catch (Throwable ignored) {
        }
    }

    static File dir(Context c) {
        File d = new File(Environment.getExternalStorageDirectory(), "CallRecordings");
        if (!d.exists()) {
            d.mkdirs();
        }
        if (d.isDirectory() && d.canWrite()) {
            return d;
        }
        File alt = c.getExternalFilesDir(null);
        if (alt == null) {
            alt = c.getFilesDir();
        }
        File d2 = new File(alt, "CallRecordings");
        d2.mkdirs();
        return d2;
    }

    private static String clean(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (Character.isLetterOrDigit(ch) || ch == '+' || ch == '-' || ch == '_') {
                b.append(ch);
            }
        }
        return b.length() == 0 ? "unknown" : b.toString();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (recorder != null) {
            return START_NOT_STICKY;
        }
        try {
            Notification.Builder nb = new Notification.Builder(this)
                .setSmallIcon(getResources().getIdentifier("ic_dialer", "mipmap", getPackageName()))
                .setContentTitle("מקליט שיחה")
                .setOngoing(true);
            startForeground(NOTIF, nb.build());
        } catch (Throwable ignored) {
        }
        String number = intent == null ? "" : intent.getStringExtra("number");
        int dir = intent == null ? 2 : intent.getIntExtra("dir", 2);
        if (number == null || number.length() == 0 || number.startsWith("-")) {
            number = "private";
        }
        String base = clean(number) + "_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date())
            + (dir == 1 ? "_in" : "_out");
        if (!begin(base)) {
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    private boolean begin(String base) {
        int pref = source(this);
        int[] sources;
        if (pref == 1) {
            sources = new int[] {MediaRecorder.AudioSource.MIC};
        } else if (pref == 2) {
            sources = new int[] {4};
        } else if (pref == 3) {
            sources = new int[] {7};
        } else {
            sources = new int[] {4, 7, MediaRecorder.AudioSource.MIC};
        }
        File d = dir(this);
        for (int s = 0; s < sources.length; s++) {
            for (int fmt = 0; fmt < 2; fmt++) {
                MediaRecorder r = new MediaRecorder();
                File f = new File(d, base + (fmt == 0 ? ".m4a" : ".3gp"));
                try {
                    r.setAudioSource(sources[s]);
                    if (fmt == 0) {
                        r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
                        r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
                        r.setAudioSamplingRate(16000);
                        r.setAudioEncodingBitRate(32000);
                    } else {
                        r.setOutputFormat(MediaRecorder.OutputFormat.THREE_GPP);
                        r.setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB);
                    }
                    r.setOutputFile(f.getAbsolutePath());
                    r.prepare();
                    r.start();
                    recorder = r;
                    file = f;
                    return true;
                } catch (Throwable t) {
                    try {
                        r.release();
                    } catch (Throwable ignored) {
                    }
                    if (f.exists()) {
                        f.delete();
                    }
                }
            }
        }
        return false;
    }

    @Override
    public void onDestroy() {
        MediaRecorder r = recorder;
        recorder = null;
        if (r != null) {
            try {
                r.stop();
            } catch (Throwable ignored) {
            }
            try {
                r.release();
            } catch (Throwable ignored) {
            }
            if (file != null && file.exists() && file.length() < 1500L) {
                file.delete();
            }
        }
        try {
            stopForeground(true);
        } catch (Throwable ignored) {
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}