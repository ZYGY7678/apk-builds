package com.musicapp.app;

import android.app.Application;
import android.content.Intent;
import android.os.Process;

/**
 * רשת ביטחון גלובלית: אם קורה חריג לא צפוי במסך כלשהו (למשל בגלל
 * קובץ שיר עם תגיות פגומות), האפליקציה לא "נופלת" למסך הבית של
 * אנדרואיד עם הודעת קריסה, אלא נפתחת מחדש בצורה מבוקרת. השירות של
 * הנגן (MusicService) הוא תהליך/רכיב נפרד ולכן ממשיך לנגן ברקע גם אם
 * המסך עצמו התרסק - זה בדיוק המצב שתואר: "המסך קורס אבל השיר ממשיך".
 */
public class MusicApplication extends Application {

    private Thread.UncaughtExceptionHandler defaultHandler;

    @Override
    public void onCreate() {
        super.onCreate();
        defaultHandler = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override
            public void uncaughtException(Thread thread, Throwable ex) {
                try {
                    ex.printStackTrace();
                    Intent restartIntent = new Intent(getApplicationContext(), MainActivity.class);
                    restartIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                            | Intent.FLAG_ACTIVITY_CLEAR_TOP
                            | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    restartIntent.putExtra("recovered_from_crash", true);
                    getApplicationContext().startActivity(restartIntent);
                } catch (Throwable ignored) {
                    // אם גם זה נכשל, נופלים חזרה להתנהגות המקורית של המערכת
                } finally {
                    Process.killProcess(Process.myPid());
                    System.exit(1);
                }
            }
        });
    }
}
