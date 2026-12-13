package com.example.navmaps;

import android.app.Activity;
import android.content.DialogInterface;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.GestureDetector;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;

/** מסך הגדרות. נבנה בקוד, מתאים גם למקשים (חצים + OK). עיצוב מודרני עם אנימציות. */
public class SettingsActivity extends Activity {
    private Ui.Pal pal;
    private ScrollView sv;
    private LinearLayout section;
    private LinearLayout tabRow;
    private HorizontalScrollView tabScroll;
    private TextView counter;
    private final ArrayList<LinearLayout> pages = new ArrayList<LinearLayout>();
    private final ArrayList<LinearLayout> sections = new ArrayList<LinearLayout>();
    private final ArrayList<String> titles = new ArrayList<String>();
    private final ArrayList<TextView> chips = new ArrayList<TextView>();
    private int tab = -1;
    private boolean intro = true;   // אנימציית פתיחה רק בכניסה הראשונה (לא בבנייה מחדש אחרי שינוי ערכת נושא)
    private GestureDetector swipe;

    /** שורה בהגדרות: הכותרת והתקציר נשמרים כדי לעדכן אותם בלי לבנות את המסך מחדש. */
    private static final class Row {
        LinearLayout r;
        TextView title, summary;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        build();
    }

    private boolean resumedOnce;

    @Override
    protected void onResume() {
        super.onResume();
        if (resumedOnce) refresh(); // מעדכן את מונה ההקלטות בחזרה ממסך ההקלטה
        resumedOnce = true;
    }

    @Override
    public void finish() {
        super.finish();
        Ui.Anim.close(this);
    }

    private void refresh() {
        final int y = sv == null ? 0 : sv.getScrollY();
        intro = false;
        build();
        sv.post(new Runnable() { public void run() { sv.scrollTo(0, y); } });
    }

    private int dp(float v) { return Ui.dp(this, v); }

