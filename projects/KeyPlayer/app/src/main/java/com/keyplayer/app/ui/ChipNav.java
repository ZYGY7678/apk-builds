package com.keyplayer.app.ui;

import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;

import com.keyplayer.app.util.Dp;

import java.util.ArrayList;

/**
 * שלב 18ז: ניווט אנכי ברצף בין הצ'יפים לרשימה. ←→ לא נצרכים כאן בכלל: הם שמורים להחלפת כרטיסייה.
 *
 * הסדר מלמעלה למטה: שורות הצ'יפים/שדות לפי המיקום על המסך (בשורה: מימין לשמאל, כמו הקריאה ב-RTL), ובסוף הרשימה.
 *   ↓ מצ'יפ: לצ'יפ הבא, ומהאחרון לרשימה.
 *   ↑ מצ'יפ: לצ'יפ הקודם (מהראשון לא זזים).
 *   ↑ מהפריט הראשון ברשימה: לצ'יפ האחרון. בשאר הרשימה: הרשימה מטפלת בעצמה (מחזיר false).
 */
final class ChipNav {
    private ChipNav() {}

    /** מחזיר true אם המקש נצרך. false = להשאיר למערכת הפוקוס (גלילה בתוך הרשימה). */
    static boolean vertical(ViewGroup root, boolean up) {
        View f = root.findFocus();
        if (f == null) return false;
        ArrayList<View> heads = new ArrayList<View>();
        ArrayList<View> lists = new ArrayList<View>();
        collect(root, heads, lists);
        sort(heads);

        if (f instanceof AbsListView) {
            if (!up || heads.isEmpty()) return false;
            AbsListView l = (AbsListView) f;
            int pos = l.getSelectedItemPosition();
            if (pos < 0) pos = l.getFirstVisiblePosition();
            if (pos > 0) return false;   // לא בראש הרשימה: הרשימה מזיזה
            heads.get(heads.size() - 1).requestFocus();
            return true;
        }

        int i = heads.indexOf(f);
        if (i < 0) return false;
        if (up) {
            if (i > 0) heads.get(i - 1).requestFocus();
            return true;
        }
        if (i < heads.size() - 1) {
            heads.get(i + 1).requestFocus();
        } else if (!lists.isEmpty()) {
            lists.get(0).requestFocus();
        }
        return true;
    }

    /** עובר לצ'יפ/שדה האחרון שמעל הרשימה (לגריד, שמטפל בעצמו בפריט הראשון). */
    static boolean toLastHeader(ViewGroup root) {
        ArrayList<View> heads = new ArrayList<View>();
        ArrayList<View> lists = new ArrayList<View>();
        collect(root, heads, lists);
        sort(heads);
        if (heads.isEmpty()) return false;
        heads.get(heads.size() - 1).requestFocus();
        return true;
    }

    private static void collect(View v, ArrayList<View> heads, ArrayList<View> lists) {
        if (v.getVisibility() != View.VISIBLE) return;
        if (v instanceof AbsListView) {
            lists.add(v);
            return;   // לא יורדים לתוך הרשימה
        }
        if (v.isFocusable() && v.isEnabled()) heads.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), heads, lists);
        }
    }

    /** מלמעלה למטה, ובאותה שורה מימין לשמאל. מיון הכנסה: הרשימות קטנות. */
    private static void sort(ArrayList<View> v) {
        int tol = Dp.px(6);
        int[][] pos = new int[v.size()][2];
        for (int i = 0; i < v.size(); i++) v.get(i).getLocationInWindow(pos[i]);
        for (int i = 1; i < v.size(); i++) {
            int j = i;
            while (j > 0 && before(pos[j], pos[j - 1], tol)) {
                View tv = v.get(j);
                v.set(j, v.get(j - 1));
                v.set(j - 1, tv);
                int[] tp = pos[j];
                pos[j] = pos[j - 1];
                pos[j - 1] = tp;
                j--;
            }
        }
    }

    /** a לפני b? (pos = {x, y}). */
    private static boolean before(int[] a, int[] b, int tol) {
        if (Math.abs(a[1] - b[1]) > tol) return a[1] < b[1];
        return a[0] > b[0];   // אותה שורה: הימני קודם
    }
}