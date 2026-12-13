package com.voicelock;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        if (Store.isEnabled(c)) {
            Intent s = new Intent(c, LockService.class);
            s.setAction(LockService.ACTION_LOCK_NOW);
            c.startService(s);
        }
    }
}