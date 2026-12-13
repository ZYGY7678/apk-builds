package com.guard.deviceadmin;

import android.accessibilityservice.AccessibilityService;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import java.util.List;
import java.util.Locale;

public class GuardService extends AccessibilityService {
    private static final String TAG = "GUARD";

    // Class-name hints (AOSP and most OEMs)
    private static final String[] CLASS_HINTS = {
        "DeviceAdmin", "DeviceAdministrator"
    };
    // Screen-title hints (lowercase). Add more per device from the log.
    private static final String[] TITLE_HINTS = {
        "device admin", "device administrator",
        "מנהל מכשיר", "מנהלי מכשיר", "מנהל המכשיר", "מנהלי המכשיר",
        "ניהול מכשיר", "ניהול המכשיר", "ניהול התקן", "מנהל התקן"
    };

    private long lastKick = 0;

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e == null || e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        if (!Prefs.isActive(this)) return;

        CharSequence pkg = e.getPackageName();
        if (pkg == null || pkg.toString().equals(getPackageName())) return;

        String cls = e.getClassName() == null ? "" : e.getClassName().toString();
        StringBuilder title = new StringBuilder();
        List<CharSequence> texts = e.getText();
        if (texts != null) for (CharSequence t : texts) if (t != null) title.append(t).append(' ');
        String lt = title.toString().toLowerCase(Locale.ROOT);

        Log.d(TAG, "pkg=" + pkg + " cls=" + cls + " title=" + lt);

        boolean match = false;
        for (String h : CLASS_HINTS) if (cls.contains(h)) { match = true; break; }
        if (!match) for (String h : TITLE_HINTS) if (lt.contains(h)) { match = true; break; }

        if (match) {
            long now = System.currentTimeMillis();
            if (now - lastKick > 400) {
                lastKick = now;
                performGlobalAction(GLOBAL_ACTION_HOME);
            }
        }
    }

    @Override public void onInterrupt() {}
}