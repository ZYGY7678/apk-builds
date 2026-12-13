package com.keyplayer.app.service;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * שלב 16: כפתורי הווידג'ט (נגן/עצור, הבא, קודם, מועדף, נגן מיקום בתור).
 * רץ בתהליכון הראשי. אם התהליך נולד עכשיו, RemoteControl טוען את התור לפני הביצוע,
 * ו-goAsync מחזיק את המקלט בחיים עד שהפעולה בוצעה (עד 3 שניות).
 */
public class WidgetActionReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        if (i == null || i.getAction() == null) return;
        String a = i.getAction();
        int what;
        int arg = -1;
        if (WidgetUpdater.ACT_PLAY.equals(a)) what = RemoteControl.PLAY;
        else if (WidgetUpdater.ACT_NEXT.equals(a)) what = RemoteControl.NEXT;
        else if (WidgetUpdater.ACT_PREV.equals(a)) what = RemoteControl.PREV;
        else if (WidgetUpdater.ACT_FAV.equals(a)) what = RemoteControl.FAV;
        else if (WidgetUpdater.ACT_INDEX.equals(a)) {
            what = RemoteControl.PLAY_INDEX;
            arg = i.getIntExtra("index", -1);
        } else return;
        final PendingResult pr = goAsync();
        RemoteControl.run(c, what, arg, new Runnable() {
            @Override public void run() {
                try {
                    pr.finish();
                } catch (RuntimeException ignored) {
                }
            }
        });
    }
}