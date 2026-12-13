package com.hardmute;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** אחרי אתחול: אם ההשתקה הייתה פעילה, מפעיל אותה שוב (חסימת ההתקנים מתאפסת באתחול). */
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (MuteEngine.prefs(context).getBoolean(MuteEngine.K_ENABLED, false)) {
            Intent i = new Intent(context, MuteService.class);
            i.setAction(MuteService.ACTION_ON);
            context.startService(i);
        }
    }
}