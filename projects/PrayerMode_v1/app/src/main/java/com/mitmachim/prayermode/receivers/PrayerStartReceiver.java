package com.mitmachim.prayermode.receivers;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.mitmachim.prayermode.PrayerScheduler;
import com.mitmachim.prayermode.PrefsHelper;
import com.mitmachim.prayermode.R;

public class PrayerStartReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) {
            return;
        }

        int prayerIndex = intent.getIntExtra(PrayerScheduler.EXTRA_PRAYER_INDEX, -1);

        String modeLabel;
        int minutes;

        switch (prayerIndex) {
            case PrayerScheduler.INDEX_SHACHARIT:
                modeLabel = context.getString(R.string.btn_shacharit);
                minutes = PrefsHelper.getShacharitMinutes(context);
                break;
            case PrayerScheduler.INDEX_MINCHA:
                modeLabel = context.getString(R.string.btn_mincha);
                minutes = PrefsHelper.getMinchaMinutes(context);
                break;
            case PrayerScheduler.INDEX_ARVIT:
                modeLabel = context.getString(R.string.btn_arvit);
                minutes = PrefsHelper.getArvitMinutes(context);
                break;
            default:
                return;
        }

        PrayerScheduler.startPrayerMode(context, modeLabel, minutes);
    }
}
