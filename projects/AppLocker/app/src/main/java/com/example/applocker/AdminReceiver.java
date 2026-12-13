package com.example.applocker;

import android.app.admin.DeviceAdminReceiver;
import android.content.Context;
import android.content.Intent;
import android.widget.Toast;

public class AdminReceiver extends DeviceAdminReceiver {

    @Override
    public void onEnabled(Context context, Intent intent) {
        super.onEnabled(context, intent);
        Toast.makeText(context, "App Locker: הרשאת מנהל הופעלה", Toast.LENGTH_SHORT).show();
    }

    @Override
    public CharSequence onDisableRequested(Context context, Intent intent) {
        // הודעה שתוצג למשתמש כשהוא מנסה לבטל את הרשאת המנהל
        return "ביטול הרשאה זו יאפשר הסרת האפליקציה. האם אתה בטוח?";
    }

    @Override
    public void onDisabled(Context context, Intent intent) {
        super.onDisabled(context, intent);
        Toast.makeText(context, "App Locker: הרשאת מנהל בוטלה", Toast.LENGTH_SHORT).show();
    }
}
