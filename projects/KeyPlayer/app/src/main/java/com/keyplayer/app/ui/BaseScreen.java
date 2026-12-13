package com.keyplayer.app.ui;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import com.keyplayer.app.util.KeyAction;

import java.util.ArrayList;

/**
 * בסיס לכל מסך ראשי (כרטיסייה). חוזה מול KeyDispatcher:
 *  - onAction(): המסך מקבל מקש לפני הטיפול הגלובלי. מחזיר true אם טיפל בו.
 *    דוגמה: בגריד ←→ זזים בין תאים, ובקצה השורה מחזירים false והכרטיסייה מתחלפת.
 *  - onBack(): מסך עם רמות פנימיות (תיקייה בתוך תיקייה) מטפל כאן ב-Back.
 *  - softLeft/softCenter/softRight: תוויות פס המקשים הרכים (null = ברירת מחדל).
 *  - capturesTyping(): true בזמן הקלדה, כדי שספרות יגיעו לשדה ולא לפעולות.
 *  - extraOptions()/onExtraOption(): פריטי תפריט אפשרויות ייחודיים למסך (לפני הפריטים הכלליים).
 * הפוקוס נשמר כשעוזבים את המסך ומשוחזר כשחוזרים אליו.
 */
public abstract class BaseScreen extends LinearLayout {
    protected final Tab tab;
    private int savedFocusIndex = 0;

    public BaseScreen(Context c, Tab tab) {
        super(c);
        this.tab = tab;
        setOrientation(VERTICAL);
        setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    public Tab tab() { return tab; }

    public String title() { return tab.title; }

    public String softLeft() { return "אפשרויות"; }

    public String softCenter() { return ""; }

    public String softRight() { return null; }

    public boolean capturesTyping() { return false; }

    /**
     * פריטים שהמסך מוסיף לראש תפריט האפשרויות (מקש רך שמאלי). null = אין.
     * הבחירה מגיעה ל-onExtraOption(index) אחרי שהתפריט נסגר. (שלב 4)
     */
    public String[] extraOptions() { return null; }

    public void onExtraOption(int index) {}

    public boolean onBack() { return false; }

    /** ברירת מחדל: OK לוחץ על הרכיב שבפוקוס, OK ארוך = לחיצה ארוכה עליו. */
    public boolean onAction(KeyAction a) {
        if (a == KeyAction.OK) {
            View f = findFocus();
            if (f != null) {
                f.performClick();
                return true;
            }
        } else if (a == KeyAction.OK_LONG) {
            View f = findFocus();
            if (f != null) {
                f.performLongClick();
                return true;
            }
        }
        return false;
    }

    public void onShow() { restoreFocus(); }

    public void onHide() { saveFocus(); }

    private ArrayList<View> focusables() {
        ArrayList<View> list = new ArrayList<View>();
        addFocusables(list, View.FOCUS_DOWN);
        return list;
    }

    protected void saveFocus() {
        View f = findFocus();
        if (f == null) return;
        int i = focusables().indexOf(f);
        if (i >= 0) savedFocusIndex = i;
    }

    protected void restoreFocus() {
        ArrayList<View> list = focusables();
        if (list.isEmpty()) return;
        int i = Math.min(Math.max(savedFocusIndex, 0), list.size() - 1);
        list.get(i).requestFocus();
    }
}
