package com.simple.contacts;

import android.app.Activity;
import android.content.Intent;

/** Green call key on the home screen opens the recent calls. */
final class CallKey {
    private CallKey() {
    }

    static void open(Activity a) {
        a.startActivity(new Intent(a, CallLogActivity.class));
    }
}