    private void build() {
        pal = Ui.pal(this);
        getWindow().setBackgroundDrawable(new ColorDrawable(pal.bg));
        pages.clear(); sections.clear(); titles.clear(); chips.clear();
        int keepTab = tab;
        tab = -1;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(pal.bg);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        // ----- כותרת -----
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setBackground(Ui.hanging(this, pal.card, 22));
        head.setPadding(dp(8), dp(8), dp(14), dp(11));
        Ui.Icon back = new Ui.Icon(this, Ui.Icon.BACK, pal.text);
        back.setFocusable(true);
        back.setBackground(Ui.stateBg(this, pal.chip, pal.press, 22, 0));
        back.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { finish(); } });
        Ui.Anim.press(back);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(dp(44), dp(44));
        bl.leftMargin = dp(6);
        head.addView(back, bl);
        TextView title = new TextView(this);
        title.setText("הגדרות");
        title.setTextSize(22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(pal.text);
        title.setPadding(dp(8), 0, dp(8), 0);
        head.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        counter = new TextView(this);
        counter.setTextSize(13.5f);
        counter.setTypeface(Typeface.DEFAULT_BOLD);
        counter.setTextColor(pal.accent);
        counter.setBackground(Ui.round(this, pal.chip, 14, 0));
        counter.setPadding(dp(12), dp(5), dp(12), dp(5));
        head.addView(counter);
        root.addView(head, new LinearLayout.LayoutParams(-1, -2));

        // ----- פס הטורים (למעלה) -----
        tabScroll = new HorizontalScrollView(this);
        tabScroll.setHorizontalScrollBarEnabled(false);
        tabRow = new LinearLayout(this);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        tabRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        tabRow.setPadding(dp(8), dp(12), dp(8), dp(4));
        tabScroll.addView(tabRow, new HorizontalScrollView.LayoutParams(-2, -2));
        root.addView(tabScroll, new LinearLayout.LayoutParams(-1, -2));

        sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));

        // ----- מראה -----
        startSection("מראה");
        choice("ערכת נושא", Prefs.UI_THEME, 0, new String[]{"בהירה", "כהה", "אוטומטית (כהה בין 19:00 ל-06:00)"});
        toggle("אנימציות", "מעברים וקפיצות בממשק (כבה כדי לחסוך סוללה במכשיר חלש)", Prefs.ANIMS, true);
        toggle("הכהיית מפה בערכה כהה", "גוון כהה על המפה, כמו מצב לילה", Prefs.NIGHT_SHADE, true);
        choice("סגנון מפה", Prefs.MAP_THEME, 0, new String[]{"Waze (בהיר ונקי)", "OSM רגיל", "ברירת מחדל"});
        choice("גודל טקסט", Prefs.TEXT_SIZE, 1, new String[]{"קטן", "בינוני", "גדול"});
        choice("צבע מסלול", Prefs.ROUTE_COLOR, 0, new String[]{"סגול (כמו Waze)", "כחול", "אדום", "ירוק", "כתום"});
        choice("עובי מסלול", Prefs.ROUTE_WIDTH, 1, new String[]{"דק", "בינוני", "עבה"});
        toggle("סרגל קנה מידה", "מציג את קנה המידה בפינת המפה", Prefs.SCALE_BAR, true);
        toggle("כפתורי זום ומיקום", "כפתורים צפים על המפה", Prefs.SHOW_FABS, true);

        // ----- מד מהירות -----
        startSection("מד מהירות");
        toggle("הצג מד מהירות", "עיגול עם המהירות הנוכחית בפינה", Prefs.SPEEDO, true);
        choice("גודל מד המהירות", Prefs.SPEEDO_SIZE, 1, new String[]{"קטן", "רגיל", "גדול"});
        choice("התראת מהירות", Prefs.SPEED_LIMIT, 0, new String[]{"כבויה", "50 קמ״ש", "60 קמ״ש", "80 קמ״ש",
                "90 קמ״ש", "100 קמ״ש", "110 קמ״ש", "120 קמ״ש", "130 קמ״ש"});
        toggle("צליל התראה", "צפצוף כשחורגים מהמהירות שנבחרה", Prefs.SPEED_BEEP, true);

        // ----- ניווט וקול -----
        startSection("ניווט וקול");
        choice("אמצעי ניווט", Prefs.PROFILE, 0, new String[]{"רכב", "אופניים", "הליכה"});
        choice("סמל המיקום שלי", Prefs.ME_STYLE, 0, new String[]{"חץ כחול (כמו Waze)", "סמל כלי הנסיעה"});
        toggle("הכרזות קוליות", "הוראות פנייה בעברית (דורש קול עברי במכשיר)", Prefs.VOICE, true);
        toggle("השתמש בהקלטות שלי", "משמיע את ההוראות שהקלטת (במקום קול המכשיר) כשיש הקלטה", Prefs.USE_REC, true);
        choice("אורך הקלטה מקסימלי", Prefs.REC_MAX, 2, new String[]{"2 שניות", "3 שניות", "4 שניות", "6 שניות", "8 שניות"});
        toggle("עצירה אוטומטית אחרי שתיקה", "ההקלטה נשמרת מיד אחרי שסיימת לדבר, בלי שקט מיותר בסוף", Prefs.REC_AUTO, true);
        action("הקלטת הוראות קוליות", "הוקלטו " + VoicePack.countRecorded(this) + " מתוך " + VoicePack.ALL.length
                + " (פנה ימינה, כיכר ועוד)", false, new Runnable() {
            public void run() {
                startActivity(new android.content.Intent(SettingsActivity.this, RecordVoicesActivity.class));
                Ui.Anim.open(SettingsActivity.this);
            }
        });
        toggle("חישוב מסלול אופליין", "מחשב את המסלול על המכשיר מתוך הכבישים שבקובץ המפה, בלי אינטרנט. כבוי: חישוב דרך שרת באינטרנט", Prefs.OFFLINE_ROUTE, true);
        toggle("ניתוב מחדש אוטומטי", "מחשב מסלול חדש כשסוטים מהדרך", Prefs.AUTO_REROUTE, true);
        toggle("זום אוטומטי לפי מהירות", "מקרב בנסיעה איטית ומרחיק במהירה", Prefs.AUTO_ZOOM, true);
        choice("חזרה אוטומטית למיקום", Prefs.AUTO_RECENTER, 1, new String[]{"כבויה", "אחרי 5 שניות", "אחרי 10 שניות", "אחרי 20 שניות"});
        toggle("התחלת ניווט מיידית", "מדלג על תצוגת המסלול ויוצא לדרך מיד", Prefs.AUTO_START, false);
        choice("יחידות מרחק", Prefs.UNITS, 0, new String[]{"קילומטרים", "מיילים"});

        // ----- חיפוש -----
        startSection("חיפוש");
        choice("סוג חיפוש", Prefs.SEARCH_MODE, 0, new String[]{"מונחה: עיר, אחר כך רחוב, אחר כך מספר בית", "חופשי (שורה אחת)"});
        choice("מקור החיפוש", Prefs.SEARCH_SRC, 1, new String[]{"בתוך המפה בלבד (בלי אינטרנט)",
                "בתוך המפה, ואם אין תוצאות – אינטרנט", "אינטרנט בלבד"});
        choice("חיפוש באינטרנט", Prefs.SEARCH_SCOPE, 0, new String[]{"ישראל והרשות הפלסטינית", "כל העולם"});
        choice("מספר תוצאות", Prefs.SEARCH_LIMIT, 1, new String[]{"3", "6", "10"});
        toggle("שמור היסטוריית חיפושים", "מציג חיפושים אחרונים ליד המועדפים", Prefs.SAVE_HISTORY, true);
        toggle("עקוב אחרי המיקום", "מרכז את המפה על המיקום שלך בהפעלה", Prefs.FOLLOW_START, true);
        choice("זום בפתיחה", Prefs.START_ZOOM, 0, new String[]{"גובה אווירי 200 מטר", "גובה 50 מטר", "גובה 100 מטר", "גובה 500 מטר", "ללא (לפי המפה)"});

        // ----- מכשיר -----
        startSection("מכשיר");
        choice("השאר מסך דלוק", Prefs.KEEP2, 1, new String[]{"לא", "בזמן ניווט", "תמיד"});
        choice("תדירות GPS", Prefs.GPS_MODE, 1, new String[]{"חסכוני בסוללה", "רגיל", "מדויק (צורך יותר סוללה)"});
        choice("צעד הזזה במקשים", Prefs.PAN_STEP, 1, new String[]{"קטן", "בינוני", "גדול"});

        // ----- נתונים -----
        startSection("נתונים");
        action("נקה מטמון מפה", "מוחק אריחים שמורים ומצייר מחדש", false, new Runnable() {
            public void run() {
                Prefs.sp(SettingsActivity.this).edit().putBoolean(Prefs.PURGE_CACHE, true).apply();
                Ui.snack(SettingsActivity.this, "המטמון יימחק בחזרה למפה");
            }
        });
        action("נקה היסטוריית חיפושים", null, false, new Runnable() {
            public void run() {
                Prefs.sp(SettingsActivity.this).edit().remove(Prefs.RECENTS).apply();
                Ui.snack(SettingsActivity.this, "ההיסטוריה נוקתה");
            }
        });
        action("מחק את כל המועדפים", null, true, new Runnable() {
            public void run() {
                dialog().setTitle("מחיקת מועדפים")
                        .setMessage("למחוק את כל המקומות השמורים?")
                        .setPositiveButton("מחק", new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int w) {
                                Prefs.sp(SettingsActivity.this).edit().remove(Prefs.FAVS).apply();
                            }
                        })
                        .setNegativeButton("ביטול", null).show();
            }
        });
        action("אפס הגדרות", "מחזיר הכול לברירת מחדל (המפה והמועדפים נשמרים)", true, new Runnable() {
            public void run() {
                dialog().setTitle("איפוס הגדרות")
                        .setMessage("להחזיר את כל ההגדרות לברירת מחדל?")
                        .setPositiveButton("אפס", new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int w) {
                                Prefs.resetAll(SettingsActivity.this);
                                refresh();
                            }
                        })
                        .setNegativeButton("ביטול", null).show();
            }
        });
        action("אודות", "NavMaps 1.15 · מפות Mapsforge אופליין", false, new Runnable() { public void run() {} });

        for (int i = 0; i < pages.size(); i++) addTab(i);
        setContentView(root);
        swipe = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onFling(MotionEvent a, MotionEvent b, float vx, float vy) {
                if (a == null || b == null) return false;
                float dx = b.getX() - a.getX(), dy = b.getY() - a.getY();
                if (Math.abs(dx) > dp(70) && Math.abs(dx) > Math.abs(dy) * 1.5f) {
                    showTab(dx > 0 ? tab + 1 : tab - 1, true); // בעברית: החלקה ימינה = הטור הבא
                }
                return false;
            }
        });
        final boolean first = intro;
        showTab(keepTab < 0 ? 0 : keepTab, false);
        if (first) {
            // כניסה: הכותרת יורדת, הצ'יפים והשורות נכנסים בזה אחר זה
            Ui.Anim.enter(head, 0);
            Ui.Anim.enter(tabScroll, 70);
            Ui.Anim.stagger(sections.get(tab));
            intro = false;
        }
    }

    private void addTab(final int i) {
        TextView tv = new TextView(this);
        tv.setText(titles.get(i));
        tv.setTextSize(15);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(17), dp(9), dp(17), dp(9));
        tv.setFocusable(true);
        tv.setClickable(true);
        tv.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { showTab(i, true); } });
        Ui.Anim.press(tv, 0.93f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.leftMargin = dp(4); lp.rightMargin = dp(4);
        tabRow.addView(tv, lp);
        chips.add(tv);
    }

    /** מציג טור: מסמן אותו בפס העליון, מחליק את התוכן פנימה וגולל את הפס כך שיהיה בתוך המסך. */
    private void showTab(int i, boolean animate) {
        if (pages.isEmpty()) return;
        int old = tab;
        int nt = Math.max(0, Math.min(pages.size() - 1, i));
        if (animate && nt == old) return;
        tab = nt;
        LinearLayout page = pages.get(tab);
        page.animate().cancel();
        page.setAlpha(1f);
        page.setTranslationX(0f);
        sv.removeAllViews();
        sv.addView(page, new ScrollView.LayoutParams(-1, -2));
        sv.scrollTo(0, 0);
        if (animate && Ui.Anim.on(this) && old >= 0) {
            float dir = tab > old ? -1f : 1f;   // בעברית "הבא" נמצא משמאל
            page.setAlpha(0f);
            page.setTranslationX(dir * dp(36));
            Ui.Anim.pa(page, 260, 0, Ui.Anim.DEC).alpha(1f).translationX(0f);
        }
        for (int k = 0; k < chips.size(); k++) {
            boolean on = k == tab;
            TextView c = chips.get(k);
            c.setTextColor(on ? 0xFFFFFFFF : pal.sub);
            c.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            c.setBackground(on ? Ui.gradState(this, Ui.BTN_A, Ui.BTN_B, 18)
                    : Ui.stateBg(this, pal.card, pal.press, 18, pal.stroke));
        }
        if (animate && old != tab) Ui.Anim.pop(chips.get(tab));
        Ui.Anim.swapText(counter, (tab + 1) + "/" + pages.size());
        tabRow.post(new Runnable() {
            public void run() {
                View t = tabRow.getChildAt(tab);
                if (t != null) tabScroll.requestChildRectangleOnScreen(tabRow, new Rect(t.getLeft(), 0, t.getRight(), t.getHeight()), false);
            }
        });
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (swipe != null) swipe.onTouchEvent(ev);
        return super.dispatchTouchEvent(ev);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        boolean next = k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_6;
        boolean prev = k == KeyEvent.KEYCODE_DPAD_RIGHT || k == KeyEvent.KEYCODE_4;
        if (next || prev) {
            if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) showTab(next ? tab + 1 : tab - 1, true);
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    private Ui.Dlg.Builder dialog() {
        return new Ui.Dlg.Builder(this, pal);
    }

    private void startSection(String name) {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(12), dp(8), dp(12), dp(28));
        section = new LinearLayout(this);
        section.setOrientation(LinearLayout.VERTICAL);
        section.setBackground(Ui.lifted(this, pal.card, 20, pal.stroke));
        section.setPadding(0, dp(4), 0, dp(7));
        page.addView(section, new LinearLayout.LayoutParams(-1, -2));
        pages.add(page);
        sections.add(section);
        titles.add(name);
    }

    private Row row(String title, String summary, boolean danger, View trailing, View.OnClickListener click) {
        if (section.getChildCount() > 0) {
            View d = new View(this);
            d.setBackgroundColor(pal.stroke);
            LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-1, 1);
            dl.leftMargin = dp(16); dl.rightMargin = dp(16);
            section.addView(d, dl);
        }
        Row row = new Row();
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(16), dp(13), dp(16), dp(13));
        r.setFocusable(true);
        r.setClickable(true);
        r.setBackground(Ui.stateBg(this, 0, pal.press, 16, 0));
        r.setOnClickListener(click);
        Ui.Anim.press(r, 0.985f);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(16.5f);
        t.setTextColor(danger ? pal.bad : pal.text);
        texts.addView(t);
        row.title = t;
        TextView s = new TextView(this);
        s.setTextSize(13.5f);
        s.setTextColor(pal.sub);
        s.setPadding(0, dp(2), 0, 0);
        if (summary != null) s.setText(summary); else s.setVisibility(View.GONE);
        texts.addView(s);
        row.summary = s;
        r.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));
        if (trailing != null) {
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
            tl.rightMargin = dp(10);
            r.addView(trailing, tl);
        }
        section.addView(r, new LinearLayout.LayoutParams(-1, -2));
        row.r = r;
        return row;
    }

    private Ui.Icon chevron() {
        Ui.Icon ic = new Ui.Icon(this, Ui.Icon.CHEVRON, pal.hint);
        ic.setRotation(90f);   // חץ שמצביע שמאלה (כיוון ההתקדמות בעברית)
        ic.setLayoutParams(new LinearLayout.LayoutParams(dp(22), dp(22)));
        return ic;
    }

    private void choice(final String title, final String key, final int def, final String[] options) {
        int cur = Prefs.i(this, key, def);
        if (cur < 0 || cur >= options.length) cur = def;
        final Row[] holder = new Row[1];
        holder[0] = row(title, options[cur], false, chevron(), new View.OnClickListener() {
            public void onClick(View v) {
                int c = Prefs.i(SettingsActivity.this, key, def);
                if (c < 0 || c >= options.length) c = def;
                dialog().setTitle(title)
                        .setSingleChoiceItems(options, c, new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int which) {
                                Prefs.sp(SettingsActivity.this).edit().putInt(key, which).apply();
                                d.dismiss();
                                if (Prefs.UI_THEME.equals(key)) refresh();   // הצבעים משתנים בכל המסך
                                else Ui.Anim.swapText(holder[0].summary, options[which]);
                            }
                        })
                        .setNegativeButton("ביטול", null).show();
            }
        });
    }

    private void toggle(String title, String summary, final String key, final boolean def) {
        final Ui.Toggle tg = new Ui.Toggle(this, pal, Prefs.b(this, key, def));
        row(title, summary, false, tg, new View.OnClickListener() {
            public void onClick(View v) {
                boolean now = !Prefs.b(SettingsActivity.this, key, def);
                Prefs.sp(SettingsActivity.this).edit().putBoolean(key, now).apply();
                tg.set(now, true);
            }
        });
    }

    private void action(String title, String summary, boolean danger, final Runnable r) {
        row(title, summary, danger, null, new View.OnClickListener() { public void onClick(View v) { r.run(); } });
    }
}