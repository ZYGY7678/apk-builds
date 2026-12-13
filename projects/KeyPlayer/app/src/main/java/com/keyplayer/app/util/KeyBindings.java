package com.keyplayer.app.util;

import android.content.Context;

import com.keyplayer.app.data.Prefs;

/**
 * מיפוי מקשי המספרים (הגדרות > ממשק > מיפוי מקשי מספרים).
 *
 * "מקש" (SLOT) = המקש הפיזי: 0-9, * ו-#. "פעולה" (FUNC) = מה שהוא עושה.
 * ברירת המחדל: כל מקש עושה את הפעולה שלו (1 מועדפים, 2 עוצמה, 5 נגן/עצור...).
 * KeyDispatcher ממיר את המקש לפעולה לפני כל טיפול, ולכן כל המסכים רואים רק את הפעולה שנבחרה.
 */
public final class KeyBindings {
    private KeyBindings() {}

    /** המקשים שאפשר למפות, לפי סדר המקלדת. */
    public static final KeyAction[] SLOTS = {
            KeyAction.FAVORITE, KeyAction.VOLUME_UP, KeyAction.ADD_TO_PLAYLIST,
            KeyAction.PREVIOUS, KeyAction.PLAY_PAUSE, KeyAction.NEXT,
            KeyAction.SEEK_BACK, KeyAction.VOLUME_DOWN, KeyAction.SEEK_FORWARD,
            KeyAction.SELECT_TOGGLE, KeyAction.SEARCH, KeyAction.GO_NOW_PLAYING
    };

    /** הפעולות שאפשר לתת למקש. */
    public static final KeyAction[] FUNCS = {
            KeyAction.PLAY_PAUSE, KeyAction.NEXT, KeyAction.PREVIOUS,
            KeyAction.SEEK_FORWARD, KeyAction.SEEK_BACK,
            KeyAction.VOLUME_UP, KeyAction.VOLUME_DOWN,
            KeyAction.FAVORITE, KeyAction.ADD_TO_PLAYLIST,
            KeyAction.TOGGLE_SHUFFLE, KeyAction.CYCLE_REPEAT,
            KeyAction.SEARCH, KeyAction.GO_NOW_PLAYING, KeyAction.SELECT_TOGGLE,
            KeyAction.NO_ACTION
    };

    /** המקש הפיזי האחרון שנלחץ (לפני המיפוי). לשימוש מסכים שצריכים את הספרה עצמה (הקלדת דקות בטיימר שינה). */
    public static volatile KeyAction lastSlot;

    /** הפעולה של המקש. מקש שאינו ניתן למיפוי (ניווט) חוזר כמו שהוא. */
    public static KeyAction resolve(Context c, KeyAction slot) {
        if (slot == null || !slot.isPlayerKey()) return slot;
        String v = Prefs.keyFunc(c, slot.name());
        if (v == null) return slot;
        for (KeyAction f : FUNCS) {
            if (f.name().equals(v)) return f;
        }
        return slot;
    }

    public static void set(Context c, KeyAction slot, KeyAction func) {
        Prefs.setKeyFunc(c, slot.name(), func == slot ? null : func.name());
    }

    public static void reset(Context c) {
        for (KeyAction s : SLOTS) Prefs.setKeyFunc(c, s.name(), null);
    }

    public static boolean isChanged(Context c, KeyAction slot) {
        return resolve(c, slot) != slot;
    }
}