package com.tzintuk.auto;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.telecom.TelecomManager;
import android.telephony.TelephonyManager;

public class TzintukService extends Service {
    public static final String ACT_RING = "ring";
    private static final String ACC = "com.tzintuk.auto/com.tzintuk.auto.RecAccessibilityService";

    private final Handler h = new Handler();
    private final Recorder rec = new Recorder();
    private TelephonyManager tm;
    private AudioManager am;
    private int savedRinger = -1;
    private boolean busy, resolving;
    private long startedAt;
    private boolean sentDtmf;
    private String num;

    @Override
    public IBinder onBind(Intent i) { return null; }

    @Override
    public void onCreate() {
        tm = (TelephonyManager) getSystemService(Context.TELEPHONY_SERVICE);
        am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        RootShell.run("true"); // pre-open su so answering is instant
        String pkg = getPackageName();
        if (Build.VERSION.SDK_INT >= 23) {
            String[] perms = {"READ_PHONE_STATE", "READ_CALL_LOG", "RECORD_AUDIO", "WRITE_EXTERNAL_STORAGE", "ANSWER_PHONE_CALLS"};
            for (String p : perms) RootShell.run("pm grant " + pkg + " android.permission." + p + " 2>/dev/null");
            RootShell.run("dumpsys deviceidle whitelist +" + pkg + " >/dev/null 2>&1");
            RootShell.run("cmd notification allow_dnd " + pkg + " >/dev/null 2>&1"); // lets us silence the ringer
        }
        if (Build.VERSION.SDK_INT >= 29) {
            // Android 10+ silences the mic for normal apps during calls; accessibility services are exempt.
            RootShell.run("cur=$(settings get secure enabled_accessibility_services)\n"
                    + "case \"$cur\" in *RecAccessibilityService*) ;; *)\n"
                    + "if [ -z \"$cur\" ] || [ \"$cur\" = null ]; then n=" + ACC + "; else n=\"$cur:" + ACC + "\"; fi\n"
                    + "settings put secure enabled_accessibility_services \"$n\";; esac\n"
                    + "settings put secure accessibility_enabled 1");
        }
    }

    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        if (i != null && ACT_RING.equals(i.getAction())) handleRing(i.getStringExtra("num"));
        return START_STICKY;
    }

    private void handleRing(final String given) {
        if (busy || resolving) return;
        resolving = true;
        LogFile.w(this, "ring, number from broadcast=" + given);
        new Thread(new Runnable() {
            @Override public void run() {
                String n = given;
                boolean ok = Prefs.answerAll(TzintukService.this);
                if (!ok) {
                    for (int k = 0; k < 4 && (n == null || n.length() == 0); k++) {
                        n = RootShell.incomingNumber();
                        if (n.length() == 0) {
                            try { Thread.sleep(150); } catch (InterruptedException ignored) {}
                        }
                    }
                    LogFile.w(TzintukService.this, "number after root lookup=" + n);
                    ok = false;
                    if (n != null) {
                        for (String one : n.split("\\n")) if (Prefs.matches(TzintukService.this, one)) ok = true;
                    }
                }
                final boolean go = ok;
                final String fn = n;
                h.post(new Runnable() {
                    @Override public void run() {
                        resolving = false;
                        if (go && !busy) startAnswer(fn);
                        else LogFile.w(TzintukService.this, "no match, ignoring call");
                    }
                });
            }
        }).start();
    }

    private void silenceRinger() {
        try {
            savedRinger = am.getRingerMode();
            am.setRingerMode(AudioManager.RINGER_MODE_SILENT);
        } catch (Exception e) {
            savedRinger = -1;
            LogFile.w(this, "silence ringer failed: " + e);
        }
    }

    private void restoreRinger() {
        try {
            if (savedRinger >= 0) am.setRingerMode(savedRinger);
        } catch (Exception ignored) {}
        savedRinger = -1;
    }

    private void startAnswer(String n) {
        busy = true;
        sentDtmf = false;
        num = n;
        startedAt = System.currentTimeMillis();
        LogFile.w(this, "answering, number=" + n + ", sdk=" + Build.VERSION.SDK_INT);
        silenceRinger();
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                ((TelecomManager) getSystemService(Context.TELECOM_SERVICE)).acceptRingingCall();
                LogFile.w(this, "acceptRingingCall called");
            } catch (Exception e) {
                LogFile.w(this, "acceptRingingCall failed: " + e);
                RootShell.run("input keyevent 5");
            }
            h.postDelayed(new Runnable() { @Override public void run() {
                if (tm.getCallState() == TelephonyManager.CALL_STATE_RINGING) {
                    LogFile.w(TzintukService.this, "still ringing, KEYCODE_CALL");
                    RootShell.run("input keyevent 5");
                }
            }}, 400);
            h.postDelayed(new Runnable() { @Override public void run() {
                if (tm.getCallState() == TelephonyManager.CALL_STATE_RINGING) {
                    LogFile.w(TzintukService.this, "still ringing, HEADSETHOOK");
                    RootShell.run("input keyevent 79");
                }
            }}, 900);
        } else {
            RootShell.run("input keyevent 79"); // KEYCODE_HEADSETHOOK = answer
            h.postDelayed(new Runnable() { @Override public void run() {
                if (tm.getCallState() == TelephonyManager.CALL_STATE_RINGING) {
                    RootShell.run("service call phone 6");
                }
            }}, 600);
        }
        h.postDelayed(poll, 150);
    }

    private final Runnable poll = new Runnable() {
        @Override public void run() {
            int st = tm.getCallState();
            long age = System.currentTimeMillis() - startedAt;
            if (st == TelephonyManager.CALL_STATE_OFFHOOK && !sentDtmf) {
                sentDtmf = true;
                LogFile.w(TzintukService.this, "call answered (OFFHOOK)");
                final int d1 = Prefs.d1(TzintukService.this);
                final int d2 = Prefs.d2(TzintukService.this);
                h.postDelayed(new Runnable() { @Override public void run() {
                    LogFile.w(TzintukService.this, "sending first 1");
                    RootShell.run("input keyevent 8");
                }}, d1);
                h.postDelayed(new Runnable() { @Override public void run() {
                    LogFile.w(TzintukService.this, "sending second 1");
                    RootShell.run("input keyevent 8");
                }}, d1 + d2);
                h.postDelayed(new Runnable() { @Override public void run() {
                    // screen off, as if nothing happened (keys are no longer needed)
                    if (Build.VERSION.SDK_INT >= 20) RootShell.run("input keyevent 223");
                }}, d1 + d2 + 300);
                h.postDelayed(new Runnable() { @Override public void run() {
                    boolean ok = rec.start(TzintukService.this, Recorder.newFile(TzintukService.this, num)); // only after the second 1
                    LogFile.w(TzintukService.this, "recording started=" + ok);
                }}, d1 + d2 + 400);
            }
            boolean ended = st == TelephonyManager.CALL_STATE_IDLE && age > 1000;
            if (ended || age > 10 * 60 * 1000L) {
                LogFile.w(TzintukService.this, "call ended");
                finish();
                return;
            }
            h.postDelayed(this, 250);
        }
    };

    private void finish() {
        h.removeCallbacksAndMessages(null);
        rec.stop(this);
        restoreRinger();
        busy = false;
    }

    @Override
    public void onDestroy() {
        h.removeCallbacksAndMessages(null);
        rec.stop(this);
        restoreRinger();
    }
}