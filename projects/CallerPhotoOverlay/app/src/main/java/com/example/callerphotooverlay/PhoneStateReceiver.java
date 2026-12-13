package com.example.callerphotooverlay;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.telephony.TelephonyManager;

public class PhoneStateReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        String state = intent.getStringExtra(TelephonyManager.EXTRA_STATE);
        String incomingNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER);

        if (TelephonyManager.EXTRA_STATE_RINGING.equals(state)) {
            // שיחה נכנסת — הפעל את ה-Overlay
            Intent serviceIntent = new Intent(context, OverlayService.class);
            serviceIntent.setAction(OverlayService.ACTION_SHOW);
            serviceIntent.putExtra(OverlayService.EXTRA_NUMBER, incomingNumber);
            context.startService(serviceIntent);

        } else if (TelephonyManager.EXTRA_STATE_IDLE.equals(state)
                || TelephonyManager.EXTRA_STATE_OFFHOOK.equals(state)) {
            // השיחה נענתה או נסתיימה — הסתר את ה-Overlay
            Intent serviceIntent = new Intent(context, OverlayService.class);
            serviceIntent.setAction(OverlayService.ACTION_HIDE);
            context.startService(serviceIntent);
        }
    }
}
