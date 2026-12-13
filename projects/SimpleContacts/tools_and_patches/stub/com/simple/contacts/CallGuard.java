package com.simple.contacts;
import android.content.Context;
import android.content.Intent;
final class CallGuard {
    static volatile boolean suspended;
    static Intent inCallIntent(Context c, String n, boolean r) { return null; }
}