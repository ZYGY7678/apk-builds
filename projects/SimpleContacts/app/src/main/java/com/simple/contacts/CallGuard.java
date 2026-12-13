package com.simple.contacts;

import android.content.Context;
import android.content.Intent;
import android.telephony.PhoneNumberUtils;

/** עזרים למסך השיחה שמכסה את מסך המערכת. */
final class CallGuard {
    /** true = המשתמש ביקש לראות את מסך המערכת; המסך שלנו לא יחזור בכוח עד סוף השיחה. */
    static volatile boolean suspended;

    private CallGuard() {}

    static boolean isEmergency(String number) {
        if (number == null) return false;
        String d = PhoneNumberUtils.stripSeparators(number);
        if (d.equals("100") || d.equals("101") || d.equals("102") || d.equals("103")
                || d.equals("112") || d.equals("911") || d.equals("999")) {
            return true;
        }
        try {
            return PhoneNumberUtils.isEmergencyNumber(d);
        } catch (Exception e) {
            return false;
        }
    }

    static Intent inCallIntent(Context c, String number, boolean ringing) {
        Intent i = new Intent(c, InCallActivity.class);
        i.putExtra(InCallActivity.EXTRA_NUMBER, number);
        i.putExtra(InCallActivity.EXTRA_RINGING, ringing);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                | Intent.FLAG_ACTIVITY_SINGLE_TOP
                | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
        return i;
    }
}