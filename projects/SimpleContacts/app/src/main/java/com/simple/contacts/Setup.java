package com.simple.contacts;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;

/** שאלה חד-פעמית בכניסה הראשונה: איזה סוג טלפון. */
final class Setup {
    private Setup() {}

    static boolean needed(Activity a) {
        return !Prefs.sp(a).contains(Prefs.PHONE_TYPE);
    }

    static void askPhoneType(final Activity a, final Runnable done) {
        if (!needed(a)) return;
        new AlertDialog.Builder(a)
                .setTitle("עם איזה טלפון אתה משתמש?")
                .setCancelable(false)
                .setItems(new String[] { "טלפון מקשים", "טלפון מסך מגע" }, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        Prefs.set(a, Prefs.PHONE_TYPE, which == 0 ? 1 : 0);
                        if (done != null) done.run();
                    }
                })
                .show();
    }
}