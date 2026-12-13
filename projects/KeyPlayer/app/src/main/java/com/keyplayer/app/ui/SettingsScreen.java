package com.keyplayer.app.ui;

import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.keyplayer.app.data.Prefs;
import com.keyplayer.app.data.Song;
import com.keyplayer.app.ui.widget.OverlayMenu;
import com.keyplayer.app.ui.widget.TextInputDialog;
import com.keyplayer.app.util.AlbumArt;
import com.keyplayer.app.util.Dp;
import com.keyplayer.app.util.KeyAction;
import com.keyplayer.app.util.SearchText;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * שלב 14: מסך ההגדרות (הגדרות א'). יושב בתוך כרטיסיית "עוד" (MoreScreen, רמת SETTINGS).
 *
 * עמוד ראשי: "חיפוש בהגדרות" + 10 קטגוריות. קטגוריות שנבנות בשלב 14: שפה, ממשק, שמע, ספריית שירים ותגים.
 * שאר הקטגוריות (אוזניות/בלוטוס, התראות, ווידג'ט, מסך נעילה, מתקדם, גיבוי) מסומנות בשלב שלהן (15-16).
 *
 * כל הגדרה היא Item ברשימה אחת (items): עמוד קטגוריה מציג את הפריטים של הקטגוריה, וחיפוש בהגדרות מציג
 * את אלה שמתאימים לכל המילים (כולל פריטים עתידיים, כמושבתים). כך אותה שורה עובדת בשני המקומות.
 * סוגי פריטים: ToggleItem (OK מחליף), ChoiceItem (OK פותח בורר), NavItem (OK פותח עמוד), LaterItem (מושבת).
 *
 * הגדרה שדורשת בנייה מחדש של המסכים (ערכת נושא, מיקום הפס, כרטיסיות, תמונות, תגיות) קוראת ל-recreate().
 * MainActivity פותח אחר כך את אותה קטגוריה (pendingCat).
 *
 * מקשים: ↑↓ מערכת הפוקוס, OK מפעיל, Back חוזר רמה. ←→ מחליפים כרטיסייה כרגיל.
 */
public class SettingsScreen extends BaseScreen {
    private static final int PAGE_ROOT = 0, PAGE_CAT = 1, PAGE_SEARCH = 2, PAGE_TABS = 3, PAGE_MENUS = 4, PAGE_LIB = 5;
    private static final int CAT_LANG = 0, CAT_UI = 1, CAT_AUDIO = 2, CAT_LIB = 3;

    private static final String[] CATS = {
            "שפה", "ממשק", "שמע", "ספריית שירים ותגים", "אוזניות, בלוטוס ורמקולים",
            "התראות", "יישומון מסך הבית", "מסך נעילה", "מתקדם", "גיבוי ושחזור"
    };
    private static final String[] CAT_HINT = {
            "שפת הממשק", "ערכת נושא, פס, כרטיסיות, תפריטים", "עוצמה, מיקוד שמע, פייד, רצף",
            "סריקה, תמונות אלבום, תגיות", "", "", "", "", "", ""
    };
    /** 0 = קיים בשלב 14. אחרת: השלב שבו הקטגוריה תיבנה. */
    private static final int[] CAT_STAGE = {0, 0, 0, 0, 15, 16, 16, 16, 15, 15};

    private static final int[] FADE_MS = {0, 300, 600, 1000, 2000, 3000};

    /** קטגוריה לפתיחה אחרי recreate() (-1 = אין). */
    private static int pendingCat = -1;

    static boolean hasPending() { return pendingCat >= 0; }

    private final MainActivity host;
    private final MoreScreen parent;
    private final ScrollView sv;
    private final LinearLayout col;
    private final ArrayList<View> rows = new ArrayList<View>();
    private final ArrayList<Item> items = new ArrayList<Item>();

    private int page = PAGE_ROOT;
    private int curCat = 0;
    private int rootFocus = 0;
    private int catFocus = 0;
    private String query = "";
    private boolean tabsDirty;
    private LibraryScreen libScreen;

    // ---------------------------------------------------------------- בנייה

    SettingsScreen(MainActivity host, MoreScreen parent) {
        super(host, Tab.MORE);
        this.host = host;
        this.parent = parent;

        sv = new ScrollView(host);
        sv.setFocusable(false);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        col = new LinearLayout(host);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(Dp.px(8), Dp.px(6), Dp.px(8), Dp.px(6));
        sv.addView(col, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        buildItems();
    }

    /** נקרא מ-MoreScreen בכניסה להגדרות. פותח את הקטגוריה שמחכה (אחרי recreate) או את העמוד הראשי. */
    void enter() {
        closeLib();
        tabsDirty = false;
        int c = pendingCat;
        pendingCat = -1;
        if (c >= 0 && c < CATS.length && CAT_STAGE[c] == 0) {
            rootFocus = c + 1;
            openCat(c, 0);
        } else {
            buildRoot();
        }
    }

    // ---------------------------------------------------------------- חוזה BaseScreen

    @Override
    public String title() {
        switch (page) {
            case PAGE_CAT: return "הגדרות · " + CATS[curCat];
            case PAGE_SEARCH: return "הגדרות · חיפוש";
            case PAGE_TABS: return "הגדרות · כרטיסיות";
            case PAGE_MENUS: return "הגדרות · תפריטים";
            case PAGE_LIB: return "הגדרות · סריקה";
            default: return "הגדרות";
        }
    }

    @Override
    public String softCenter() {
        if (page == PAGE_LIB && libScreen != null) return libScreen.softCenter();
        return "בחר";
    }

    @Override
    public String softRight() {
        if (page == PAGE_LIB && libScreen != null && libScreen.softRight() != null) return libScreen.softRight();
        return "חזרה";
    }

    @Override
    public boolean capturesTyping() {
        return page == PAGE_LIB && libScreen != null && libScreen.capturesTyping();
    }

    @Override
    public void onShow() {
        if (page == PAGE_LIB && libScreen != null) libScreen.onShow();
        else super.onShow();
    }

    @Override
    public void onHide() {
        if (page == PAGE_LIB && libScreen != null) libScreen.onHide();
        else super.onHide();
    }

    @Override
    public boolean onAction(KeyAction a) {
        if (page == PAGE_LIB && libScreen != null) return libScreen.onAction(a);
        return super.onAction(a);
    }

    @Override
    public boolean onBack() {
        switch (page) {
            case PAGE_LIB:
                if (libScreen != null && libScreen.onBack()) return true;
                closeLib();
                openCat(CAT_LIB, catFocus);
                return true;
            case PAGE_TABS:
                if (tabsDirty) {
                    tabsDirty = false;
                    recreateAt(CAT_UI);
                } else {
                    openCat(CAT_UI, catFocus);
                }
                return true;
            case PAGE_MENUS:
                openCat(CAT_UI, catFocus);
                return true;
            case PAGE_CAT:
            case PAGE_SEARCH:
                buildRoot();
                return true;
            default:
                return false;
        }
    }

    // ---------------------------------------------------------------- עזרים לשורות

    private static CharSequence two(String title, String sub) {
        if (sub == null || sub.length() == 0) return title;
        SpannableStringBuilder sb = new SpannableStringBuilder(title);
        sb.append('\n');
        int s = sb.length();
        sb.append(sub);
        sb.setSpan(new ForegroundColorSpan(Theme.dim), s, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new RelativeSizeSpan(0.78f), s, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return sb;
    }

    private void reset(int newPage) {
        page = newPage;
        col.removeAllViews();
        rows.clear();
        sv.setVisibility(View.VISIBLE);
        sv.scrollTo(0, 0);
    }

    private void addRow(View v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(Dp.px(2), Dp.px(3), Dp.px(2), Dp.px(3));
        col.addView(v, lp);
        rows.add(v);
    }

    private TextView addPlain(CharSequence text, View.OnClickListener click) {
        TextView r = new TextView(host);
        r.setText(text);
        Theme.styleRow(r);
        if (click != null) r.setOnClickListener(click);
        addRow(r);
        return r;
    }

    private void note(String text) {
        TextView t = new TextView(host);
        t.setText(text);
        t.setTextColor(Theme.dim);
        t.setTextSize(12);
        t.setPadding(Dp.px(8), Dp.px(4), Dp.px(8), Dp.px(4));
        col.addView(t);
    }

    private void header(String text) {
        TextView t = new TextView(host);
        t.setText(text);
        t.setTextColor(Theme.accent);
        t.setTextSize(13);
        t.setPadding(Dp.px(8), Dp.px(8), Dp.px(8), Dp.px(2));
        col.addView(t);
    }

    private void finish(int focusIdx) {
        parent.childChanged();
        if (rows.isEmpty()) return;
        rows.get(Math.max(0, Math.min(focusIdx, rows.size() - 1))).requestFocus();
    }

    private void recreateAt(int c) {
        pendingCat = c;
        host.recreate();
    }

    private static int nearest(int[] vals, int v) {
        int best = 0;
        for (int i = 1; i < vals.length; i++) {
            if (Math.abs(vals[i] - v) < Math.abs(vals[best] - v)) best = i;
        }
        return best;
    }

    // ---------------------------------------------------------------- עמודים

    private void buildRoot() {
        closeLib();
        reset(PAGE_ROOT);
        addPlain(two("חיפוש בהגדרות", query.length() > 0 ? "אחרון: " + query : "הקלד שם של הגדרה"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        rootFocus = rows.indexOf(v);
                        askSearch();
                    }
                });
        for (int i = 0; i < CATS.length; i++) {
            final int c = i;
            boolean later = CAT_STAGE[i] != 0;
            TextView r = addPlain(two(CATS[i], later ? "יתווסף בשלב " + CAT_STAGE[i] : CAT_HINT[i]),
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            if (CAT_STAGE[c] != 0) {
                                host.showHint(CATS[c] + " \u00B7 יתווסף בשלב " + CAT_STAGE[c]);
                                return;
                            }
                            rootFocus = rows.indexOf(v);
                            openCat(c, 0);
                        }
                    });
            if (later) r.setTextColor(Theme.dim);
        }
        finish(rootFocus);
    }

    private void openCat(int c, int focusIdx) {
        closeLib();
        reset(PAGE_CAT);
        curCat = c;
        for (Item it : items) {
            if (it.cat == c) addItemRow(it);
        }
        finish(focusIdx);
    }

    private TextView addItemRow(final Item it) {
        final TextView r = new TextView(host);
        r.setText(it.text());
        Theme.styleRow(r);
        if (it instanceof LaterItem) r.setTextColor(Theme.dim);
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { it.click(r); }
        });
        addRow(r);
        return r;
    }

    private void askSearch() {
        host.showInput("חיפוש בהגדרות", query, new TextInputDialog.Listener() {
            @Override public void onText(String text) {
                query = text.trim();
                buildSearch();
            }

            @Override public void onDismiss() {}
        });
    }

    private void buildSearch() {
        closeLib();
        reset(PAGE_SEARCH);
        addPlain(two("חיפוש חדש", "חיפשת: " + query), new View.OnClickListener() {
            @Override public void onClick(View v) { askSearch(); }
        });
        String[] toks = SearchText.tokens(SearchText.norm(query));
        int found = 0;
        for (Item it : items) {
            String hay = SearchText.norm(CATS[it.cat] + " " + it.title + " " + it.keys);
            boolean all = toks.length > 0;
            for (String t : toks) {
                if (!hay.contains(t)) {
                    all = false;
                    break;
                }
            }
            if (all) {
                addItemRow(it);
                found++;
            }
        }
        if (found == 0) note("לא נמצאו הגדרות עבור \"" + query + "\"");
        finish(found > 0 ? 1 : 0);
    }

    private void openPage(int target) {
        if (target == PAGE_TABS) buildTabs(0);
        else if (target == PAGE_MENUS) buildMenus(0);
        else if (target == PAGE_LIB) openLib();
    }

    // ---- סריקה (מסך הספרייה משלב 2 בתוך ההגדרות)

    private void openLib() {
        reset(PAGE_LIB);
        sv.setVisibility(View.GONE);
        libScreen = new LibraryScreen(host);
        addView(libScreen, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        libScreen.onShow();
        parent.childChanged();
    }

    private void closeLib() {
        if (libScreen == null) return;
        libScreen.onHide();
        removeView(libScreen);
        libScreen = null;
        sv.setVisibility(View.VISIBLE);
    }

    // ---- סידור והפעלה של כרטיסיות

    private void buildTabs(int focusIdx) {
        reset(PAGE_TABS);
        note("OK על כרטיסייה: תפריט (הפעל/כבה, הזז). השינויים נכנסים לתוקף ביציאה מהמסך (Back).");
        List<Tab> order = TabOrder.all(host);
        for (int i = 0; i < order.size(); i++) {
            final Tab t = order.get(i);
            boolean on = TabOrder.enabled(host, t);
            String sub = TabOrder.locked(t) ? "תמיד פעילה" : (on ? "פעילה" : "כבויה");
            TextView r = addPlain(two((on ? "\u2714 " : "\u2718 ") + (i + 1) + ". " + t.title, sub),
                    new View.OnClickListener() {
                        @Override public void onClick(View v) { tabMenu(t); }
                    });
            if (!on) r.setTextColor(Theme.dim);
        }
        finish(focusIdx);
    }

    private void tabMenu(final Tab t) {
        final ArrayList<String> labels = new ArrayList<String>();
        final ArrayList<Integer> acts = new ArrayList<Integer>();   // 0 הפעל/כבה, 1 למעלה, 2 למטה, 3 איפוס
        if (!TabOrder.locked(t)) {
            labels.add(TabOrder.enabled(host, t) ? "כבה כרטיסייה" : "הפעל כרטיסייה");
            acts.add(Integer.valueOf(0));
        }
        labels.add("הזז למעלה");
        acts.add(Integer.valueOf(1));
        labels.add("הזז למטה");
        acts.add(Integer.valueOf(2));
        labels.add("איפוס סדר והפעלה");
        acts.add(Integer.valueOf(3));
        host.showMenu(t.title, labels.toArray(new String[labels.size()]), new OverlayMenu.Listener() {
            @Override public void onPick(int index) { tabAction(t, acts.get(index).intValue()); }

            @Override public void onDismiss() {}
        });
    }

    private void tabAction(Tab t, int act) {
        ArrayList<Integer> ords = new ArrayList<Integer>();
        for (Tab x : TabOrder.all(host)) ords.add(Integer.valueOf(x.ordinal()));
        ArrayList<Integer> off = new ArrayList<Integer>(Prefs.tabOff(host));
        Integer me = Integer.valueOf(t.ordinal());
        int pos = ords.indexOf(me);
        if (act == 0) {
            if (off.contains(me)) off.remove(me);
            else off.add(me);
        } else if (act == 1) {
            if (pos > 0) {
                Collections.swap(ords, pos, pos - 1);
                pos--;
            } else {
                host.showHint("כבר ראשונה");
            }
        } else if (act == 2) {
            if (pos < ords.size() - 1) {
                Collections.swap(ords, pos, pos + 1);
                pos++;
            } else {
                host.showHint("כבר אחרונה");
            }
        } else {
            ords.clear();
            off.clear();
            pos = t.ordinal();
        }
        Prefs.setTabOrder(host, ords);
        Prefs.setTabOff(host, off);
        tabsDirty = true;
        buildTabs(pos);
    }

    // ---- פריטים בתפריטים

    private void buildMenus(int focusIdx) {
        reset(PAGE_MENUS);
        note("OK מחליף בין מוצג למוסתר. \"אודות\" ו\"פרטי שיר\" תמיד מוצגים.");
        header("תפריט אפשרויות (מקש רך שמאלי)");
        for (String[] it : MenuItems.OPTIONS) addMenuRow(it);
        header("תפריט שיר (OK ארוך על שיר)");
        for (String[] it : MenuItems.SONG) addMenuRow(it);
        finish(focusIdx);
    }

    private void addMenuRow(final String[] it) {
        boolean hid = MenuItems.hidden(host, it[0]);
        TextView r = addPlain((hid ? "\u2718 " : "\u2714 ") + it[1], new View.OnClickListener() {
            @Override public void onClick(View v) {
                ArrayList<String> h = new ArrayList<String>(Prefs.hiddenItems(host));
                if (h.contains(it[0])) h.remove(it[0]);
                else h.add(it[0]);
                Prefs.setHiddenItems(host, h);
                buildMenus(rows.indexOf(v));
            }
        });
        if (hid) r.setTextColor(Theme.dim);
    }

    // ---------------------------------------------------------------- סוגי פריטים

    private abstract class Item {
        final int cat;
        final String title, keys;

        Item(int cat, String title, String keys) {
            this.cat = cat;
            this.title = title;
            this.keys = keys;
        }

        abstract String value();

        abstract void click(TextView row);

        CharSequence text() { return two(title, value()); }

        void refresh(TextView row) { row.setText(text()); }
    }

    /** מתג: OK מחליף. recreate = דורש בנייה מחדש של המסכים. */
    private abstract class ToggleItem extends Item {
        final boolean recreate;

        ToggleItem(int cat, String title, String keys, boolean recreate) {
            super(cat, title, keys);
            this.recreate = recreate;
        }

        abstract boolean get();

        abstract void set(boolean v);

        @Override String value() { return get() ? "פעיל" : "כבוי"; }

        @Override void click(TextView row) {
            set(!get());
            refresh(row);
            if (recreate) recreateAt(cat);
        }
    }

    /** בורר: OK פותח תפריט עם ● על הנוכחי. */
    private abstract class ChoiceItem extends Item {
        final String[] options;
        final boolean recreate;

        ChoiceItem(int cat, String title, String keys, String[] options, boolean recreate) {
            super(cat, title, keys);
            this.options = options;
            this.recreate = recreate;
        }

        abstract int get();

        abstract void set(int i);

        @Override String value() {
            int g = get();
            return g >= 0 && g < options.length ? options[g] : "";
        }

        @Override void click(final TextView row) {
            String[] labels = new String[options.length];
            int cur = get();
            for (int i = 0; i < options.length; i++) labels[i] = (i == cur ? "\u25CF " : "") + options[i];
            host.showMenu(title, labels, new OverlayMenu.Listener() {
                @Override public void onPick(int index) {
                    set(index);
                    refresh(row);
                    if (recreate) recreateAt(cat);
                }

                @Override public void onDismiss() {}
            });
        }
    }

    /** פותח עמוד פנימי (כרטיסיות, תפריטים, סריקה). */
    private abstract class NavItem extends Item {
        final int target;

        NavItem(int cat, String title, String keys, int target) {
            super(cat, title, keys);
            this.target = target;
        }

        @Override void click(TextView row) {
            catFocus = rows.indexOf(row);
            openPage(target);
        }
    }

    /** הגדרה שעדיין לא קיימת (שלבים 15-17). מוצגת מושבתת, ומופיעה גם בחיפוש. */
    private class LaterItem extends Item {
        final int stage;

        LaterItem(int cat, String title, String keys, int stage) {
            super(cat, title, keys);
            this.stage = stage;
        }

        @Override String value() { return "יתווסף בשלב " + stage; }

        @Override void click(TextView row) { host.showHint(title + " \u00B7 בשלב " + stage); }
    }

    // ---------------------------------------------------------------- רשימת ההגדרות

    private void buildItems() {
        // ---- שפה
        items.add(new ChoiceItem(CAT_LANG, "שפת הממשק", "language english hebrew עברית אנגלית",
                new String[]{"עברית", "English (עדיין לא זמין)"}, false) {
            @Override int get() { return 0; }

            @Override void set(int i) {
                if (i == 1) host.showHint("תרגום לאנגלית עדיין לא קיים \u00B7 הממשק נשאר בעברית");
                else Prefs.setUiLang(host, "he");
            }
        });

        // ---- ממשק
        items.add(new ChoiceItem(CAT_UI, "ערכת נושא", "theme night day dark light יום לילה כהה בהיר",
                new String[]{"לילה", "יום"}, true) {
            @Override int get() { return Theme.night ? 0 : 1; }

            @Override void set(int i) { Theme.setNight(host, i == 0); }
        });
        items.add(new ChoiceItem(CAT_UI, "מיקום הפס", "bar position top bottom פס כרטיסיות למעלה למטה",
                new String[]{"למטה", "למעלה"}, true) {
            @Override int get() { return Prefs.barTop(host) ? 1 : 0; }

            @Override void set(int i) { Prefs.setBarTop(host, i == 1); }
        });
        items.add(new NavItem(CAT_UI, "סידור והפעלה של כרטיסיות", "tabs order enable disable הסתרה כבה הפעל סדר פס",
                PAGE_TABS) {
            @Override String value() {
                return TabOrder.visible(host).size() + " מתוך " + Tab.values().length + " פעילות";
            }
        });
        items.add(new ToggleItem(CAT_UI, "מנגן עכשיו: תמונת אלבום", "now playing album art cover תמונה אלבום נגן", true) {
            @Override boolean get() { return Prefs.showAlbumArt(host); }

            @Override void set(boolean v) { Prefs.setShowAlbumArt(host, v); }
        });
        items.add(new ToggleItem(CAT_UI, "רשימות שירים: תמונות בשורות", "song list rows art תמונה שורות רשימה", true) {
            @Override boolean get() { return Prefs.listShowArt(host); }

            @Override void set(boolean v) { Prefs.setListShowArt(host, v); }
        });
        items.add(new ChoiceItem(CAT_UI, "אלבומים: תצוגה", "albums grid list גריד רשימה תצוגה",
                new String[]{"גריד תמונות", "רשימה"}, true) {
            @Override int get() { return Prefs.albumsGrid(host) ? 0 : 1; }

            @Override void set(int i) { Prefs.setAlbumsGrid(host, i == 0); }
        });
        items.add(new ChoiceItem(CAT_UI, "אמנים: צ'יפ התחלתי", "artists chips composers אמנים מלחינים אמני אלבום",
                new String[]{"אמנים", "אמני אלבום", "מלחינים"}, true) {
            @Override int get() { return Math.max(0, Math.min(2, Prefs.peopleKind(host))); }

            @Override void set(int i) { Prefs.setPeopleKind(host, i); }
        });
        items.add(new ToggleItem(CAT_UI, "בחירה מרובה: סגור אחרי הפעולה", "selection close after action בחירה סגירה", false) {
            @Override boolean get() { return Prefs.selCloseAfter(host); }

            @Override void set(boolean v) { Prefs.setSelCloseAfter(host, v); }
        });
        items.add(new NavItem(CAT_UI, "פריטים בתפריטים", "menu items hide show תפריט הסתרה הצגה פריטים אפשרויות",
                PAGE_MENUS) {
            @Override String value() {
                int n = Prefs.hiddenItems(host).size();
                return n == 0 ? "הכול מוצג" : n + " מוסתרים";
            }
        });

        // ---- שמע
        items.add(new LaterItem(CAT_AUDIO, "מהירות הפעלה", "speed pitch tempo מהירות גובה צליל", 17));
        items.add(new ChoiceItem(CAT_AUDIO, "צעד עוצמה", "volume step עוצמה צעד מקשים 2 8",
                new String[]{"רמה אחת", "2 רמות", "3 רמות"}, false) {
            @Override int get() { return Math.max(0, Math.min(2, Prefs.volumeStep(host) - 1)); }

            @Override void set(int i) { Prefs.setVolumeStep(host, i + 1); }
        });
        items.add(new ChoiceItem(CAT_AUDIO, "עדיפות מיקוד שמע", "audio focus duck priority מיקוד שמע הנמכה שיחה",
                new String[]{"רגילה: משהה בהפרעה", "הנמכה: מנמיך ולא משהה", "להתעלם: בלי מיקוד שמע"}, false) {
            @Override int get() { return Math.max(0, Math.min(2, Prefs.focusMode(host))); }

            @Override void set(int i) { Prefs.setFocusMode(host, i); }
        });
        items.add(new ToggleItem(CAT_AUDIO, "השמעה רציפה (gapless)", "gapless רצף בין שירים בלי הפסקה", false) {
            @Override boolean get() { return Prefs.gapless(host); }

            @Override void set(boolean v) { Prefs.setGapless(host, v); }
        });
        items.add(new ChoiceItem(CAT_AUDIO, "עלייה והנמכה הדרגתית", "fade in out פייד דעיכה עלייה הנמכה הדרגתית",
                new String[]{"כבוי", "0.3 שניות", "0.6 שניות", "שנייה", "2 שניות", "3 שניות"}, false) {
            @Override int get() { return nearest(FADE_MS, Prefs.fadeMs(host)); }

            @Override void set(int i) { Prefs.setFadeMs(host, FADE_MS[i]); }
        });
        items.add(new ToggleItem(CAT_AUDIO, "אל תאפשר שמע בעוצמה 0", "zero volume mute עוצמה אפס השתקה מינימום", false) {
            @Override boolean get() { return Prefs.noZeroVolume(host); }

            @Override void set(boolean v) { Prefs.setNoZeroVolume(host, v); }
        });
        items.add(new ToggleItem(CAT_AUDIO, "השהה כשהשמע מושתק", "pause when muted השהיה השתקה עוצמה 0", false) {
            @Override boolean get() { return Prefs.pauseOnMute(host); }

            @Override void set(boolean v) { Prefs.setPauseOnMute(host, v); }
        });
        items.add(new ToggleItem(CAT_AUDIO, "המשך כשחוזר", "resume when unmuted המשך חוזר השתקה", false) {
            @Override boolean get() { return Prefs.resumeOnUnmute(host); }

            @Override void set(boolean v) { Prefs.setResumeOnUnmute(host, v); }
        });

        // ---- ספרייה ותגים
        items.add(new NavItem(CAT_LIB, "סריקה, תיקיות וקבצים קטנים",
                "scan folders exclude include small files סריקה תיקיות החרגה קבצים קטנים סרוק", PAGE_LIB) {
            @Override String value() { return "סריקה אוטומטית: " + (Prefs.autoScan(host) ? "פעילה" : "כבויה"); }
        });
        items.add(new ToggleItem(CAT_LIB, "סריקה אוטומטית", "auto scan סריקה אוטומטית בפתיחה ובשינוי", false) {
            @Override boolean get() { return Prefs.autoScan(host); }

            @Override void set(boolean v) { Prefs.setAutoScan(host, v); }
        });
        items.add(new ToggleItem(CAT_LIB, "תמונת אלבום: מהמערכת (MediaStore)", "album art source mediastore תמונה מקור מערכת", true) {
            @Override boolean get() { return Prefs.artStore(host); }

            @Override void set(boolean v) {
                Prefs.setArtStore(host, v);
                AlbumArt.clearCache();
            }
        });
        items.add(new ToggleItem(CAT_LIB, "תמונת אלבום: מוטמעת בקובץ", "embedded art tag תמונה מוטמעת תג קובץ", true) {
            @Override boolean get() { return Prefs.artEmbedded(host); }

            @Override void set(boolean v) {
                Prefs.setArtEmbedded(host, v);
                AlbumArt.clearCache();
            }
        });
        items.add(new ToggleItem(CAT_LIB, "תמונת אלבום: folder.jpg", "folder.jpg folder.png תיקייה תמונה", true) {
            @Override boolean get() { return Prefs.artFolderFile(host); }

            @Override void set(boolean v) {
                Prefs.setArtFolderFile(host, v);
                AlbumArt.clearCache();
            }
        });
        items.add(new ToggleItem(CAT_LIB, "תמונת אלבום: cover.jpg", "cover.jpg cover.png תמונה עטיפה", true) {
            @Override boolean get() { return Prefs.artCoverFile(host); }

            @Override void set(boolean v) {
                Prefs.setArtCoverFile(host, v);
                AlbumArt.clearCache();
            }
        });
        items.add(new ToggleItem(CAT_LIB, "תמונת אלבום: albumart.jpg / front.jpg", "albumart front תמונה שמות נוספים", true) {
            @Override boolean get() { return Prefs.artOtherFile(host); }

            @Override void set(boolean v) {
                Prefs.setArtOtherFile(host, v);
                AlbumArt.clearCache();
            }
        });
        items.add(new ToggleItem(CAT_LIB, "הסתרת תגיות (שם קובץ במקום אמן · אלבום)",
                "hide tags הסתרת תגיות שם קובץ אמן אלבום", true) {
            @Override boolean get() { return Prefs.hideTags(host); }

            @Override void set(boolean v) {
                Prefs.setHideTags(host, v);
                Song.setHideTags(v);
            }
        });

        // ---- קטגוריות מאוחרות: מופיעות רק בחיפוש בהגדרות (כמושבתות)
        items.add(new LaterItem(4, "השהיה בניתוק אוזניות / בלוטוס", "headphones bluetooth pause disconnect אוזניות ניתוק השהיה", 15));
        items.add(new LaterItem(4, "המשך בחיבור אוזניות / בלוטוס", "headphones bluetooth resume connect חיבור המשך", 15));
        items.add(new LaterItem(4, "לחיצה כפולה (הבא) ושלישית (קודם)", "double triple click headset לחיצה כפולה שלישית", 15));
        items.add(new LaterItem(5, "כפתורי התראה", "notification buttons התראה כפתורים צבע", 16));
        items.add(new LaterItem(6, "ווידג'ט מסך הבית", "widget home screen ווידג'ט יישומון", 16));
        items.add(new LaterItem(7, "בקרת מסך נעילה", "lock screen נעילה", 16));
        items.add(new LaterItem(8, "משך הרצה קדימה ואחורה", "seek step skip הרצה קדימה אחורה שניות", 15));
        items.add(new LaterItem(8, "מינימום זמן להחשבת שיר כמושמע", "play count מושמע ספירה השמעות", 15));
        items.add(new LaterItem(8, "התעלמות ממילים בתחילת המיון", "ignore articles the a an מיון מילים", 15));
        items.add(new LaterItem(9, "גיבוי ושחזור", "backup restore גיבוי שחזור", 15));
    }
}