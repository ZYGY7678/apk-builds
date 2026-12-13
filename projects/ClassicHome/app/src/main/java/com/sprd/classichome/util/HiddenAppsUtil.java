package com.sprd.classichome.util;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.HashSet;
import java.util.Set;

/* Manages the set of app packages hidden from the app menu, and root
   operations (disable app) used by the long-press context menu. */
public final class HiddenAppsUtil {
    private static final String PREFS_NAME = "hidden_apps_prefs";
    private static final String KEY_HIDDEN_SET = "hidden_pkgs";

    private HiddenAppsUtil() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS_NAME, 0);
    }

    public static boolean isHidden(Context context, String pkgName) {
        return prefs(context).getStringSet(KEY_HIDDEN_SET, new HashSet<String>()).contains(pkgName);
    }

    public static void hideApp(Context context, String pkgName) {
        SharedPreferences p = prefs(context);
        Set<String> current = new HashSet<>(p.getStringSet(KEY_HIDDEN_SET, new HashSet<String>()));
        current.add(pkgName);
        p.edit().putStringSet(KEY_HIDDEN_SET, current).commit();
    }

    public static void unhideApp(Context context, String pkgName) {
        SharedPreferences p = prefs(context);
        Set<String> current = new HashSet<>(p.getStringSet(KEY_HIDDEN_SET, new HashSet<String>()));
        current.remove(pkgName);
        p.edit().putStringSet(KEY_HIDDEN_SET, current).commit();
    }

    public static Set<String> getHiddenApps(Context context) {
        return new HashSet<>(prefs(context).getStringSet(KEY_HIDDEN_SET, new HashSet<String>()));
    }

    /**
     * Runs "pm disable-user" for the given package via a root shell.
     * Returns true if the su command exited successfully.
     */
    public static boolean disableAppViaRoot(String pkgName) {
        Process process = null;
        try {
            process = Runtime.getRuntime().exec("su");
            DataOutputStream os = new DataOutputStream(process.getOutputStream());
            os.writeBytes("pm disable-user --user 0 " + pkgName + "\n");
            os.writeBytes("exit\n");
            os.flush();
            int result = process.waitFor();
            return result == 0;
        } catch (Exception e) {
            return false;
        } finally {
            if (process != null) {
                process.destroy();
            }
        }
    }

    /**
     * Re-enables a previously root-disabled package.
     */
    public static boolean enableAppViaRoot(String pkgName) {
        Process process = null;
        try {
            process = Runtime.getRuntime().exec("su");
            DataOutputStream os = new DataOutputStream(process.getOutputStream());
            os.writeBytes("pm enable " + pkgName + "\n");
            os.writeBytes("exit\n");
            os.flush();
            int result = process.waitFor();
            return result == 0;
        } catch (Exception e) {
            return false;
        } finally {
            if (process != null) {
                process.destroy();
            }
        }
    }
}
