package com.tzintuk.auto;

import android.content.Context;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Handler;
import android.telecom.Call;
import android.telecom.InCallService;
import android.telecom.VideoProfile;

/**
 * Non-UI InCallService (needs CONTROL_INCALL_EXPERIENCE, i.e. privileged install).
 * Answers, sends the digits and records without touching the screen.
 */
public class TzInCallService extends InCallService {
    private final Handler h = new Handler();
    private final Recorder rec = new Recorder();
    private Call mine;
    private String num;
    private boolean started;
    private int savedVol = -1;

    private final Call.Callback cb = new Call.Callback() {
        @Override public void onStateChanged(Call c, int st) {
            LogFile.w(TzInCallService.this, "call state " + st);
            if (st == Call.STATE_RINGING && mine == null) onRinging(c);
            if (c == mine && st == Call.STATE_ACTIVE && !started) onActive();
            if (c == mine && st == Call.STATE_DISCONNECTED) cleanup();
        }
    };

    @Override
    public void onCallAdded(Call call) {
        super.onCallAdded(call);
        if (!Prefs.enabled(this)) return;
        LogFile.w(this, "InCallService: call added, state " + call.getState());
        call.registerCallback(cb);
        if (call.getState() == Call.STATE_RINGING) onRinging(call);
    }

    @Override
    public void onCallRemoved(Call call) {
        super.onCallRemoved(call);
        try { call.unregisterCallback(cb); } catch (Exception ignored) {}
        if (call == mine) cleanup();
    }

    private void onRinging(Call call) {
        if (mine != null) return;
        String n = null;
        Uri u = call.getDetails().getHandle();
        if (u != null) n = u.getSchemeSpecificPart();
        boolean ok = Prefs.answerAll(this) || Prefs.matches(this, n);
        LogFile.w(this, "ringing, number=" + n + ", match=" + ok);
        if (!ok) return;
        mine = call;
        num = n;
        started = false;
        call.answer(VideoProfile.STATE_AUDIO_ONLY);
    }

    private void onActive() {
        started = true;
        LogFile.w(this, "call active");
        try { // nothing audible from the call
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            savedVol = am.getStreamVolume(AudioManager.STREAM_VOICE_CALL);
            am.setStreamVolume(AudioManager.STREAM_VOICE_CALL, 0, 0);
        } catch (Exception e) {
            savedVol = -1;
        }
        final int d1 = Prefs.d1(this);
        final int d2 = Prefs.d2(this);
        dtmfAt(d1, "first 1");
        dtmfAt(d1 + d2, "second 1");
        h.postDelayed(new Runnable() { @Override public void run() {
            boolean ok = rec.start(TzInCallService.this, Recorder.newFile(TzInCallService.this, num)); // only after the second 1
            LogFile.w(TzInCallService.this, "recording started=" + ok + " " + Recorder.err);
        }}, d1 + d2 + 200);
    }

    private void dtmfAt(int delay, final String label) {
        h.postDelayed(new Runnable() { @Override public void run() {
            if (mine == null) return;
            LogFile.w(TzInCallService.this, "sending " + label);
            mine.playDtmfTone('1');
            h.postDelayed(new Runnable() { @Override public void run() {
                if (mine != null) mine.stopDtmfTone();
            }}, 150);
        }}, delay);
    }

    private void cleanup() {
        h.removeCallbacksAndMessages(null);
        rec.stop(this);
        try {
            if (savedVol >= 0) {
                ((AudioManager) getSystemService(Context.AUDIO_SERVICE))
                        .setStreamVolume(AudioManager.STREAM_VOICE_CALL, savedVol, 0);
            }
        } catch (Exception ignored) {}
        savedVol = -1;
        LogFile.w(this, "call ended");
        mine = null;
    }
}