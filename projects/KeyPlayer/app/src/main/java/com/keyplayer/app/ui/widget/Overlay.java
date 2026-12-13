package com.keyplayer.app.ui.widget;

import com.keyplayer.app.util.KeyAction;

/**
 * שלב 9: כל חלון צף (תפריט, בורר, חלון הקלדה). MainActivity מחזיק חלון אחד בכל רגע ומעביר אליו את כל המקשים
 * (KeyDispatcher). חלון שסוגר את עצמו קורא ל-Listener.onDismiss של הבעלים.
 */
public interface Overlay {
    void onAction(KeyAction a);
}
