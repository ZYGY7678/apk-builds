package com.mitmachim.prayermode.receivers;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.mitmachim.prayermode.PrayerModeController;
import com.mitmachim.prayermode.PrayerScheduleManager;
import com.mitmachim.prayermode.PrefsHelper;
import com.mitmachim.prayermode.R;

public class PrayerScheduleReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) {
            return;
        }

        String mode = intent.getStringExtra(PrayerScheduleManager.EXTRA_MODE);
        if (mode == null) {
            return;
        }

        String label;
        int minutes;

        if (PrayerScheduleManager.MODE_SHACHARIT.equals(mode)) {
            label = context.getString(R.string.btn_shacharit);
            minutes = PrefsHelper.getShacharitMinutes(context);
        } else if (PrayerScheduleManager.MODE_MINCHA.equals(mode)) {
            label = context.getString(R.string.btn_mincha);
            minutes = PrefsHelper.getMinchaMinutes(context);
        } else if (PrayerScheduleManager.MODE_ARVIT.equals(mode)) {
            label = context.getString(R.string.btn_arvit);
            minutes = PrefsHelper.getArvitMinutes(context);
        } else {
            return;
        }

        PrayerModeController.start(context, label, minutes);
    }
}
