package com.simple.contacts;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.net.Uri;
import android.provider.ContactsContract;

/** Lets the user choose whether imported contacts are written to the app or to the device. */
public class ImportTarget {
    static boolean device = false;

    public static Uri raw() {
        return device ? ContactsContract.RawContacts.CONTENT_URI
                      : Uri.parse("content://com.simple.contacts.provider/raw_contacts");
    }

    public static Uri data() {
        return device ? ContactsContract.Data.CONTENT_URI
                      : Uri.parse("content://com.simple.contacts.provider/data");
    }

    public static String authority() {
        return device ? "com.android.contacts" : "com.simple.contacts.provider";
    }

    /** Replaces the direct call to ContactImporter.run: asks for the destination first. */
    public static void ask(final Activity a, final Uri uri, final Runnable done) {
        String[] items = {
            "\u05d1\u05d0\u05e4\u05dc\u05d9\u05e7\u05e6\u05d9\u05d4",   // באפליקציה
            "\u05d1\u05de\u05db\u05e9\u05d9\u05e8"                       // במכשיר
        };
        new AlertDialog.Builder(a)
            .setTitle("\u05dc\u05d0\u05df \u05dc\u05d9\u05d9\u05d1\u05d0 \u05d0\u05ea \u05d0\u05e0\u05e9\u05d9 \u05d4\u05e7\u05e9\u05e8?")   // לאן לייבא את אנשי הקשר?
            .setItems(items, new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int which) {
                    device = (which == 1);
                    ContactImporter.run(a, uri, done);
                }
            })
            .setNegativeButton("\u05d1\u05d9\u05d8\u05d5\u05dc", null)   // ביטול
            .show();
    }
}