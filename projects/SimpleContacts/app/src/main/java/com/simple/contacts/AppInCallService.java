package com.simple.contacts;

import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.telecom.Call;
import android.telecom.CallAudioState;
import android.telecom.InCallService;
import android.telecom.VideoProfile;
import java.util.ArrayList;
import java.util.List;

/**
 * Makes the app a real "phone app": the system hands every call to this service,
 * which lets the in-call screen answer, hang up, mute, switch speaker and send
 * DTMF digits (the old hidden-API route is blocked on newer Android).
 */
public class AppInCallService extends InCallService {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final List<Call> CALLS = new ArrayList<Call>();
    private static AppInCallService instance;
    private static Call dtmfCall;
    private static final Runnable STOP = new Runnable() {
        @Override
        public void run() {
            stopTone();
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
    }

    @Override
    public void onDestroy() {
        instance = null;
        CALLS.clear();
        super.onDestroy();
    }

    @Override
    public void onCallAdded(Call call) {
        super.onCallAdded(call);
        if (!CALLS.contains(call)) {
            CALLS.add(call);
        }
        try {
            int s = call.getState();
            if (s == Call.STATE_RINGING || s == Call.STATE_DIALING || s == Call.STATE_CONNECTING) {
                String number = null;
                Call.Details d = call.getDetails();
                if (d != null && d.getHandle() != null) {
                    number = d.getHandle().getSchemeSpecificPart();
                }
                if (!CallGuard.isEmergency(number)) {
                    startActivity(CallGuard.inCallIntent(this, number, s == Call.STATE_RINGING));
                }
            }
        } catch (Throwable t) {
            // the PHONE_STATE guard still launches the screen
        }
    }

    @Override
    public void onCallRemoved(Call call) {
        CALLS.remove(call);
        super.onCallRemoved(call);
    }

    private static Call find(int state) {
        for (Call c : CALLS) {
            if (c.getState() == state) {
                return c;
            }
        }
        return null;
    }

    static boolean hasCall() {
        return instance != null && !CALLS.isEmpty();
    }

    static boolean answer() {
        try {
            Call c = find(Call.STATE_RINGING);
            if (c == null) {
                return false;
            }
            c.answer(VideoProfile.STATE_AUDIO_ONLY);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    static boolean hangUp() {
        try {
            if (CALLS.isEmpty()) {
                return false;
            }
            Call c = find(Call.STATE_RINGING);
            if (c != null) {
                c.reject(false, null);
                return true;
            }
            c = find(Call.STATE_ACTIVE);
            if (c == null) {
                c = find(Call.STATE_DIALING);
            }
            if (c == null) {
                c = find(Call.STATE_CONNECTING);
            }
            if (c == null) {
                c = CALLS.get(0);
            }
            c.disconnect();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    static boolean dtmf(char digit) {
        try {
            Call c = find(Call.STATE_ACTIVE);
            if (c == null) {
                return false;
            }
            MAIN.removeCallbacks(STOP);
            stopTone();
            c.playDtmfTone(digit);
            dtmfCall = c;
            MAIN.postDelayed(STOP, 150L);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static void stopTone() {
        Call c = dtmfCall;
        dtmfCall = null;
        if (c != null) {
            try {
                c.stopDtmfTone();
            } catch (Throwable t) {
            }
        }
    }

    static boolean mute(boolean muted) {
        try {
            if (!hasCall()) {
                return false;
            }
            instance.setMuted(muted);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    static boolean speaker(boolean on) {
        try {
            if (!hasCall()) {
                return false;
            }
            instance.setAudioRoute(on ? CallAudioState.ROUTE_SPEAKER : CallAudioState.ROUTE_WIRED_OR_EARPIECE);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }
}