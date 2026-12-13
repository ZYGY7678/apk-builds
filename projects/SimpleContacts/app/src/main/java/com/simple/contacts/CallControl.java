package com.simple.contacts;

import android.content.Context;
import android.content.Intent;
import android.telephony.TelephonyManager;
import android.view.KeyEvent;

import java.lang.reflect.Method;

/** ניתוק ומענה לשיחה. ב-4.4 אין API רשמי, ולכן זה ניסיון מיטבי (עלול לא לעבוד בכל מכשיר). */
final class CallControl {
    private CallControl() {}

    private static Object telephony(Context c) throws Exception {
        TelephonyManager tm = (TelephonyManager) c.getSystemService(Context.TELEPHONY_SERVICE);
        Method get = tm.getClass().getDeclaredMethod("getITelephony");
        get.setAccessible(true);
        return get.invoke(tm);
    }

    static boolean endCall(Context c) {
        try {
            Object t = telephony(c);
            Class<?> itf = Class.forName("com.android.internal.telephony.ITelephony");
            Method end = itf.getMethod("endCall");
            Object r = end.invoke(t);
            return !(r instanceof Boolean) || (Boolean) r;
        } catch (Exception e) {
            return false;
        }
    }

    static void answer(Context c) {
        try {
            Object t = telephony(c);
            Class<?> itf = Class.forName("com.android.internal.telephony.ITelephony");
            itf.getMethod("answerRingingCall").invoke(t);
            return;
        } catch (Exception ignored) {
            // ממשיכים לשיטה השנייה
        }
        try {
            Intent down = new Intent(Intent.ACTION_MEDIA_BUTTON);
            down.putExtra(Intent.EXTRA_KEY_EVENT, new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_HEADSETHOOK));
            c.sendOrderedBroadcast(down, "android.permission.CALL_PRIVILEGED");
            Intent up = new Intent(Intent.ACTION_MEDIA_BUTTON);
            up.putExtra(Intent.EXTRA_KEY_EVENT, new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_HEADSETHOOK));
            c.sendOrderedBroadcast(up, "android.permission.CALL_PRIVILEGED");
        } catch (Exception ignored) {
            // לא ניתן לענות מכאן
        }
    }
}