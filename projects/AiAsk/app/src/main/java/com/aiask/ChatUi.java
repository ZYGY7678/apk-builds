package com.aiask;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** ממשק צ'אט מודרני משותף לאפליקציה ולחלון הקופץ */
public class ChatUi {
    public static final int A_KEY = 1, A_CLEAR = 2, A_REFRESH = 3, A_CLOSE = 4, A_ACCESS = 5;

    public interface Listener {
        void onSend(String text);
        void onAction(int id);
    }

    public static final int BG = 0xFF0F172A, SURF = 0xFF1E293B, SURF2 = 0xFF334155,
            TXT = 0xFFE2E8F0, MUTED = 0xFF94A3B8, A1 = 0xFF6366F1, A2 = 0xFF8B5CF6,
            ERR = 0xFFFCA5A5, ERRBG = 0xFF3F1D2B;

    private static final String[] CHIP_LABELS = {"סכם", "מה העיקר?", "תרגם לעברית", "הסבר בפשטות"};
    private static final String[] CHIP_PROMPTS = {
            "סכם לי את הדף בקצרה, בנקודות.",
            "מה הדבר הכי חשוב בדף הזה? תשובה של 2-3 משפטים.",
            "תרגם לעברית את עיקרי הדף.",
            "הסבר לי את תוכן הדף בצורה פשוטה."};

    private Context c;
    private boolean overlay;
    private Listener l;
    private float d;
    public LinearLayout root;
    private TextView info, banner, empty, sendBtn;
    private EditText input;
    private ScrollView scroll;
    private LinearLayout msgs;
    private boolean busy;
    private Pending pending;
    private int gen;
    private ValueAnimator revealAnim;
    private Runnable down;

    private class Pending {
        View v;
        ObjectAnimator[] a = new ObjectAnimator[3];
        void stop() { for (ObjectAnimator x : a) if (x != null) x.cancel(); }
    }

    private class KeyLinear extends LinearLayout {
        KeyLinear(Context ctx) { super(ctx); }
        @Override public boolean dispatchKeyEvent(KeyEvent e) {
            if (overlay && e.getKeyCode() == KeyEvent.KEYCODE_BACK) {
                if (e.getAction() == KeyEvent.ACTION_UP) l.onAction(A_CLOSE);
                return true;
            }
            return super.dispatchKeyEvent(e);
        }
    }

    // ---------- עזרים ----------
    private int dp(int v) { return (int) (v * d + 0.5f); }

    private GradientDrawable rr(int color, float r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(r);
        return g;
    }

