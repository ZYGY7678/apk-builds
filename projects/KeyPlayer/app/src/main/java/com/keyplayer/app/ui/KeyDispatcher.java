package com.keyplayer.app.ui;

import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.ViewConfiguration;

import com.keyplayer.app.util.KeyAction;
import com.keyplayer.app.util.KeyMap;

/**
 * המקום היחיד שמטפל במקשים. סדר הטיפול בכל מקש:
 *   1. תפריט צף פתוח? הוא מקבל הכול (ומונע מקשים מהמסך שמאחוריו).
 *   2. המסך הנוכחי (BaseScreen.onAction). אם טיפל, נגמר.
 *   3. גלובלי: ←→ כרטיסיות, Back, אפשרויות, 0 חיפוש, # מסך הנגן, שאר המקשים -> פעולת נגן.
 * ↑↓ שלא טופלו חוזרים כ-false כדי שמערכת הפוקוס של אנדרואיד תזיז את הפוקוס.
 * OK: לחיצה קצרה נורית בעזיבה, לחיצה ארוכה (זמן המערכת) נורית כ-OK_LONG פעם אחת.
 */
public class KeyDispatcher {
    private final MainActivity host;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean okDown, okLong;
    private int passThroughCode = -1;

    private final Runnable longPress = new Runnable() {
        @Override public void run() {
            if (okDown && !okLong) {
                okLong = true;
                dispatch(KeyAction.OK_LONG);
            }
        }
    };

    public KeyDispatcher(MainActivity host) {
        this.host = host;
    }

    /** מחזיר true אם המקש נצרך. */
    public boolean handle(KeyEvent e) {
        KeyAction a = KeyMap.fromKeyCode(e.getKeyCode());
        if (a == null) return false;
        if (typingMode() && a != KeyAction.BACK && a != KeyAction.OPTIONS) return false;

        int code = e.getKeyCode();
        int act = e.getAction();

        if (act == KeyEvent.ACTION_DOWN) {
            if (a == KeyAction.OK) {
                if (e.getRepeatCount() == 0) {
                    okDown = true;
                    okLong = false;
                    handler.removeCallbacks(longPress);
                    handler.postDelayed(longPress, ViewConfiguration.getLongPressTimeout());
                }
                return true;
            }
            if (a == KeyAction.UP || a == KeyAction.DOWN) {
                boolean consumed = dispatch(a);
                passThroughCode = consumed ? -1 : code;
                return consumed;
            }
            if (e.getRepeatCount() == 0 || isRepeatable(a)) dispatch(a);
            return true;
        }

        if (act == KeyEvent.ACTION_UP) {
            if (a == KeyAction.OK) {
                handler.removeCallbacks(longPress);
                boolean fire = okDown && !okLong;
                okDown = false;
                if (fire) dispatch(KeyAction.OK);
                return true;
            }
            if (passThroughCode == code) {
                passThroughCode = -1;
                return false;
            }
            return true;
        }
        return false;
    }

    private boolean typingMode() {
        BaseScreen s = host.currentScreen();
        return !host.isOverlayShowing() && s != null && s.capturesTyping();
    }

    private boolean isRepeatable(KeyAction a) {
        return a == KeyAction.VOLUME_UP || a == KeyAction.VOLUME_DOWN
                || a == KeyAction.SEEK_BACK || a == KeyAction.SEEK_FORWARD;
    }

    /** מחזיר true אם נצרך. false רק עבור ↑↓ שיש להשאיר למערכת הפוקוס. */
    private boolean dispatch(KeyAction a) {
        if (host.isOverlayShowing()) {
            host.overlayAction(a);
            return true;
        }
        BaseScreen s = host.currentScreen();
        if (s != null && s.onAction(a)) return true;

        switch (a) {
            case LEFT:
                host.moveTab(+1);   // RTL: שמאלה = הכרטיסייה הבאה
                return true;
            case RIGHT:
                host.moveTab(-1);   // RTL: ימינה = הכרטיסייה הקודמת
                return true;
            case BACK:
                host.goBack();
                return true;
            case OPTIONS:
                host.showOptions();
                return true;
            case SEARCH:
                host.openTab(Tab.SEARCH);
                return true;
            case GO_NOW_PLAYING:
                host.openTab(Tab.NOW_PLAYING);
                return true;
            case UP:
            case DOWN:
                return false;
            case OK:
            case OK_LONG:
                return true;
            default:
                host.onUnhandledAction(a);
                return true;
        }
    }
}
