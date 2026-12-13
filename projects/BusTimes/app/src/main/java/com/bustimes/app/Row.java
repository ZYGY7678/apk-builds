package com.bustimes.app;

/** One line of a screen. */
public final class Row {
    public static final int NORMAL = 0, SECTION = 1, STOP = 2, JOURNEY = 3, FIELD = 4, BUTTON = 5, WALK = 6, STOP_END = 7;

    public int kind = NORMAL;
    /** Main text, secondary text, right hand text and the small text under it. */
    public String a, b, end, endSub;
    /** Line number badge and its colour (0xRRGGBB). */
    public String badge;
    public int badgeCol;
    /** Highlighted (e.g. the stop where the user boards). */
    public boolean on;
    /** 0 = first stop, 2 = last stop of a route, 1 = in between (route screens). */
    public int pos = 1;
    public Runnable click;
    public int sortKey;
    public Object obj;
    /** Journey summary rows: line numbers + colours. */
    public String[] names;
    public int[] badges;

    public Row() {}

    public Row(String a, String b, Runnable click) {
        this.a = a;
        this.b = b;
        this.click = click;
    }
}