package com.keyplayer.app.service;

import android.content.Context;

/** שלב 16: רענון כל המשטחים (התראה, נעילה, ווידג'טים) אחרי שינוי הגדרה. בתהליכון הראשי. */
public final class Surfaces {
    private Surfaces() {}

    public static void refreshAll(Context c) {
        PlaybackService.refreshIfRunning();
        LockScreen.refresh();
        WidgetUpdater.refresh(c);
    }
}