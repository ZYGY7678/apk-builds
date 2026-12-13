package com.keyplayer.app.ui;

import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.keyplayer.app.data.Prefs;
import com.keyplayer.app.service.PlaybackEngine;
import com.keyplayer.app.service.SleepTimer;
import com.keyplayer.app.service.SoundFx;
import com.keyplayer.app.ui.widget.OverlayMenu;
import com.keyplayer.app.ui.widget.ProgressBarView;
import com.keyplayer.app.util.Dp;
import com.keyplayer.app.util.Fmt;
import com.keyplayer.app.util.KeyAction;

import java.util.ArrayList;
import java.util.Locale;

/**
 * שלב 13: כרטיסיית \"עוד\" (⋮). תפריט ראשי ושלוש רמות פנימיות: אקולייזר, טיימר שינה, עזרה (טבלת המקשים).
 * \"הגדרות\" מציג זמנית את מסך הספרייה משלב 2 (LibraryScreen) עד שלב 14 שבונה את מסך ההגדרות האמיתי.
 *
 * מקשים: ↑↓ מערכת הפוקוס, OK מפעיל. סליידרים (אקולייזר): ←→ משנים ערך (←=פחות, →=יותר, כמו סרגל ההתקדמות).
 * שורת המצב: ←→ מחליפים מצב. בשורות אחרות ←→ מחליפים כרטיסייה. בשורת הזמן בטיימר: ←→ ±5 דקות, וספרות מקלידות דקות.
 * Back: מרמה פנימית חוזר לתפריט הראשי.
 */
public class MoreScreen extends BaseScreen implements SleepTimer.Listener {
    public static final int ROOT = 0, EQ = 1, SLEEP = 2, HELP = 3, SETTINGS = 4;

    private final MainActivity host;
    private final SoundFx fx;
    private final SleepTimer sleep;
    private final PlaybackEngine engine;
    private final ScrollView sv;
    private final LinearLayout col;
    private final LibraryScreen settings;   // זמני עד שלב 14

    private int level = ROOT;
    private int rootFocus = 0;
    private final ArrayList<View> rows = new ArrayList<View>();

    // שורות שמתעדכנות
    private TextView rEqOn, rPreset, rEqSub, rSleepHead, rSleepTime;
    private final ArrayList<SliderRow> sliders = new ArrayList<SliderRow>();
    private TextView rootEq, rootSleep;

    // הקלדת דקות בטיימר
    private int sleepMinutes;
    private boolean sleepFinishSong;
    private long lastDigitAt;
    private int typed;

    // ---------------------------------------------------------------- סליידר

    private interface StepListener {
        void step(SliderRow row, int dir);
    }

    private static final class SliderRow extends LinearLayout {
        final TextView title, value;
        final ProgressBarView bar;
        final StepListener listener;
        final int id;

        SliderRow(android.content.Context c, int id, String titleText, StepListener l) {
            super(c);
            this.id = id;
            this.listener = l;
            setOrientation(VERTICAL);
            setFocusable(true);
            setBackground(Theme.focusBackground());
            setPadding(Dp.px(12), Dp.px(6), Dp.px(12), Dp.px(8));

            LinearLayout top = new LinearLayout(c);
            top.setOrientation(HORIZONTAL);
            title = new TextView(c);
            title.setText(titleText);
            title.setTextColor(Theme.text);
            title.setTextSize(14);
            title.setSingleLine(true);
            title.setGravity(Gravity.START);
            value = new TextView(c);
            value.setTextColor(Theme.accent);
            value.setTextSize(13);
            value.setSingleLine(true);
            top.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            top.addView(value, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            addView(top, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            bar = new ProgressBarView(c, false, 6);
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Dp.px(16));
            bp.topMargin = Dp.px(4);
            addView(bar, bp);
        }

        void set(String valueText, float ratio) {
            value.setText(valueText);
            bar.setRatio(ratio);
        }
    }

    // ---------------------------------------------------------------- בנייה

