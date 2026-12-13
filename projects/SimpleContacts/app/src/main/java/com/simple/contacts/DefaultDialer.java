package com.simple.contacts;

import android.app.Activity;
import android.app.role.RoleManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.telecom.TelecomManager;
import android.widget.Toast;

/** Helpers for becoming the system's default phone (dialer) app. */
final class DefaultDialer {
    private static final int REQ = 4711;

    private DefaultDialer() {
    }

    static boolean isDefault(Context c) {
        if (Build.VERSION.SDK_INT < 23) {
            return false;
        }
        try {
            TelecomManager tm = (TelecomManager) c.getSystemService(Context.TELECOM_SERVICE);
            return tm != null && c.getPackageName().equals(tm.getDefaultDialerPackage());
        } catch (Throwable t) {
            return false;
        }
    }

    static void request(Activity a) {
        if (Build.VERSION.SDK_INT < 23) {
            Toast.makeText(a, "נדרש אנדרואיד 6 ומעלה", Toast.LENGTH_LONG).show();
            return;
        }
        if (isDefault(a)) {
            Toast.makeText(a, "האפליקציה כבר מוגדרת כחייגן ברירת מחדל", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                RoleManager rm = (RoleManager) a.getSystemService(Context.ROLE_SERVICE);
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_DIALER)) {
                    a.startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_DIALER), REQ);
                    return;
                }
            }
            Intent i = new Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER);
            i.putExtra(TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME, a.getPackageName());
            a.startActivityForResult(i, REQ);
        } catch (Throwable t) {
            Toast.makeText(a, "לא ניתן לפתוח את הגדרת חייגן ברירת המחדל. אפשר להגדיר ידנית: הגדרות > אפליקציות > אפליקציות ברירת מחדל > אפליקציית טלפון", Toast.LENGTH_LONG).show();
        }
    }

    /** Asks once (per install) when the app is not yet the default dialer. */
    static void askOnce(final Activity a) {
        try {
            if (Build.VERSION.SDK_INT < 23 || isDefault(a)) {
                return;
            }
            SharedPreferences p = a.getSharedPreferences("dialer_role", 0);
            if (p.getBoolean("asked", false)) {
                return;
            }
            p.edit().putBoolean("asked", true).apply();
            new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (!a.isFinishing()) {
                        request(a);
                    }
                }
            }, 700L);
        } catch (Throwable t) {
        }
    }
}