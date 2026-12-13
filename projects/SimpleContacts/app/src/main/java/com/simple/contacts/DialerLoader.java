package com.simple.contacts;

/** Loads the dialer's contact index on a background thread so the screen draws immediately. */
final class DialerLoader implements Runnable {
    private final DialerActivity activity;
    private final ContactSearch search;

    private DialerLoader(DialerActivity activity, ContactSearch search) {
        this.activity = activity;
        this.search = search;
    }

    static void start(DialerActivity activity, ContactSearch search) {
        Thread t = new Thread(new DialerLoader(activity, search), "dialer-contacts");
        t.setPriority(Thread.NORM_PRIORITY - 1);
        t.start();
    }

    @Override
    public void run() {
        try {
            search.load(activity);
        } catch (Throwable ignored) {
        }
        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (!activity.isFinishing()) {
                    activity.refreshDisplay();
                }
            }
        });
    }
}