package com.keyplayer.app.data;

import java.util.ArrayList;
import java.util.HashMap;

/**
 * שלב 8: תוצאת רשימת מערכת. songs בסדר הטבעי של הרשימה (למשל הכי מושמעים קודם).
 * extra[songId] = ערך להצגה בשורה: מספר השמעות (MOST), זמן השמעה אחרון (RECENT, מילישניות), תאריך הוספה (ADDED, מילישניות).
 */
public final class StatList {
    public final ArrayList<Song> songs = new ArrayList<Song>();
    public final HashMap<Long, Long> extra = new HashMap<Long, Long>();
}