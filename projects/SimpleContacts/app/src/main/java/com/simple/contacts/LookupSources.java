package com.simple.contacts;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.ContactsContract;

import java.util.HashMap;

/** Caller identification sources: app contacts and/or device contacts (switchable in settings). */
public class LookupSources {
    private static final HashMap<String, String[]> DEV = new HashMap<String, String[]>();
    private static final String[] MISS = new String[0];

    public static boolean useApp(Context c) {
        return c.getSharedPreferences("settings", 0).getInt("lookup_app", 1) != 0;
    }

    public static boolean useDevice(Context c) {
        return c.getSharedPreferences("settings", 0).getInt("lookup_dev", 1) != 0;
    }

    /** Returns {name, thumbUri} of a device contact matching the number, or null. */
    public static String[] device(Context c, String num) {
        if (num == null || num.length() == 0) return null;
        synchronized (DEV) {
            String[] h = DEV.get(num);
            if (h != null) return h == MISS ? null : h;
        }
        String[] r = null;
        Cursor cur = null;
        try {
            Uri u = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(num));
            cur = c.getContentResolver().query(u,
                    new String[]{ContactsContract.PhoneLookup.DISPLAY_NAME, ContactsContract.PhoneLookup.PHOTO_THUMBNAIL_URI},
                    null, null, null);
            if (cur != null && cur.moveToFirst()) {
                String n = cur.getString(0);
                if (n != null && n.length() > 0) r = new String[]{n, cur.getString(1)};
            }
        } catch (Exception ignored) {
        } finally {
            if (cur != null) cur.close();
        }
        synchronized (DEV) { DEV.put(num, r == null ? MISS : r); }
        return r;
    }

    /** Called when the identification settings change. */
    public static void clearCaches() {
        synchronized (DEV) { DEV.clear(); }
        try {
            java.lang.reflect.Method m = Class.forName("com.simple.contacts.ContactLookup").getDeclaredMethod("clear");
            m.setAccessible(true);
            m.invoke(null);
        } catch (Exception ignored) { }
    }
}