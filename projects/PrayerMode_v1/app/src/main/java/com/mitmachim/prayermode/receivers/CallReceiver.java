package com.mitmachim.prayermode.receivers;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.telephony.SmsManager;
import android.telephony.TelephonyManager;

import com.mitmachim.prayermode.PrefsHelper;

public class CallReceiver extends BroadcastReceiver {

    private static final long DEBOUNCE_MS = 15000;

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !TelephonyManager.ACTION_PHONE_STATE_CHANGED.equals(intent.getAction())) {
            return;
        }

        String state = intent.getStringExtra(TelephonyManager.EXTRA_STATE);
        if (!TelephonyManager.EXTRA_STATE_RINGING.equals(state)) {
            return;
        }

        if (!PrefsHelper.isActive(context)) {
            return;
        }

        if (!PrefsHelper.getHasSms(context)) {
            return;
        }

        String number = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER);
        if (number == null || number.trim().length() == 0) {
            return;
        }

        SharedPreferences prefs = PrefsHelper.get(context);
        String lastNumber = prefs.getString(PrefsHelper.KEY_LAST_SMS_NUMBER, "");
        long lastTime = prefs.getLong(PrefsHelper.KEY_LAST_SMS_TIME, 0L);
        long now = System.currentTimeMillis();

        if (number.equals(lastNumber) && (now - lastTime) < DEBOUNCE_MS) {
            return;
        }

        String message = PrefsHelper.getMessage(context);

        try {
            SmsManager smsManager = SmsManager.getDefault();
            smsManager.sendTextMessage(number, null, message, null, null);
        } catch (Exception e) {
            // Sending failed silently - device may not support SMS
        }

        SharedPreferences.Editor editor = prefs.edit();
        editor.putString(PrefsHelper.KEY_LAST_SMS_NUMBER, number);
        editor.putLong(PrefsHelper.KEY_LAST_SMS_TIME, now);
        editor.apply();
    }
}
