package com.simple.contacts;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;
import java.util.List;

/** Opens the device's own (system) dialer from the call screen and lets the call screen come back afterwards. */
final class DialerOpener {
    /** Package of the dialer we launched; CallGuardService leaves it alone while it is on top. */
    static volatile String allowPkg;

    private DialerOpener() {
    }

    static boolean isAllowed(String pkg) {
        String a = allowPkg;
        return a != null && a.equals(pkg);
    }

    static void clear() {
        allowPkg = null;
    }

    static void open(Activity a) {
        try {
            PackageManager pm = a.getPackageManager();
            String own = a.getPackageName();
            ActivityInfo system = null;
            ActivityInfo other = null;
            Intent[] probes = new Intent[] {
                new Intent(Intent.ACTION_DIAL, Uri.parse("tel:")),
                new Intent(Intent.ACTION_DIAL)
            };
            for (int p = 0; p < probes.length; p++) {
                List<ResolveInfo> list = pm.queryIntentActivities(probes[p], 0);
                if (list == null) {
                    continue;
                }
                for (int i = 0; i < list.size(); i++) {
                    ActivityInfo ai = list.get(i).activityInfo;
                    if (ai == null || ai.applicationInfo == null || own.equals(ai.packageName) || !ai.exported || !ai.enabled) {
                        continue;
                    }
                    int f = ai.applicationInfo.flags;
                    boolean isSystem = (f & (ApplicationInfo.FLAG_SYSTEM | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0;
                    if (isSystem && system == null) {
                        system = ai;
                    } else if (other == null) {
                        other = ai;
                    }
                }
                if (system != null) {
                    break;
                }
            }
            ActivityInfo target = system != null ? system : other;
            if (target == null) {
                Toast.makeText(a, "\u05dc\u05d0 \u05e0\u05de\u05e6\u05d0 \u05d7\u05d9\u05d9\u05d2\u05df \u05de\u05e2\u05e8\u05db\u05ea", Toast.LENGTH_LONG).show();
                return;
            }
            Intent intent = new Intent(Intent.ACTION_DIAL);
            intent.setComponent(new ComponentName(target.packageName, target.name));
            allowPkg = target.packageName;
            CallGuard.suspended = true;
            a.startActivity(intent);
            new Handler(Looper.getMainLooper()).postDelayed(new Release(), 2500L);
        } catch (Exception e) {
            allowPkg = null;
            CallGuard.suspended = false;
            try {
                Toast.makeText(a, "\u05dc\u05d0 \u05e0\u05d9\u05ea\u05df \u05dc\u05e4\u05ea\u05d5\u05d7 \u05d0\u05ea \u05d4\u05d7\u05d9\u05d9\u05d2\u05df", Toast.LENGTH_LONG).show();
            } catch (Exception ignored) {
            }
        }
    }

    /** After the dialer has had time to come up, let the guard resume watching (it still allows the dialer on top). */
    static final class Release implements Runnable {
        public void run() {
            CallGuard.suspended = false;
        }
    }
}