    public MoreScreen(MainActivity host) {
        super(host, Tab.MORE);
        this.host = host;
        this.fx = SoundFx.get(host);
        this.sleep = SleepTimer.get(host);
        this.engine = PlaybackEngine.get(host);
        this.sleepMinutes = Prefs.sleepMinutes(host);
        this.sleepFinishSong = Prefs.sleepFinishSong(host);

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

        settings = new LibraryScreen(host);
        settings.setVisibility(View.GONE);
        addView(settings, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        buildRoot();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        sleep.addListener(this);
        refreshLive();
    }

    @Override
    protected void onDetachedFromWindow() {
        sleep.removeListener(this);
        super.onDetachedFromWindow();
    }

    // ---------------------------------------------------------------- חוזה BaseScreen

    @Override
    public String title() {
        switch (level) {
            case EQ: return "אקולייזר";
            case SLEEP: return "טיימר שינה";
            case HELP: return "עזרה ומידע";
            case SETTINGS: return "הגדרות · ספרייה";
            default: return "עוד";
        }
    }

    @Override
    public String softCenter() {
        return level == SETTINGS ? settings.softCenter() : "בחר";
    }

    @Override
    public String softRight() {
        if (level == SETTINGS) return settings.softRight() == null ? "חזרה" : settings.softRight();
        return level == ROOT ? null : "חזרה";
    }

    @Override
    public boolean capturesTyping() {
        return level == SETTINGS && settings.capturesTyping();
    }

    @Override
    public void onShow() {
        if (level == SETTINGS) settings.onShow();
        else super.onShow();
        refreshLive();
    }

    @Override
    public void onHide() {
        if (level == SETTINGS) settings.onHide();
        else super.onHide();
    }

    @Override
    public boolean onBack() {
        if (level == SETTINGS && settings.onBack()) return true;
        if (level != ROOT) {
            buildRoot();
            return true;
        }
        return false;
    }

    /** פתיחה ישירה של רמה (מתפריט האפשרויות של המסגרת). */
    public void openSection(int section) {
        if (section == EQ) buildEq(0);
        else if (section == SLEEP) buildSleep(0);
        else if (section == HELP) buildHelp();
        else buildRoot();
    }

    @Override
    public boolean onAction(KeyAction a) {
        if (level == SETTINGS) return settings.onAction(a);

        View f = findFocus();
        if (level == EQ) {
            if (f instanceof SliderRow && (a == KeyAction.LEFT || a == KeyAction.RIGHT)) {
                SliderRow r = (SliderRow) f;
                r.listener.step(r, a == KeyAction.RIGHT ? 1 : -1);
                return true;
            }
            if (f == rPreset && (a == KeyAction.LEFT || a == KeyAction.RIGHT)) {
                if (fx.bandCount() > 0) {
                    int n = SoundFx.PRESET_NAMES.length;
                    int p = fx.preset();
                    // RTL כמו כרטיסיות: שמאלה = הבא, ימינה = הקודם
                    int np = p < 0 ? 0 : ((p + (a == KeyAction.LEFT ? 1 : -1)) % n + n) % n;
                    fx.applyPreset(np);
                    buildEq(rows.indexOf(rPreset));
                }
                return true;
            }
        } else if (level == SLEEP && f == rSleepTime) {
            if (a == KeyAction.LEFT || a == KeyAction.RIGHT) {
                setSleepMinutes(sleepMinutes + (a == KeyAction.RIGHT ? 5 : -5));
                return true;
            }
            int d = digitOf(a);
            if (d >= 0) {
                long now = System.currentTimeMillis();
                if (now - lastDigitAt > 1500) typed = 0;
                lastDigitAt = now;
                typed = typed * 10 + d;
                if (typed > 720) typed = d;
                setSleepMinutes(Math.max(1, typed));
                return true;
            }
        }
        return super.onAction(a);
    }

    private static int digitOf(KeyAction a) {
        switch (a) {
            case SEARCH: return 0;
            case FAVORITE: return 1;
            case VOLUME_UP: return 2;
            case ADD_TO_PLAYLIST: return 3;
            case PREVIOUS: return 4;
            case PLAY_PAUSE: return 5;
            case NEXT: return 6;
            case SEEK_BACK: return 7;
            case VOLUME_DOWN: return 8;
            case SEEK_FORWARD: return 9;
            default: return -1;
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

    private void reset(int newLevel) {
        level = newLevel;
        col.removeAllViews();
        rows.clear();
        sliders.clear();
        rEqOn = null;
        rPreset = null;
        rEqSub = null;
        rSleepHead = null;
        rSleepTime = null;
        rootEq = null;
        rootSleep = null;
        sv.setVisibility(View.VISIBLE);
        settings.setVisibility(View.GONE);
        sv.scrollTo(0, 0);
    }

    private void addRow(View v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(Dp.px(2), Dp.px(3), Dp.px(2), Dp.px(3));
        col.addView(v, lp);
        rows.add(v);
    }

    private TextView textRow(CharSequence text, View.OnClickListener click) {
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

    private void focusRow(int idx) {
        if (rows.isEmpty()) return;
        rows.get(Math.max(0, Math.min(idx, rows.size() - 1))).requestFocus();
    }

    private void finishBuild(int focusIdx) {
        host.refreshTitle(this);
        host.refreshSoftKeys();
        focusRow(focusIdx);
    }

    // ---------------------------------------------------------------- תפריט ראשי

    private void buildRoot() {
        reset(ROOT);
        rootEq = textRow(two("אקולייזר", eqSummary()), new View.OnClickListener() {
            @Override public void onClick(View v) { enter(v); buildEq(0); }
        });
        rootSleep = textRow(two("טיימר שינה", sleepSummary()), new View.OnClickListener() {
            @Override public void onClick(View v) { enter(v); buildSleep(0); }
        });
        textRow(two("סרוק ספרייה", "סריקה מלאה עכשיו"), new View.OnClickListener() {
            @Override public void onClick(View v) {
                host.startScan(true, false);
                host.showHint("סורק ספרייה…");
            }
        });
        textRow(two("הגדרות", "ספרייה וסריקה (זמני, עד שלב 14)"), new View.OnClickListener() {
            @Override public void onClick(View v) { enter(v); buildSettings(); }
        });
        textRow(two("עזרה ומידע", "טבלת המקשים"), new View.OnClickListener() {
            @Override public void onClick(View v) { enter(v); buildHelp(); }
        });
        textRow(two("סגור יישום", "עוצר את ההשמעה ויוצא"), new View.OnClickListener() {
            @Override public void onClick(View v) { host.confirmCloseApp(); }
        });
        finishBuild(rootFocus);
    }

    private void enter(View row) {
        int i = rows.indexOf(row);
        if (i >= 0) rootFocus = i;
    }

    private String eqSummary() {
        if (!fx.eqSupported() && !fx.bassSupported() && !fx.virtSupported() && !fx.loudSupported()) {
            return "לא נתמך במכשיר";
        }
        return fx.isOn() ? "פעיל · " + fx.presetName() : "כבוי";
    }

    private String sleepSummary() {
        if (!sleep.isActive()) return "כבוי";
        if (sleep.isWaitingEnd()) return "מחכה לסוף השיר";
        return "נותרו " + remaining();
    }

    private String remaining() {
        long s = (sleep.remainingMs() + 999) / 1000;
        long h = s / 3600, m = (s % 3600) / 60, sec = s % 60;
        if (h > 0) return String.format(Locale.US, "%d:%02d:%02d", h, m, sec);
        return String.format(Locale.US, "%d:%02d", m, sec);
    }

    // ---------------------------------------------------------------- אקולייזר

    private String dbText(int mb) {
        return String.format(Locale.US, "%+.1f dB", mb / 100f);
    }

    private String pctText(int v) {
        return (v / 10) + "%";
    }

    private void buildEq(int focusIdx) {
        reset(EQ);
        boolean any = fx.eqSupported() || fx.bassSupported() || fx.virtSupported() || fx.loudSupported();
        if (!any) {
            textRow(two("האקולייזר לא נתמך במכשיר", "אין אפקטי שמע זמינים"), null);
            finishBuild(0);
            return;
        }

        rEqOn = textRow(two("אקולייזר: " + (fx.isOn() ? "פעיל" : "כבוי"), "OK מחליף"), new View.OnClickListener() {
            @Override public void onClick(View v) {
                fx.setOn(!fx.isOn());
                rEqOn.setText(two("אקולייזר: " + (fx.isOn() ? "פעיל" : "כבוי"), "OK מחליף"));
                host.showHint(fx.isOn() ? "אקולייזר פעיל" : "אקולייזר כבוי");
            }
        });

        if (fx.eqSupported()) {
            rPreset = textRow(two("מצב: " + fx.presetName(), "OK או ←→ להחלפה"), new View.OnClickListener() {
                @Override public void onClick(View v) { choosePreset(); }
            });
            final int bands = fx.bandCount();
            final int min = fx.minLevel(), max = fx.maxLevel();
            for (int i = 0; i < bands; i++) {
                SliderRow r = new SliderRow(host, i, fx.bandLabel(i), new StepListener() {
                    @Override public void step(SliderRow row, int dir) {
                        int v = fx.bandLevel(row.id) + dir * 100;
                        fx.setBandLevel(row.id, v);
                        row.set(dbText(fx.bandLevel(row.id)),
                                (fx.bandLevel(row.id) - min) / (float) (max - min));
                        refreshPresetRow();
                    }
                });
                r.set(dbText(fx.bandLevel(i)), (fx.bandLevel(i) - min) / (float) (max - min));
                addRow(r);
                sliders.add(r);
            }
        }
        if (fx.bassSupported()) {
            SliderRow r = new SliderRow(host, 100, "בס", new StepListener() {
                @Override public void step(SliderRow row, int dir) {
                    fx.setBass(fx.bass() + dir * 100);
                    row.set(pctText(fx.bass()), fx.bass() / 1000f);
                }
            });
            r.set(pctText(fx.bass()), fx.bass() / 1000f);
            addRow(r);
        }
        if (fx.virtSupported()) {
            SliderRow r = new SliderRow(host, 101, "וירטואלייזר (שמע מרחבי)", new StepListener() {
                @Override public void step(SliderRow row, int dir) {
                    fx.setVirt(fx.virt() + dir * 100);
                    row.set(pctText(fx.virt()), fx.virt() / 1000f);
                }
            });
            r.set(pctText(fx.virt()), fx.virt() / 1000f);
            addRow(r);
        }
        if (fx.loudSupported()) {
            SliderRow r = new SliderRow(host, 102, "לאודנס (הגברה)", new StepListener() {
                @Override public void step(SliderRow row, int dir) {
                    fx.setLoud(fx.loud() + dir * 100);
                    row.set(dbText(fx.loud()), fx.loud() / 1000f);
                }
            });
            r.set(dbText(fx.loud()), fx.loud() / 1000f);
            addRow(r);
        }
        textRow(two("איפוס", "שטוח, בלי בס/וירטואלייזר/לאודנס"), new View.OnClickListener() {
            @Override public void onClick(View v) {
                fx.reset();
                host.showHint("האקולייזר אופס");
                buildEq(rows.indexOf(v));
            }
        });

        ArrayList<String> missing = new ArrayList<String>();
        if (!fx.eqSupported()) missing.add("אקולייזר");
        if (!fx.bassSupported()) missing.add("בס");
        if (!fx.virtSupported()) missing.add("וירטואלייזר");
        if (!fx.loudSupported()) missing.add("לאודנס");
        if (!missing.isEmpty()) {
            StringBuilder sb = new StringBuilder("לא נתמך במכשיר: ");
            for (int i = 0; i < missing.size(); i++) {
                if (i > 0) sb.append(", ");
                sb.append(missing.get(i));
            }
            note(sb.toString());
        }
        finishBuild(focusIdx);
    }

    private void refreshPresetRow() {
        if (rPreset != null) rPreset.setText(two("מצב: " + fx.presetName(), "OK או ←→ להחלפה"));
    }

    private void choosePreset() {
        final String[] names = SoundFx.PRESET_NAMES;
        String[] labels = new String[names.length];
        for (int i = 0; i < names.length; i++) {
            labels[i] = (i == fx.preset() ? "● " : "") + names[i];
        }
        host.showMenu("מצב אקולייזר", labels, new OverlayMenu.Listener() {
            @Override public void onPick(int index) {
                fx.applyPreset(index);
                if (!fx.isOn()) fx.setOn(true);
                buildEq(rows.indexOf(rPreset));
            }

            @Override public void onDismiss() {}
        });
    }

    // ---------------------------------------------------------------- טיימר שינה

    private void setSleepMinutes(int m) {
        sleepMinutes = Math.max(1, Math.min(720, m));
        Prefs.setSleepMinutes(host, sleepMinutes);
        if (rSleepTime != null) rSleepTime.setText(sleepTimeText());
    }

    private CharSequence sleepTimeText() {
        return two("זמן: " + sleepMinutes + " דקות", "←→ ±5 דקות · או הקלד מספר במקשים");
    }

    private void buildSleep(int focusIdx) {
        reset(SLEEP);
        rSleepHead = new TextView(host);
        rSleepHead.setTextSize(22);
        rSleepHead.setGravity(Gravity.CENTER);
        rSleepHead.setPadding(0, Dp.px(10), 0, Dp.px(10));
        col.addView(rSleepHead);
        updateSleepHead();

        rSleepTime = textRow(sleepTimeText(), null);
        textRow(two("סיים את השיר הנוכחי: " + (sleepFinishSong ? "כן" : "לא"),
                "בסוף הזמן ממתין לסוף השיר"), new View.OnClickListener() {
            @Override public void onClick(View v) {
                sleepFinishSong = !sleepFinishSong;
                Prefs.setSleepFinishSong(host, sleepFinishSong);
                ((TextView) v).setText(two("סיים את השיר הנוכחי: " + (sleepFinishSong ? "כן" : "לא"),
                        "בסוף הזמן ממתין לסוף השיר"));
            }
        });
        if (sleep.isActive()) {
            textRow("בטל טיימר", new View.OnClickListener() {
                @Override public void onClick(View v) {
                    sleep.cancel();
                    host.showHint("טיימר השינה בוטל");
                }
            });
            textRow("הוסף 10 דקות", new View.OnClickListener() {
                @Override public void onClick(View v) {
                    sleep.addMinutes(10);
                    host.showHint("נוספו 10 דקות");
                    updateSleepHead();
                }
            });
        } else {
            textRow("התחל טיימר", new View.OnClickListener() {
                @Override public void onClick(View v) {
                    sleep.start(sleepMinutes, sleepFinishSong);
                    host.showHint("טיימר שינה: " + sleepMinutes + " דקות");
                    buildSleep(2);
                }
            });
        }
        finishBuild(focusIdx);
    }

    private void updateSleepHead() {
        if (rSleepHead == null) return;
        if (!sleep.isActive()) {
            rSleepHead.setTextColor(Theme.dim);
            rSleepHead.setText("הטיימר כבוי");
        } else if (sleep.isWaitingEnd()) {
            rSleepHead.setTextColor(Theme.accent);
            rSleepHead.setText("מחכה לסוף השיר");
        } else {
            rSleepHead.setTextColor(Theme.accent);
            rSleepHead.setText("נותרו " + remaining());
        }
    }

    @Override
    public void onTick() {
        refreshLive();
    }

    @Override
    public void onStopped(String message) {
        if (level == SLEEP) buildSleep(rows.indexOf(rSleepTime) + 2 < 0 ? 0 : 2);
        refreshLive();
    }

    /** מרענן כיתובים חיים (זמן שנותר) ברמה הפעילה. */
    private void refreshLive() {
        if (level == SLEEP) updateSleepHead();
        else if (level == ROOT) {
            if (rootEq != null) rootEq.setText(two("אקולייזר", eqSummary()));
            if (rootSleep != null) rootSleep.setText(two("טיימר שינה", sleepSummary()));
        }
    }

    // ---------------------------------------------------------------- עזרה

    private void buildHelp() {
        reset(HELP);
        for (KeyAction a : KeyAction.values()) {
            if (a.isPlayerKey()) helpRow(a.key, a.label);
        }
        helpRow("↑ ↓", "בין פריטים");
        helpRow("← →", "בין הכרטיסיות (בגריד: בין תאים)");
        helpRow("OK", "בחירה");
        helpRow("OK ארוך", "תפריט פעולות על הפריט");
        helpRow("מקש רך שמאלי / Menu", "אפשרויות");
        helpRow("מקש רך ימני / Back", "חזרה");
        helpRow("7 / 9", "אחורה/קדימה " + Prefs.seekStepSec(host) + " שניות (גם בהחזקה)");
        helpRow("2 / 8", "עוצמה (גם בהחזקה)");
        textRow(two("KeyPlayer", versionText()), null);
        finishBuild(0);
    }

    private void helpRow(String key, String desc) {
        SpannableStringBuilder sb = new SpannableStringBuilder(key);
        sb.setSpan(new ForegroundColorSpan(Theme.accent), 0, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new StyleSpan(Typeface.BOLD), 0, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.append("   ").append(desc);
        textRow(sb, null);
    }

    private String versionText() {
        try {
            String v = host.getPackageManager().getPackageInfo(host.getPackageName(), 0).versionName;
            return "גרסה " + v;
        } catch (Exception e) {
            return "KeyPlayer";
        }
    }

    // ---------------------------------------------------------------- הגדרות (זמני)

    private void buildSettings() {
        reset(SETTINGS);
        sv.setVisibility(View.GONE);
        settings.setVisibility(View.VISIBLE);
        settings.onShow();
        host.refreshTitle(this);
        host.refreshSoftKeys();
    }
}