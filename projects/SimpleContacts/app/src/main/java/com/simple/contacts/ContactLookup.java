package com.simple.contacts;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.ContactsContract.Contacts;
import android.provider.ContactsContract.PhoneLookup;

import java.util.HashMap;

/** חיפוש איש קשר לפי מספר טלפון (עם מטמון). */
final class ContactLookup {

    static final class Info {
        final long id;
        final String name;
        final String thumb;

        Info(long id, String name, String thumb) {
            this.id = id;
            this.name = name;
            this.thumb = thumb;
        }
    }

    static final Info NONE = new Info(0, null, null);
    private static final HashMap<String, Info> CACHE = new HashMap<String, Info>();

    private ContactLookup() {}

    static void clear() {
        CACHE.clear();
    }

    static Info find(Context context, String number) {
        if (number == null || number.length() == 0) return NONE;
        Info cached = CACHE.get(number);
        if (cached != null) return cached;

        Info result = NONE;
        Uri uri = Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number));
        Cursor c = null;
        try {
            try {
                c = context.getContentResolver().query(uri,
                        new String[] { PhoneLookup._ID, PhoneLookup.DISPLAY_NAME, Contacts.PHOTO_THUMBNAIL_URI },
                        null, null, null);
            } catch (Exception e) {
                c = context.getContentResolver().query(uri,
                        new String[] { PhoneLookup._ID, PhoneLookup.DISPLAY_NAME }, null, null, null);
            }
            if (c != null && c.moveToFirst()) {
                String thumb = c.getColumnCount() > 2 ? c.getString(2) : null;
                result = new Info(c.getLong(0), c.getString(1), thumb);
            }
        } catch (Exception ignored) {
            // נשארים עם NONE
        } finally {
            if (c != null) c.close();
        }
        if (CACHE.size() > 500) CACHE.clear();
        CACHE.put(number, result);
        return result;
    }
}