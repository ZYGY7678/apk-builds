package com.simple.contacts;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

/** חיוג ושליחת הודעה. */
final class Actions {
    private Actions() {}

    /** פותח את מסך החיוג היפה, שמחייג אחרי רגע. contactUri יכול להיות null. */
    static void call(Context c, String number, Uri contactUri) {
        Intent i = new Intent(c, CallActivity.class);
        i.putExtra(CallActivity.EXTRA_NUMBER, number);
        i.setData(contactUri);
        c.startActivity(i);
    }

    static void sms(Context c, String number) {
        try {
            c.startActivity(new Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null)));
        } catch (Exception e) {
            Toast.makeText(c, R.string.cant_do, Toast.LENGTH_SHORT).show();
        }
    }
}