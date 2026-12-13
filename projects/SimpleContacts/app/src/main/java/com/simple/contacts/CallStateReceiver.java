package com.simple.contacts;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.telephony.TelephonyManager;

/** מאזין לשיחות נכנסות/יוצאות ומפעיל את שירות הכיסוי. */
public class CallStateReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context c, Intent i) {
        SharedPreferences p = c.getSharedPreferences("guard", Context.MODE_PRIVATE);
        String action = i.getAction();

        if (Intent.ACTION_NEW_OUTGOING_CALL.equals(action)) {
            p.edit().putString("out", i.getStringExtra(Intent.EXTRA_PHONE_NUMBER)).apply();
            return;
        }
        if (!TelephonyManager.ACTION_PHONE_STATE_CHANGED.equals(action)) return;

        String state = i.getStringExtra(TelephonyManager.EXTRA_STATE);
        if (state == null) return;
        String prev = p.getString("prev", TelephonyManager.EXTRA_STATE_IDLE);
        String number = i.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER);

        if (TelephonyManager.EXTRA_STATE_IDLE.equals(state)) {
            p.edit().putString("prev", state).remove("in").apply();
            c.stopService(new Intent(c, CallGuardService.class));
            return;
        }

        boolean ringing = TelephonyManager.EXTRA_STATE_RINGING.equals(state);
        if (ringing) {
            if (number != null) p.edit().putString("in", number).apply();
            number = p.getString("in", null);
        } else if (number == null) {
            number = TelephonyManager.EXTRA_STATE_RINGING.equals(prev)
                    ? p.getString("in", null) : p.getString("out", null);
        }
        p.edit().putString("prev", state).apply();

        if (CallGuard.isEmergency(number)) return;   // בשיחת חירום לא מתערבים

        Intent s = new Intent(c, CallGuardService.class);
        s.putExtra(InCallActivity.EXTRA_NUMBER, number);
        s.putExtra(InCallActivity.EXTRA_RINGING, ringing);
        c.startService(s);
    }
}