package com.securelock.app;

import android.app.admin.DeviceAdminReceiver;
import android.content.Context;
import android.content.Intent;

public class AdminReceiver extends DeviceAdminReceiver {
    @Override public CharSequence onDisableRequested(Context c, Intent i) {
        return "ביטול הרשאת המנהל יאפשר להסיר את האפליקציה ויפחית את רמת ההגנה.";
    }
    @Override public void onDisabled(Context c, Intent i) {
        LockService.show(c);
    }
}