    private GradientDrawable grad(float r) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{A1, A2});
        g.setCornerRadius(r);
        return g;
    }

    private StateListDrawable chipBg(int normal, int pressed, float r) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed}, rr(pressed, r));
        GradientDrawable f = rr(normal, r);
        f.setStroke(dp(2), A2);
        s.addState(new int[]{android.R.attr.state_focused}, f);
        s.addState(new int[]{}, rr(normal, r));
        return s;
    }

    private void pressAnim(final View v) {
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View view, MotionEvent e) {
                int a = e.getAction();
                if (a == MotionEvent.ACTION_DOWN) {
                    v.animate().scaleX(0.92f).scaleY(0.92f).setDuration(80).start();
                } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                    v.animate().scaleX(1f).scaleY(1f).setDuration(220)
                            .setInterpolator(new OvershootInterpolator()).start();
                }
                return false;
            }
        });
    }

    private TextView chip(String text, boolean header, View.OnClickListener cl) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(13);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(14), dp(7), dp(14), dp(7));
        t.setFocusable(true);
        t.setClickable(true);
        if (header) {
            t.setTextColor(Color.WHITE);
            t.setBackgroundDrawable(chipBg(0x33FFFFFF, 0x66FFFFFF, dp(16)));
        } else {
            t.setTextColor(TXT);
            t.setBackgroundDrawable(chipBg(SURF, SURF2, dp(16)));
        }
        pressAnim(t);
        t.setOnClickListener(cl);
        return t;
    }

    private TextView hdrChip(String text, final int action) {
        return chip(text, true, new View.OnClickListener() {
            @Override public void onClick(View v) { l.onAction(action); }
        });
    }

    // ---------- בנייה ----------
    public ChatUi(Context ctx, boolean overlayMode, Listener listener) {
        c = ctx;
        overlay = overlayMode;
        l = listener;
        d = c.getResources().getDisplayMetrics().density;

        root = new KeyLinear(c);
        root.setOrientation(LinearLayout.VERTICAL);
        if (Build.VERSION.SDK_INT >= 17) root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        GradientDrawable rbg = rr(BG, overlay ? dp(20) : 0);
        if (overlay) rbg.setStroke(dp(1), SURF2);
        root.setBackgroundDrawable(rbg);

        // כותרת
        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(16), dp(12), dp(10), dp(12));
        GradientDrawable hg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{A1, A2});
        if (overlay) {
            float r = dp(20);
            hg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        }
        head.setBackgroundDrawable(hg);

        LinearLayout titles = new LinearLayout(c);
        titles.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(c);
        title.setText("שאל את הבינה");
        title.setTextColor(Color.WHITE);
        title.setTextSize(18);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        TextView sub = new TextView(c);
        sub.setText(overlay ? "עונה לפי הדף שאתה צופה בו" : "Gemini Flash-Lite");
        sub.setTextColor(0xBFFFFFFF);
        sub.setTextSize(11);
        titles.addView(title);
        titles.addView(sub);
        head.addView(titles, new LinearLayout.LayoutParams(0, -2, 1f));

        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(-2, -2);
        hl.setMargins(dp(4), 0, dp(4), 0);
        if (overlay) {
            head.addView(hdrChip("נקה", A_CLEAR), hl);
            TextView x = hdrChip("×", A_CLOSE);
            x.setTextSize(18);
            head.addView(x, hl);
        } else {
            head.addView(hdrChip("מפתח", A_KEY), hl);
            head.addView(hdrChip("נקה", A_CLEAR), hl);
            head.addView(hdrChip("עדכן", A_REFRESH), hl);
        }
        root.addView(head, new LinearLayout.LayoutParams(-1, -2));

        // באנר נגישות (באפליקציה בלבד)
        if (!overlay) {
            banner = new TextView(c);
            banner.setText("שירות הנגישות כבוי. לחץ כאן כדי להפעיל");
            banner.setTextColor(ERR);
            banner.setTextSize(13);
            banner.setBackgroundDrawable(rr(ERRBG, dp(12)));
            banner.setPadding(dp(12), dp(9), dp(12), dp(9));
            banner.setFocusable(true);
            banner.setClickable(true);
            banner.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { l.onAction(A_ACCESS); }
            });
            LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, -2);
            bl.setMargins(dp(10), dp(10), dp(10), 0);
            root.addView(banner, bl);
        }

        // שורת מידע
        info = new TextView(c);
        info.setTextColor(MUTED);
        info.setTextSize(12);
        info.setBackgroundDrawable(rr(SURF, dp(12)));
        info.setPadding(dp(12), dp(6), dp(12), dp(6));
        LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(-1, -2);
        il.setMargins(dp(10), dp(10), dp(10), 0);
        root.addView(info, il);

        // אזור הצ'אט
        FrameLayout frame = new FrameLayout(c);
        scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        msgs = new LinearLayout(c);
        msgs.setOrientation(LinearLayout.VERTICAL);
        msgs.setPadding(dp(8), dp(8), dp(8), dp(8));
        scroll.addView(msgs);
        frame.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        empty = new TextView(c);
        empty.setText(overlay ? "לחץ על \"סכם\" או שאל שאלה על הדף"
                : "שתף אליי דף מכרום,\nאו שאל כאן שאלה");
        empty.setTextColor(MUTED);
        empty.setTextSize(15);
        empty.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams el = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER);
        frame.addView(empty, el);
        root.addView(frame, new LinearLayout.LayoutParams(-1, 0, 1f));

        down = new Runnable() {
            @Override public void run() {
                scroll.scrollTo(0, Math.max(0, msgs.getHeight() - scroll.getHeight()));
            }
        };

        // צ'יפים מהירים
        HorizontalScrollView hs = new HorizontalScrollView(c);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = new LinearLayout(c);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setPadding(dp(8), dp(2), dp(8), dp(2));
        for (int i = 0; i < CHIP_LABELS.length; i++) {
            final String prompt = CHIP_PROMPTS[i];
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-2, -2);
            cl.setMargins(dp(3), 0, dp(3), 0);
            chips.addView(chip(CHIP_LABELS[i], false, new View.OnClickListener() {
                @Override public void onClick(View v) { submit(prompt); }
            }), cl);
        }
        hs.addView(chips);
        root.addView(hs, new LinearLayout.LayoutParams(-1, -2));

        // שורת קלט
        LinearLayout bar = new LinearLayout(c);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundDrawable(rr(SURF, dp(28)));
        bar.setPadding(dp(14), dp(4), dp(6), dp(4));
        input = new EditText(c);
        input.setHint("שאל על הדף...");
        input.setHintTextColor(MUTED);
        input.setTextColor(TXT);
        input.setTextSize(15);
        input.setSingleLine(true);
        input.setBackgroundDrawable(null);
        input.setImeOptions(EditorInfo.IME_ACTION_SEND);
        input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int a, KeyEvent e) {
                if (a == EditorInfo.IME_ACTION_SEND || (e != null && e.getKeyCode() == KeyEvent.KEYCODE_ENTER
                        && e.getAction() == KeyEvent.ACTION_DOWN)) { submitInput(); return true; }
                return false;
            }
        });
        bar.addView(input, new LinearLayout.LayoutParams(0, -2, 1f));
        sendBtn = new TextView(c);
        sendBtn.setText("↑");
        sendBtn.setTextColor(Color.WHITE);
        sendBtn.setTextSize(22);
        sendBtn.setTypeface(null, android.graphics.Typeface.BOLD);
        sendBtn.setGravity(Gravity.CENTER);
        sendBtn.setFocusable(true);
        sendBtn.setClickable(true);
        GradientDrawable sg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{A1, A2});
        sg.setShape(GradientDrawable.OVAL);
        sendBtn.setBackgroundDrawable(sg);
        pressAnim(sendBtn);
        sendBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { submitInput(); }
        });
        bar.addView(sendBtn, new LinearLayout.LayoutParams(dp(42), dp(42)));
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(-1, -2);
        barLp.setMargins(dp(10), dp(6), dp(10), dp(10));
        root.addView(bar, barLp);
    }

    // ---------- API ----------
    public int gen() { return gen; }
    public void setInfo(String s) { info.setText(s); }
    public void setBanner(boolean v) { if (banner != null) banner.setVisibility(v ? View.VISIBLE : View.GONE); }

    private void scrollDown() { scroll.post(down); }

    private void setSendEnabled(boolean b) {
        sendBtn.setEnabled(b);
        sendBtn.setAlpha(b ? 1f : 0.4f);
    }

    private void submitInput() {
        String t = input.getText().toString().trim();
        if (t.length() == 0) return;
        input.setText("");
        submit(t);
    }

    public void submit(String t) {
        if (busy) return;
        busy = true;
        setSendEnabled(false);
        addUser(t);
        pending = newPending();
        l.onSend(t);
    }

    public void finish(String text, boolean error) {
        Pending p = pending;
        if (p == null) return;
        pending = null;
        busy = false;
        setSendEnabled(true);
        p.stop();
        msgs.removeView(p.v);
        final TextView tv = bubble(error ? ERR : TXT, error ? ERRBG : SURF, false);
        addBubble(tv, false);
        if (error) {
            tv.setText(text);
        } else {
            reveal(tv, text);
            final String full = text;
            tv.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    try {
                        ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
                        cm.setPrimaryClip(ClipData.newPlainText("ai", full));
                        Toast.makeText(c, "הועתק", Toast.LENGTH_SHORT).show();
                    } catch (Exception e) { }
                    return true;
                }
            });
        }
    }

    public void clear() {
        gen++;
        if (pending != null) { pending.stop(); pending = null; }
        if (revealAnim != null) { revealAnim.cancel(); revealAnim = null; }
        busy = false;
        setSendEnabled(true);
        msgs.removeAllViews();
        empty.animate().cancel();
        empty.setVisibility(View.VISIBLE);
        empty.setAlpha(0f);
        empty.animate().alpha(1f).setDuration(300).start();
    }

    // ---------- בועות ----------
    private TextView bubble(int txt, int bg, boolean user) {
        TextView t = new TextView(c);
        t.setTextSize(15);
        t.setTextColor(txt);
        t.setLineSpacing(0, 1.2f);
        t.setPadding(dp(14), dp(10), dp(14), dp(10));
        t.setMaxWidth((int) (c.getResources().getDisplayMetrics().widthPixels * (overlay ? 0.74f : 0.84f)));
        t.setBackgroundDrawable(user ? grad(dp(18)) : rr(bg, dp(18)));
        return t;
    }

    private void addUser(String text) {
        TextView t = bubble(Color.WHITE, 0, true);
        t.setText(text);
        addBubble(t, true);
    }

    private void addBubble(View v, boolean user) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.gravity = user ? Gravity.START : Gravity.END;
        lp.setMargins(dp(4), dp(4), dp(4), dp(4));
        v.setAlpha(0f);
        v.setTranslationY(dp(14));
        msgs.addView(v, lp);
        v.animate().alpha(1f).translationY(0f).setDuration(240)
                .setInterpolator(new DecelerateInterpolator()).start();
        if (empty.getVisibility() == View.VISIBLE) {
            empty.animate().alpha(0f).setDuration(200).withEndAction(new Runnable() {
                @Override public void run() {
                    if (msgs.getChildCount() > 0) empty.setVisibility(View.GONE);
                }
            }).start();
        }
        scrollDown();
    }

    private Pending newPending() {
        Pending p = new Pending();
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setBackgroundDrawable(rr(SURF, dp(18)));
        row.setPadding(dp(14), dp(14), dp(14), dp(14));
        for (int i = 0; i < 3; i++) {
            View dot = new View(c);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(MUTED);
            dot.setBackgroundDrawable(g);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(8), dp(8));
            lp.setMargins(dp(3), 0, dp(3), 0);
            row.addView(dot, lp);
            ObjectAnimator a = ObjectAnimator.ofFloat(dot, "alpha", 0.25f, 1f);
            a.setDuration(500);
            a.setRepeatCount(ValueAnimator.INFINITE);
            a.setRepeatMode(ValueAnimator.REVERSE);
            a.setStartDelay(i * 170);
            a.start();
            p.a[i] = a;
        }
        p.v = row;
        addBubble(row, false);
        return p;
    }

    private void reveal(final TextView tv, final String full) {
        int n = full.length();
        if (revealAnim != null) revealAnim.cancel();
        ValueAnimator va = ValueAnimator.ofInt(0, n);
        va.setDuration(Math.min(1500, Math.max(250, n * 7)));
        va.setInterpolator(new LinearInterpolator());
        va.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator a) {
                int k = (Integer) a.getAnimatedValue();
                tv.setText(full.substring(0, Math.min(k, full.length())));
                scrollDown();
            }
        });
        va.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator a) {
                tv.setText(full);
                scrollDown();
            }
        });
        revealAnim = va;
        va.start();
    }
}