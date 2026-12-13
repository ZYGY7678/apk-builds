package com.keyplayer.app.ui;

import android.content.Context;

import com.keyplayer.app.data.Prefs;

import java.util.ArrayList;
import java.util.List;

/**
 * שלב 14: סדר והפעלה של הכרטיסיות. הסדר והכיבוי נשמרים ב-Prefs (tabOrder / tabOff, לפי Tab.ordinal).
 * "מנגן עכשיו" (מסך הבית) ו"עוד" (הדרך להגדרות) נעולות ותמיד פעילות. כרטיסייה כבויה עדיין קיימת
 * (מקש 0 פותח את החיפוש גם אם הכרטיסייה כבויה), אבל לא מופיעה בפס ולא ב-←→.
 */
final class TabOrder {
    private TabOrder() {}

    static boolean locked(Tab t) {
        return t == Tab.NOW_PLAYING || t == Tab.MORE;
    }

    /** כל 9 הכרטיסיות לפי הסדר השמור (כרטיסייה שחסרה בסדר השמור מתווספת בסוף). */
    static List<Tab> all(Context c) {
        Tab[] vals = Tab.values();
        ArrayList<Tab> out = new ArrayList<Tab>();
        boolean[] used = new boolean[vals.length];
        for (Integer o : Prefs.tabOrder(c)) {
            int i = o.intValue();
            if (i >= 0 && i < vals.length && !used[i]) {
                used[i] = true;
                out.add(vals[i]);
            }
        }
        for (Tab t : vals) {
            if (!used[t.ordinal()]) out.add(t);
        }
        return out;
    }

    static boolean enabled(Context c, Tab t) {
        return locked(t) || !Prefs.tabOff(c).contains(Integer.valueOf(t.ordinal()));
    }

    /** הכרטיסיות שמופיעות בפס, לפי הסדר. */
    static List<Tab> visible(Context c) {
        ArrayList<Tab> out = new ArrayList<Tab>();
        for (Tab t : all(c)) {
            if (enabled(c, t)) out.add(t);
        }
        return out;
    }

    static int indexOf(List<Tab> list, int ordinal) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).ordinal() == ordinal) return i;
        }
        return -1;
    }
}