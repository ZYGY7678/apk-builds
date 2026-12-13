package com.example.callerphotooverlay;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        // הפעל את השירות לאחר אתחול המכשיר
        // השירות עצמו START_STICKY אז יישאר פעיל
        Intent serviceIntent = new Intent(context, OverlayService.class);
        context.startService(serviceIntent);
    }
}
