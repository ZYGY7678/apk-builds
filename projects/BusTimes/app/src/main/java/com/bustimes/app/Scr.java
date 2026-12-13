package com.bustimes.app;

import java.util.ArrayList;

/** A screen: title, optional note, rows and the labels of the two soft keys. */
public final class Scr {
    public static final int HOME = 1, STATION = 2, TRIP = 3, LINES = 4, LINE = 5, TIMES = 6, STOPS = 7, NEAR = 8,
            PLAN = 9, JOURNEYS = 10, JOURNEY = 11, MENU = 12, HELP = 13, PICK = 14, OTHER = 15, SETTINGS = 16,
            PLACES = 17, BROWSE = 18;

    public int kind;
    public String title, sub, note;
    public final ArrayList<Row> rows = new ArrayList<Row>();
    public int sel;
    /** Label of the left soft key (null = "Select") and the action it runs (null = run the selected row). */
    public String softL, softR;
    public Runnable left;

    // payload used by the screens of the planner
    public int stop = -1, pat = -1, line = -1, pos = -1, day, g, tr;
    public Object data;

    public Scr(int kind) {
        this.kind = kind;
    }

    public Row add(String a, String b, Runnable click) {
        Row r = new Row(a, b, click);
        rows.add(r);
        return r;
    }

    public Row section(String a) {
        Row r = new Row();
        r.kind = Row.SECTION;
        r.a = a;
        rows.add(r);
        return r;
    }
}