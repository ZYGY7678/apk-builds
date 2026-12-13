package com.gemini.agent;

import android.app.Activity;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.method.PasswordTransformationMethod;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final HashSet<Long> expanded = new HashSet<Long>();

    private FrameLayout rootFrame;
    private LinearLayout chatPage, settingsPage;

    // chat page
    private ScrollView chatScroll;
    private LinearLayout chatCol, banner;
    private TextView bannerText, headerStatus, sendIcon;
    private View headerDot;
    private EditText input;
    private FrameLayout sendBtn;
    private LinearLayout liveCard;
    private TextView liveStepV, liveTextV;

    // settings page
    private final EditText[] keyFields = new EditText[KeyPool.COUNT];
    private EditText modelField;
    private TextView keysCount, logView;
    private TextView permAcc, permOvl, permBat;
    private boolean keysShown = false;

    private final Runnable renderAll = new Runnable() {
        @Override
        public void run() {
            renderChat(true);
            updateHeader();
            updateSend();
            updateBanner();
        }
    };

    private final Runnable logRefresh = new Runnable() {
        @Override
        public void run() {
            if (logView != null) logView.setText(AgentLog.tail(80));
        }
    };

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            updateLive();
            if (liveCard != null) ui.postDelayed(this, 1000);
        }
    };

    // ------------------------------------------------------------------ lifecycle

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ChatStore.init(this);
        getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        getWindow().setStatusBarColor(Ui.BG);
        getWindow().setNavigationBarColor(Ui.BG);

        rootFrame = new FrameLayout(this);
        rootFrame.setBackgroundColor(Ui.BG);
        buildChatPage();
        buildSettingsPage();
        rootFrame.addView(chatPage, new FrameLayout.LayoutParams(MATCH, MATCH));
        rootFrame.addView(settingsPage, new FrameLayout.LayoutParams(MATCH, MATCH));
        settingsPage.setVisibility(View.GONE);
        setContentView(rootFrame);

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        try {
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).cancel(2);
        } catch (Throwable ignored) { }
        ChatStore.setListener(new ChatStore.Listener() {
            @Override
            public void onChanged() { ui.post(renderAll); }
        });
        LiveStatus.setListener(new LiveStatus.Listener() {
            @Override
            public void onLive() {
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        if (AgentService.running != (liveCard != null)) renderAll.run();
                        else updateLive();
                    }
                });
            }
        });
        AgentLog.setListener(new AgentLog.Listener() {
            @Override
            public void onLine(String line) {
                ui.removeCallbacks(logRefresh);
                ui.postDelayed(logRefresh, 150);
            }
        });
        renderAll.run();
        refreshSettings();
        logRefresh.run();
    }

    @Override
    protected void onPause() {
        ChatStore.setListener(null);
        LiveStatus.setListener(null);
        AgentLog.setListener(null);
        ui.removeCallbacks(tick);
        saveAll();
        super.onPause();
    }

    @Override
    public void onBackPressed() {
        if (settingsPage.getVisibility() == View.VISIBLE) showChat();
        else super.onBackPressed();
    }

    // ------------------------------------------------------------------ chat page

    private void buildChatPage() {
        chatPage = new LinearLayout(this);
        chatPage.setOrientation(LinearLayout.VERTICAL);

        // header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(16), dp(10), dp(12), dp(10));

        TextView logo = Ui.text(this, "✦", 20, 0xFFFFFFFF, true);
        logo.setGravity(Gravity.CENTER);
        logo.setBackground(Ui.gradient(this, 14, Ui.BLUE, Ui.PURPLE, Ui.PINK));
        header.addView(logo, new LinearLayout.LayoutParams(dp(42), dp(42)));

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.addView(Ui.text(this, "סוכן גימיני", 18, Ui.TEXT, true));
        LinearLayout st = new LinearLayout(this);
        st.setOrientation(LinearLayout.HORIZONTAL);
        st.setGravity(Gravity.CENTER_VERTICAL);
        headerDot = Ui.dot(this, Ui.GREEN, 8);
        st.addView(headerDot);
        headerStatus = Ui.text(this, "", 12, Ui.TEXT2, false);
        st.addView(headerStatus, Ui.lp(this, WRAP, WRAP, 0, 0, 0, 0));
        headerStatus.setPadding(dp(6), 0, 0, 0);
        titles.addView(st);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, WRAP, 1f);
        tl.setMarginStart(dp(12));
        header.addView(titles, tl);

        TextView gear = Ui.text(this, "⚙", 20, Ui.TEXT2, false);
        gear.setGravity(Gravity.CENTER);
        gear.setBackground(Ui.ripple(this, Ui.shape(this, Ui.SURFACE, 21), 21));
        gear.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { showSettings(); }
        });
        header.addView(gear, new LinearLayout.LayoutParams(dp(42), dp(42)));
        chatPage.addView(header, new LinearLayout.LayoutParams(MATCH, WRAP));

        // setup banner
        banner = new LinearLayout(this);
        banner.setOrientation(LinearLayout.HORIZONTAL);
        banner.setGravity(Gravity.CENTER_VERTICAL);
        banner.setPadding(dp(14), dp(10), dp(10), dp(10));
        banner.setBackground(Ui.stroke(this, 0x22F2C94C, 0x55F2C94C, 16));
        bannerText = Ui.text(this, "", 13, 0xFFF2D675, false);
        banner.addView(bannerText, new LinearLayout.LayoutParams(0, WRAP, 1f));
        TextView bb = Ui.pill(this, "הגדרות", 0xFF1A1400, Ui.YELLOW, 0);
        bb.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { showSettings(); }
        });
        banner.addView(bb);
        banner.setVisibility(View.GONE);
        chatPage.addView(banner, Ui.lp(this, MATCH, WRAP, 12, 0, 12, 4));

        // messages
        chatScroll = new ScrollView(this);
        chatScroll.setFillViewport(true);
        chatScroll.setVerticalScrollBarEnabled(false);
        chatCol = new LinearLayout(this);
        chatCol.setOrientation(LinearLayout.VERTICAL);
        chatCol.setPadding(dp(12), dp(8), dp(12), dp(8));
        chatScroll.addView(chatCol, new ViewGroup.LayoutParams(MATCH, WRAP));
        chatScroll.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or2, int ob) {
                if (b - t < ob - ot) scrollBottom();
            }
        });
        chatPage.addView(chatScroll, new LinearLayout.LayoutParams(MATCH, 0, 1f));

        // composer
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.BOTTOM);
        bar.setBackground(Ui.stroke(this, Ui.SURFACE, Ui.STROKE, 28));
        bar.setPadding(dp(18), dp(5), dp(5), dp(5));

        input = new EditText(this);
        input.setBackground(null);
        input.setHint("תכתוב לי מה לעשות בטלפון…");
        input.setHintTextColor(Ui.TEXT2);
        input.setTextColor(Ui.TEXT);
        input.setTextSize(15);
        input.setMaxLines(5);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setPadding(0, dp(11), dp(8), dp(11));
        input.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        bar.addView(input, new LinearLayout.LayoutParams(0, WRAP, 1f));

        sendBtn = new FrameLayout(this);
        sendIcon = Ui.text(this, "↑", 22, 0xFFFFFFFF, true);
        sendIcon.setGravity(Gravity.CENTER);
        sendBtn.addView(sendIcon, new FrameLayout.LayoutParams(MATCH, MATCH));
        sendBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (AgentService.running) stopAgent();
                else sendTask();
            }
        });
        bar.addView(sendBtn, new LinearLayout.LayoutParams(dp(44), dp(44)));
        chatPage.addView(bar, Ui.lp(this, MATCH, WRAP, 12, 6, 12, 12));
    }

    private void renderChat(boolean toBottom) {
        chatCol.removeAllViews();
        liveCard = null;
        ArrayList<ChatStore.Msg> list = ChatStore.snapshot();
        if (list.isEmpty() && !AgentService.running) chatCol.addView(buildEmpty());
        for (ChatStore.Msg m : list) {
            chatCol.addView(m.type == ChatStore.USER ? userBubble(m) : reportCard(m));
        }
        ui.removeCallbacks(tick);
        if (AgentService.running) {
            chatCol.addView(buildLive());
            updateLive();
            ui.postDelayed(tick, 1000);
        }
        if (toBottom) scrollBottom();
    }

    private void scrollBottom() {
        chatScroll.post(new Runnable() {
            @Override
            public void run() { chatScroll.fullScroll(View.FOCUS_DOWN); }
        });
    }

    private View buildEmpty() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setPadding(dp(8), dp(40), dp(8), dp(8));

        TextView star = Ui.text(this, "✦", 38, 0xFFFFFFFF, true);
        star.setGravity(Gravity.CENTER);
        star.setBackground(Ui.gradient(this, 42, Ui.BLUE, Ui.PURPLE, Ui.PINK));
        c.addView(star, new LinearLayout.LayoutParams(dp(84), dp(84)));

        TextView t = Ui.text(this, "במה אוכל לעזור?", 24, Ui.TEXT, true);
        t.setGravity(Gravity.CENTER);
        c.addView(t, Ui.lp(this, WRAP, WRAP, 0, 20, 0, 0));
        TextView s = Ui.text(this, "אני שולט בטלפון בשבילך: פותח אפליקציות, מקליד ולוחץ, ובסוף חוזר לכאן ומדווח לך מה עשיתי.", 14, Ui.TEXT2, false);
        s.setGravity(Gravity.CENTER);
        s.setLineSpacing(dp(3), 1f);
        c.addView(s, Ui.lp(this, WRAP, WRAP, 24, 8, 24, 20));

        String[] ideas = {
                "פתח את כרום וחפש מזג אוויר למחר",
                "תגדיר שעון מעורר לשבע בבוקר",
                "תבדוק כמה סוללה נשארה בטלפון"
        };
        for (final String idea : ideas) {
            TextView chip = Ui.text(this, idea, 13, Ui.TEXT, false);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(16), dp(10), dp(16), dp(10));
            chip.setBackground(Ui.ripple(this, Ui.stroke(this, Ui.SURFACE, Ui.STROKE, 20), 20));
            chip.setClickable(true);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    input.setText(idea);
                    input.setSelection(idea.length());
                    input.requestFocus();
                }
            });
            c.addView(chip, Ui.lp(this, WRAP, WRAP, 0, 8, 0, 0));
        }
        return c;
    }

    private View userBubble(ChatStore.Msg m) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setGravity(Gravity.START);
        TextView t = Ui.text(this, m.text, 15, 0xFFFFFFFF, false);
        t.setLineSpacing(dp(2), 1f);
        t.setPadding(dp(14), dp(10), dp(14), dp(10));
        t.setMaxWidth((int) (getResources().getDisplayMetrics().widthPixels * 0.8f));
        t.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        t.setBackground(Ui.bubble(this, new int[]{Ui.BLUE, Ui.PURPLE}, 0, 0, 20, 20, 6, 20));
        wrap.addView(t);
        TextView time = Ui.text(this, fmtTime(m.time), 10, Ui.TEXT2, false);
        time.setPadding(dp(4), dp(3), dp(4), 0);
        wrap.addView(time);
        wrap.setLayoutParams(Ui.lp(this, MATCH, WRAP, 0, 10, 0, 2));
        return wrap;
    }

    private View reportCard(final ChatStore.Msg m) {
        int color;
        String icon, label;
        String s = m.status;
        if (s.equals("success")) { color = Ui.GREEN; icon = "✓"; label = "הושלם בהצלחה"; }
        else if (s.equals("partial")) { color = Ui.YELLOW; icon = "!"; label = "הושלם חלקית"; }
        else if (s.equals("question")) { color = Ui.BLUE; icon = "?"; label = "הסוכן צריך ממך תשובה"; }
        else if (s.equals("stopped")) { color = Ui.TEXT2; icon = "■"; label = "נעצר"; }
        else { color = Ui.RED; icon = "✕"; label = "המשימה לא הושלמה"; }

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.setBackground(Ui.bubble(this, null, Ui.SURFACE, Ui.STROKE, 20, 20, 20, 6));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView ic = Ui.text(this, icon, 14, color, true);
        ic.setGravity(Gravity.CENTER);
        ic.setBackground(Ui.shape(this, (color & 0x00FFFFFF) | 0x26000000, 20));
        head.addView(ic, new LinearLayout.LayoutParams(dp(28), dp(28)));
        TextView lb = Ui.text(this, label, 14, color, true);
        lb.setPadding(dp(8), 0, 0, 0);
        head.addView(lb, new LinearLayout.LayoutParams(0, WRAP, 1f));
        head.addView(Ui.text(this, fmtTime(m.time), 11, Ui.TEXT2, false));
        card.addView(head);

        TextView msg = Ui.text(this, m.text, 15, Ui.TEXT, false);
        msg.setLineSpacing(dp(3), 1f);
        msg.setTextIsSelectable(true);
        msg.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        card.addView(msg, Ui.lp(this, MATCH, WRAP, 0, 10, 0, 0));

        if (s.equals("question")) {
            card.addView(Ui.text(this, "ענה כאן בצ׳אט והסוכן ימשיך מאותה נקודה.", 12, Ui.TEXT2, false), Ui.lp(this, WRAP, WRAP, 0, 8, 0, 0));
        }

        if (m.stepCount > 0 || m.durationMs > 0) {
            long sec = Math.max(1, m.durationMs / 1000);
            String meta = (m.stepCount > 0 ? m.stepCount + " צעדים · " : "") + fmtDur(sec);
            card.addView(Ui.text(this, meta, 12, Ui.TEXT2, false), Ui.lp(this, WRAP, WRAP, 0, 8, 0, 0));
        }

        if (!m.steps.isEmpty()) {
            final long id = m.time;
            final boolean open = expanded.contains(id);
            final TextView toggle = Ui.text(this, (open ? "מה עשיתי ▴" : "מה עשיתי ▾"), 13, Ui.BLUE, true);
            toggle.setPadding(0, dp(6), 0, dp(4));
            card.addView(toggle, Ui.lp(this, WRAP, WRAP, 0, 6, 0, 0));

            final LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setVisibility(open ? View.VISIBLE : View.GONE);
            for (int i = 0; i < m.steps.size(); i++) {
                TextView row = Ui.text(this, (i + 1) + ".  " + m.steps.get(i), 13, Ui.TEXT2, false);
                row.setLineSpacing(dp(2), 1f);
                row.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
                box.addView(row, Ui.lp(this, MATCH, WRAP, 0, 3, 0, 0));
            }
            card.addView(box);
            toggle.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    boolean show = box.getVisibility() != View.VISIBLE;
                    box.setVisibility(show ? View.VISIBLE : View.GONE);
                    toggle.setText(show ? "מה עשיתי ▴" : "מה עשיתי ▾");
                    if (show) expanded.add(id); else expanded.remove(id);
                }
            });
        }
        card.setLayoutParams(Ui.lp(this, MATCH, WRAP, 0, 10, 28, 2));
        return card;
    }

    private View buildLive() {
        liveCard = new LinearLayout(this);
        liveCard.setOrientation(LinearLayout.VERTICAL);
        liveCard.setPadding(dp(14), dp(12), dp(14), dp(14));
        liveCard.setBackground(Ui.bubble(this, null, 0xFF141B2B, 0x664C8DF6, 20, 20, 20, 6));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        View d = Ui.dot(this, Ui.BLUE, 10);
        head.addView(d);
        Ui.pulse(d);
        TextView t = Ui.text(this, "הסוכן עובד", 13, 0xFF8AB4FF, true);
        t.setPadding(dp(8), 0, 0, 0);
        head.addView(t);
        liveStepV = Ui.text(this, "", 12, Ui.TEXT2, false);
        liveStepV.setPadding(dp(8), 0, 0, 0);
        head.addView(liveStepV, new LinearLayout.LayoutParams(0, WRAP, 1f));
        TextView stop = Ui.pill(this, "עצור", Ui.RED, 0x22EB5757, 0);
        stop.setPadding(dp(14), dp(6), dp(14), dp(6));
        stop.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { stopAgent(); }
        });
        head.addView(stop);
        liveCard.addView(head);

        liveTextV = Ui.text(this, "", 16, Ui.TEXT, false);
        liveTextV.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        liveCard.addView(liveTextV, Ui.lp(this, MATCH, WRAP, 0, 10, 0, 0));
        liveCard.setLayoutParams(Ui.lp(this, MATCH, WRAP, 0, 10, 28, 2));
        return liveCard;
    }

    private void updateLive() {
        if (liveCard == null) return;
        liveTextV.setText(LiveStatus.text);
        long sec = Math.max(0, (System.currentTimeMillis() - LiveStatus.startedAt) / 1000);
        int step = LiveStatus.step;
        liveStepV.setText((step > 0 ? "צעד " + step + " · " : "") + fmtDur(sec));
    }

    private void updateHeader() {
        boolean run = AgentService.running;
        int color;
        String s;
        if (run) { color = Ui.BLUE; s = "עובד על המשימה…"; }
        else if (missing().length() > 0) { color = Ui.YELLOW; s = "נדרשת הגדרה"; }
        else { color = Ui.GREEN; s = "מוכן לעבודה"; }
        headerDot.setBackground(Ui.shape(this, color, 10));
        headerStatus.setText(s);
        if (run) Ui.pulse(headerDot); else headerDot.clearAnimation();
    }

    private void updateSend() {
        boolean run = AgentService.running;
        if (run) {
            sendBtn.setBackground(Ui.ripple(this, Ui.shape(this, Ui.RED, 22), 22));
            sendIcon.setText("■");
            sendIcon.setTextSize(15);
            input.setEnabled(false);
            input.setHint("הסוכן עובד…");
        } else {
            sendBtn.setBackground(Ui.ripple(this, Ui.gradient(this, 22, Ui.BLUE, Ui.PURPLE), 22));
            sendIcon.setText("↑");
            sendIcon.setTextSize(22);
            input.setEnabled(true);
            input.setHint("תכתוב לי מה לעשות בטלפון…");
        }
    }

    private void updateBanner() {
        String m = missing();
        if (m.length() == 0 || AgentService.running) {
            banner.setVisibility(View.GONE);
        } else {
            bannerText.setText("חסר: " + m);
            banner.setVisibility(View.VISIBLE);
        }
    }

    /** Human-readable list of what is still missing, or "" if all is ready. */
    private String missing() {
        ArrayList<String> l = new ArrayList<String>();
        if (keysActive() == 0) l.add("מפתח Gemini");
        if (AgentAccessibilityService.instance == null) l.add("שירות נגישות");
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) l.add("הצגה מעל אפליקציות");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < l.size(); i++) {
            if (i > 0) sb.append(" · ");
            sb.append(l.get(i));
        }
        return sb.toString();
    }

    private int keysActive() {
        int n = 0;
        for (int i = 0; i < KeyPool.COUNT; i++) {
            if (KeyPool.prefs(this).getString("key" + i, "").trim().length() > 0) n++;
        }
        return n;
    }

    // ------------------------------------------------------------------ actions

    private void sendTask() {
        String task = input.getText().toString().trim();
        if (task.length() == 0) return;
        saveAll();
        KeyPool.load(this);
        if (KeyPool.activeCount() == 0) {
            Toast.makeText(this, "הוסף לפחות מפתח Gemini אחד בהגדרות", Toast.LENGTH_LONG).show();
            showSettings();
            return;
        }
        if (AgentAccessibilityService.instance == null) {
            Toast.makeText(this, "שירות הנגישות לא פעיל. פותח את ההגדרות…", Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            return;
        }
        if (AgentService.running) {
            Toast.makeText(this, "הסוכן כבר רץ", Toast.LENGTH_SHORT).show();
            return;
        }
        ChatStore.addUser(task);
        input.setText("");
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            imm.hideSoftInputFromWindow(input.getWindowToken(), 0);
        } catch (Throwable ignored) { }
        Intent i = new Intent(this, AgentService.class).setAction(AgentService.ACTION_START).putExtra("task", task);
        startForegroundService(i);
        moveTaskToBack(true);
    }

    private void stopAgent() {
        startService(new Intent(this, AgentService.class).setAction(AgentService.ACTION_STOP));
    }

    private void showSettings() {
        chatPage.setVisibility(View.GONE);
        settingsPage.setVisibility(View.VISIBLE);
        refreshSettings();
    }

    private void showChat() {
        saveAll();
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            imm.hideSoftInputFromWindow(rootFrame.getWindowToken(), 0);
        } catch (Throwable ignored) { }
        settingsPage.setVisibility(View.GONE);
        chatPage.setVisibility(View.VISIBLE);
        renderAll.run();
    }

    // ------------------------------------------------------------------ settings page

    private void buildSettingsPage() {
        settingsPage = new LinearLayout(this);
        settingsPage.setOrientation(LinearLayout.VERTICAL);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(12), dp(10), dp(16), dp(10));
        TextView back = Ui.text(this, "→", 22, Ui.TEXT, true);
        back.setGravity(Gravity.CENTER);
        back.setBackground(Ui.ripple(this, Ui.shape(this, Ui.SURFACE, 21), 21));
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { showChat(); }
        });
        bar.addView(back, new LinearLayout.LayoutParams(dp(42), dp(42)));
        TextView title = Ui.text(this, "הגדרות", 20, Ui.TEXT, true);
        title.setPadding(dp(14), 0, 0, 0);
        bar.addView(title);
        settingsPage.addView(bar, new LinearLayout.LayoutParams(MATCH, WRAP));

        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(12), dp(4), dp(12), dp(24));
        sv.addView(col, new ViewGroup.LayoutParams(MATCH, WRAP));
        settingsPage.addView(sv, new LinearLayout.LayoutParams(MATCH, 0, 1f));

        // keys
        LinearLayout keys = card(col, "מפתחות Gemini API",
                "עד 5 מפתחות, מחשבונות שונים. כשלמפתח נגמרת המכסה הסוכן עובר אוטומטית לבא.");
        keysCount = Ui.text(this, "", 12, Ui.BLUE, true);
        keys.addView(keysCount, Ui.lp(this, WRAP, WRAP, 0, 0, 0, 6));
        for (int i = 0; i < KeyPool.COUNT; i++) {
            final EditText e = field("מפתח " + (i + 1));
            e.setSingleLine(true);
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            e.setTransformationMethod(PasswordTransformationMethod.getInstance());
            e.setText(KeyPool.prefs(this).getString("key" + i, ""));
            e.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence s, int a, int c, int d) { }
                public void onTextChanged(CharSequence s, int a, int c, int d) { }
                public void afterTextChanged(Editable s) { saveAll(); updateKeysCount(); }
            });
            keyFields[i] = e;
            keys.addView(e, Ui.lp(this, MATCH, WRAP, 0, 6, 0, 0));
        }
        final TextView showKeys = Ui.pill(this, "הצג מפתחות", Ui.TEXT, Ui.SURFACE2, 0);
        showKeys.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                keysShown = !keysShown;
                for (EditText e : keyFields) {
                    e.setTransformationMethod(keysShown ? null : PasswordTransformationMethod.getInstance());
                }
                showKeys.setText(keysShown ? "הסתר מפתחות" : "הצג מפתחות");
            }
        });
        keys.addView(showKeys, Ui.lp(this, WRAP, WRAP, 0, 12, 0, 0));

        // model
        LinearLayout model = card(col, "מודל", "ברירת המחדל: " + AgentService.DEFAULT_MODEL);
        modelField = field("שם המודל");
        modelField.setSingleLine(true);
        modelField.setText(KeyPool.prefs(this).getString("model", AgentService.DEFAULT_MODEL));
        model.addView(modelField, Ui.lp(this, MATCH, WRAP, 0, 4, 0, 0));

        // behaviour
        LinearLayout beh = card(col, "התנהגות", null);
        beh.addView(toggle("חלונית צפה בצד המסך בזמן עבודה", "overlay"));
        beh.addView(toggle("חזור לאפליקציה כשהמשימה מסתיימת", "return_to_app"));

        // permissions
        LinearLayout perms = card(col, "הרשאות", null);
        permAcc = permRow(perms, "שירות נגישות", new Runnable() {
            public void run() { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
        });
        permOvl = permRow(perms, "הצגה מעל אפליקציות", new Runnable() {
            public void run() {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
            }
        });
        permBat = permRow(perms, "ללא אופטימיזציית סוללה", new Runnable() {
            public void run() {
                startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName())));
            }
        });
        TextView appInfo = Ui.pill(this, "פרטי האפליקציה", Ui.TEXT, Ui.SURFACE2, 0);
        appInfo.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
            }
        });
        perms.addView(appInfo, Ui.lp(this, WRAP, WRAP, 0, 12, 0, 0));
        perms.addView(Ui.text(this, "אם שירות הנגישות אפור: בפרטי האפליקציה לחץ ⋮ ואשר ״הגדרות מוגבלות״.", 12, Ui.TEXT2, false),
                Ui.lp(this, MATCH, WRAP, 0, 8, 0, 0));

        // chat + log
        LinearLayout data = card(col, "שיחה ולוג", null);
        TextView clearChat = Ui.pill(this, "נקה שיחה", Ui.RED, 0x22EB5757, 0);
        clearChat.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ChatStore.clear();
                Toast.makeText(MainActivity.this, "השיחה נוקתה", Toast.LENGTH_SHORT).show();
            }
        });
        data.addView(clearChat, Ui.lp(this, WRAP, WRAP, 0, 0, 0, 0));

        final TextView logToggle = Ui.text(this, "לוג מפורט ▾", 14, Ui.BLUE, true);
        logToggle.setPadding(0, dp(14), 0, dp(4));
        data.addView(logToggle);
        final LinearLayout logBox = new LinearLayout(this);
        logBox.setOrientation(LinearLayout.VERTICAL);
        logBox.setVisibility(View.GONE);
        logView = Ui.text(this, "", 11, Ui.TEXT2, false);
        logView.setTypeface(Typeface.MONOSPACE);
        logView.setTextIsSelectable(true);
        logView.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        logBox.addView(logView);
        TextView clearLog = Ui.pill(this, "נקה לוג", Ui.TEXT, Ui.SURFACE2, 0);
        clearLog.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AgentLog.clear();
                logRefresh.run();
            }
        });
        logBox.addView(clearLog, Ui.lp(this, WRAP, WRAP, 0, 10, 0, 0));
        data.addView(logBox);
        logToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean show = logBox.getVisibility() != View.VISIBLE;
                logBox.setVisibility(show ? View.VISIBLE : View.GONE);
                logToggle.setText(show ? "לוג מפורט ▴" : "לוג מפורט ▾");
                logRefresh.run();
            }
        });
    }

    private LinearLayout card(LinearLayout parent, String title, String subtitle) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(16), dp(14), dp(16), dp(16));
        c.setBackground(Ui.stroke(this, Ui.SURFACE, Ui.STROKE, 20));
        c.addView(Ui.text(this, title, 15, Ui.TEXT, true));
        if (subtitle != null) {
            TextView s = Ui.text(this, subtitle, 12, Ui.TEXT2, false);
            s.setLineSpacing(dp(2), 1f);
            c.addView(s, Ui.lp(this, MATCH, WRAP, 0, 4, 0, 6));
        }
        parent.addView(c, Ui.lp(this, MATCH, WRAP, 0, 8, 0, 0));
        return c;
    }

    private EditText field(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(Ui.TEXT2);
        e.setTextColor(Ui.TEXT);
        e.setTextSize(14);
        e.setPadding(dp(14), dp(11), dp(14), dp(11));
        e.setBackground(Ui.stroke(this, Ui.SURFACE2, Ui.STROKE, 12));
        e.setTextDirection(View.TEXT_DIRECTION_LTR);
        e.setGravity(Gravity.START);
        return e;
    }

    private Switch toggle(String label, final String prefKey) {
        Switch s = new Switch(this);
        s.setText(label);
        s.setTextColor(Ui.TEXT);
        s.setTextSize(14);
        s.setPadding(0, dp(8), 0, dp(8));
        int[][] states = new int[][]{{android.R.attr.state_checked}, {-android.R.attr.state_checked}};
        s.setThumbTintList(new ColorStateList(states, new int[]{0xFFFFFFFF, 0xFFB0B7C3}));
        s.setTrackTintList(new ColorStateList(states, new int[]{Ui.BLUE, 0xFF3A4150}));
        s.setChecked(KeyPool.prefs(this).getBoolean(prefKey, true));
        s.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean on) {
                KeyPool.prefs(MainActivity.this).edit().putBoolean(prefKey, on).apply();
            }
        });
        return s;
    }

    /** One permission row: label, a ✓/✕ status and an "enable" button. Returns the status view. */
    private TextView permRow(LinearLayout parent, String label, final Runnable action) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView st = Ui.text(this, "•", 16, Ui.TEXT2, true);
        st.setGravity(Gravity.CENTER);
        row.addView(st, new LinearLayout.LayoutParams(dp(26), WRAP));
        row.addView(Ui.text(this, label, 14, Ui.TEXT, false), new LinearLayout.LayoutParams(0, WRAP, 1f));
        TextView btn = Ui.pill(this, "הגדר", Ui.TEXT, Ui.SURFACE2, 0);
        btn.setPadding(dp(14), dp(6), dp(14), dp(6));
        btn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try { action.run(); }
                catch (Exception e) { Toast.makeText(MainActivity.this, "לא ניתן לפתוח: " + e.getMessage(), Toast.LENGTH_LONG).show(); }
            }
        });
        row.addView(btn);
        parent.addView(row, Ui.lp(this, MATCH, WRAP, 0, 8, 0, 0));
        return st;
    }

    private void setPerm(TextView t, boolean ok) {
        t.setText(ok ? "✓" : "✕");
        t.setTextColor(ok ? Ui.GREEN : Ui.RED);
    }

    private void refreshSettings() {
        setPerm(permAcc, AgentAccessibilityService.instance != null);
        setPerm(permOvl, Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this));
        boolean bat = true;
        try {
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            bat = pm.isIgnoringBatteryOptimizations(getPackageName());
        } catch (Throwable ignored) { }
        setPerm(permBat, bat);
        updateKeysCount();
    }

    private void updateKeysCount() {
        int n = 0;
        for (EditText e : keyFields) if (e != null && e.getText().toString().trim().length() > 0) n++;
        keysCount.setText(n + " מתוך " + KeyPool.COUNT + " מפתחות מוגדרים");
    }

    private void saveAll() {
        android.content.SharedPreferences.Editor ed = KeyPool.prefs(this).edit();
        for (int i = 0; i < KeyPool.COUNT; i++) {
            if (keyFields[i] != null) ed.putString("key" + i, keyFields[i].getText().toString());
        }
        if (modelField != null) ed.putString("model", modelField.getText().toString());
        ed.apply();
    }

    // ------------------------------------------------------------------ helpers

    private String fmtTime(long t) {
        return new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(t));
    }

    private static String fmtDur(long sec) {
        if (sec < 60) return sec + " שנ׳";
        return (sec / 60) + ":" + (sec % 60 < 10 ? "0" : "") + (sec % 60) + " דק׳";
    }

    private int dp(float v) { return Ui.dp(this, v); }
}