package com.gemini.agent;

/** What the agent is doing right now (shown in the app's live card). */
public class LiveStatus {
    public interface Listener { void onLive(); }

    public static volatile String text = "";
    public static volatile int step = 0;
    public static volatile long startedAt = 0;
    private static volatile Listener listener;

    public static void begin() {
        startedAt = System.currentTimeMillis();
        step = 0;
        text = "מתחיל…";
        fire();
    }

    public static void set(int s, String t) {
        step = s;
        text = t;
        fire();
    }

    public static void setListener(Listener l) { listener = l; }

    private static void fire() {
        Listener l = listener;
        if (l != null) l.onLive();
    }
}