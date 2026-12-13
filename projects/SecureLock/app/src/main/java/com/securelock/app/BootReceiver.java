package com.securelock.app;

import android.content.*;

public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        SharedPreferences p = Ui.prefs(c);
        if (p.getBoolean("boot", true) && p.contains("pin")) {
            c.startService(new Intent(c, LockService.class));
            Intent l = new Intent(c, LockActivity.class);
            l.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(l);
        }
    }
}