package com.simple.contacts;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;

public class SafeApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        try {
            Thread.setDefaultUncaughtExceptionHandler(new Ignore());
            new Handler(Looper.getMainLooper()).post(new Guard());
        } catch (Throwable t) {
        }
    }

    static final class Ignore implements Thread.UncaughtExceptionHandler {
        @Override
        public void uncaughtException(Thread th, Throwable t) {
            ErrLog.log(t);
        }
    }

    static final class Guard implements Runnable {
        @Override
        public void run() {
            while (true) {
                try {
                    Looper.loop();
                    return;
                } catch (Throwable t) {
                    ErrLog.log(t);
                }
            }
        }
    }
}