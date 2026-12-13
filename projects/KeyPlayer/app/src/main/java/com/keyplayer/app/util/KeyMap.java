package com.keyplayer.app.util;

import android.view.KeyEvent;

/**
 * המרה מקוד מקש של אנדרואיד ל-KeyAction. המקום היחיד שמכיר קודי מקשים.
 * מקש רך שמאלי או Menu = אפשרויות. מקש רך ימני או Back = חזרה.
 * (* ו-# ניתנים לשינוי בהגדרות בשלב 14; כרגע ברירת המחדל קבועה כאן.)
 */
public final class KeyMap {
    private KeyMap() {}

    /** מחזיר null למקש שאינו שלנו (למשל עוצמה פיזית, כפתורי שיחה). */
    public static KeyAction fromKeyCode(int code) {
        switch (code) {
            case KeyEvent.KEYCODE_1: case KeyEvent.KEYCODE_NUMPAD_1: return KeyAction.FAVORITE;
            case KeyEvent.KEYCODE_2: case KeyEvent.KEYCODE_NUMPAD_2: return KeyAction.VOLUME_UP;
            case KeyEvent.KEYCODE_3: case KeyEvent.KEYCODE_NUMPAD_3: return KeyAction.ADD_TO_PLAYLIST;
            case KeyEvent.KEYCODE_4: case KeyEvent.KEYCODE_NUMPAD_4: return KeyAction.PREVIOUS;
            case KeyEvent.KEYCODE_5: case KeyEvent.KEYCODE_NUMPAD_5: return KeyAction.PLAY_PAUSE;
            case KeyEvent.KEYCODE_6: case KeyEvent.KEYCODE_NUMPAD_6: return KeyAction.NEXT;
            case KeyEvent.KEYCODE_7: case KeyEvent.KEYCODE_NUMPAD_7: return KeyAction.SEEK_BACK;
            case KeyEvent.KEYCODE_8: case KeyEvent.KEYCODE_NUMPAD_8: return KeyAction.VOLUME_DOWN;
            case KeyEvent.KEYCODE_9: case KeyEvent.KEYCODE_NUMPAD_9: return KeyAction.SEEK_FORWARD;
            case KeyEvent.KEYCODE_0: case KeyEvent.KEYCODE_NUMPAD_0: return KeyAction.SEARCH;
            case KeyEvent.KEYCODE_STAR: case KeyEvent.KEYCODE_NUMPAD_MULTIPLY: return KeyAction.SELECT_TOGGLE;
            case KeyEvent.KEYCODE_POUND: return KeyAction.GO_NOW_PLAYING;

            case KeyEvent.KEYCODE_DPAD_UP: return KeyAction.UP;
            case KeyEvent.KEYCODE_DPAD_DOWN: return KeyAction.DOWN;
            case KeyEvent.KEYCODE_DPAD_LEFT: return KeyAction.LEFT;
            case KeyEvent.KEYCODE_DPAD_RIGHT: return KeyAction.RIGHT;
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER: return KeyAction.OK;

            case KeyEvent.KEYCODE_MENU: case KeyEvent.KEYCODE_SOFT_LEFT: return KeyAction.OPTIONS;
            case KeyEvent.KEYCODE_BACK: case KeyEvent.KEYCODE_SOFT_RIGHT: return KeyAction.BACK;
            default: return null;
        }
    }
}