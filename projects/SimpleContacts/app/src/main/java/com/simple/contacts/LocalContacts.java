package com.simple.contacts;

import android.net.Uri;

/** URIs of the app's own private contacts provider (replaces ContactsContract URIs). */
public final class LocalContacts {
    public static final String AUTHORITY = "com.simple.contacts.provider";
    public static final Uri BASE = Uri.parse("content://" + AUTHORITY);
    public static final Uri CONTACTS_URI = Uri.parse("content://" + AUTHORITY + "/contacts");
    public static final Uri CONTACTS_FILTER_URI = Uri.parse("content://" + AUTHORITY + "/contacts/filter");
    public static final Uri RAW_CONTACTS_URI = Uri.parse("content://" + AUTHORITY + "/raw_contacts");
    public static final Uri DATA_URI = Uri.parse("content://" + AUTHORITY + "/data");
    public static final Uri PHONE_URI = Uri.parse("content://" + AUTHORITY + "/data/phones");
    public static final Uri PHONE_LOOKUP_URI = Uri.parse("content://" + AUTHORITY + "/phone_lookup");

    private LocalContacts() {
    }
}