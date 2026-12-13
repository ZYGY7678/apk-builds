package com.tzintuk.auto;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.telephony.TelephonyManager;

public class CallReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        if (!Prefs.enabled(c)) return;
        String st = i.getStringExtra(TelephonyManager.EXTRA_STATE);
        if (!TelephonyManager.EXTRA_STATE_RINGING.equals(st)) return;
        String num = i.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER); // null on Android 9+ without READ_CALL_LOG
        Intent s = new Intent(c, TzintukService.class);
        s.setAction(TzintukService.ACT_RING);
        s.putExtra("num", num);
        c.startService(s);
    }
}