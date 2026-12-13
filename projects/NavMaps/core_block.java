    public static final class Pal {
        public boolean dark;
        public int bg, card, text, sub, hint, accent, accent2, stroke, press, chip, good, bad, nav, navSub, navBlue;
    }

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static Pal pal(Context c) {
        int mode = Prefs.i(c, Prefs.UI_THEME, 0);
        boolean dark;
        if (mode == 1) dark = true;
        else if (mode == 2) {
            int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
            dark = h >= 19 || h < 6;
        } else dark = false;
        Pal p = new Pal();
        p.dark = dark;
        p.good = 0xFF22C55E; p.bad = 0xFFFF4D5E; p.nav = 0xFF0F1A2E; p.navSub = 0xFF1B2A44; p.navBlue = 0xFF7CCBFF;
        if (dark) {
            p.bg = 0xFF0A1220; p.card = 0xFF121C2E; p.text = 0xFFF2F6FF; p.sub = 0xFF9AAAC2;
            p.hint = 0xFF76879F; p.accent = 0xFF4DA6FF; p.accent2 = 0xFF9B7BFF; p.stroke = 0xFF223149;
            p.press = 0xFF1B2A41; p.chip = 0xFF1A2A44;
        } else {
            p.bg = 0xFFF3F6FC; p.card = 0xFFFFFFFF; p.text = 0xFF0E1A2B; p.sub = 0xFF5F7089;
            p.hint = 0xFF8B9AB0; p.accent = 0xFF2F80FF; p.accent2 = 0xFF7C5CFF; p.stroke = 0xFFE1E8F3;
            p.press = 0xFFE6EEFB; p.chip = 0xFFEAF1FF;
        }
        return p;
    }

    public static int alpha(int color, int a) { return (color & 0x00FFFFFF) | (a << 24); }

    /** ערבוב צבעים (t=0 → a, t=1 → b). */
    public static int mix(int a, int b, float t) {
        int aa = (a >>> 24) & 255, ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int ba = (b >>> 24) & 255, br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        int oa = (int) (aa + (ba - aa) * t), or = (int) (ar + (br - ar) * t);
        int og = (int) (ag + (bg - ag) * t), ob = (int) (ab + (bb - ab) * t);
        return (oa << 24) | (or << 16) | (og << 8) | ob;
    }

    public static GradientDrawable round(Context c, int fill, float radiusDp, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(c, radiusDp));
        if (stroke != 0) g.setStroke(Math.max(1, dp(c, 1)), stroke);
        return g;
    }

    /** מילוי בגרדיאנט (אופקי או אנכי) עם פינות מעוגלות. */
    public static GradientDrawable grad(Context c, int from, int to, float radiusDp, boolean horizontal) {
        GradientDrawable g = new GradientDrawable(
                horizontal ? GradientDrawable.Orientation.LEFT_RIGHT : GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{from, to});
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    public static GradientDrawable gradCorners(Context c, int from, int to, boolean horizontal,
                                               float tl, float tr, float br, float bl) {
        GradientDrawable g = new GradientDrawable(
                horizontal ? GradientDrawable.Orientation.LEFT_RIGHT : GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{from, to});
        float a = dp(c, tl), b = dp(c, tr), d = dp(c, br), e = dp(c, bl);
        g.setCornerRadii(new float[]{a, a, b, b, d, d, e, e});
        return g;
    }

    /** LayerDrawable בלי padding (אחרת setBackground מאפס את ה-padding של הכפתור). */
    private static final class NoPadLayer extends LayerDrawable {
        NoPadLayer(Drawable[] d) { super(d); }
        @Override public boolean getPadding(Rect r) { return false; }
    }

    private static GradientDrawable shape(boolean oval, int fill, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(oval ? GradientDrawable.OVAL : GradientDrawable.RECTANGLE);
        g.setColor(fill);
        if (!oval) g.setCornerRadius(radiusPx);
        return g;
    }

    /** כרטיס "צף" עם צל רך (מדמה elevation גם באנדרואיד 4.4). */
    private static Drawable floatLayer(Context c, int fill, float radiusDp, boolean oval, int stroke, int ring) {
        float r = dp(c, radiusDp);
        GradientDrawable s2 = shape(oval, 0x0C000000, r);
        GradientDrawable s1 = shape(oval, 0x16000000, r);
        GradientDrawable card = shape(oval, fill, r);
        if (stroke != 0) card.setStroke(Math.max(1, dp(c, 1)), stroke);
        if (ring != 0) card.setStroke(Math.max(2, dp(c, 2)), ring);
        LayerDrawable ld = new NoPadLayer(new Drawable[]{s2, s1, card});
        int b = dp(c, 3), half = b / 2;
        if (oval) {
            ld.setLayerInset(0, half, dp(c, 2), b - half, 0);
            ld.setLayerInset(1, half, dp(c, 1), b - half, 0);
            ld.setLayerInset(2, half, 0, b - half, b);
        } else {
            ld.setLayerInset(0, 0, dp(c, 2), 0, 0);
            ld.setLayerInset(1, 0, dp(c, 1), 0, 0);
            ld.setLayerInset(2, 0, 0, 0, b);
        }
        return ld;
    }

    /** רקע צף עם מצבי לחיצה וממוקד (טבעת בצבע הדגש למקשים). */
    public static StateListDrawable floating(Context c, Pal p, float radiusDp, boolean oval) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed}, floatLayer(c, p.press, radiusDp, oval, p.stroke, 0));
        s.addState(new int[]{android.R.attr.state_focused}, floatLayer(c, p.card, radiusDp, oval, 0, p.accent));
        s.addState(new int[]{}, floatLayer(c, alpha(p.card, 0xF6), radiusDp, oval, p.stroke, 0));
        return s;
    }

    /** רקע רגיל עם מצב לחיצה וממוקד. */
    public static StateListDrawable stateBg(Context c, int fill, int pressed, float radiusDp, int stroke) {
        StateListDrawable s = new StateListDrawable();
        GradientDrawable p = round(c, pressed, radiusDp, stroke);
        s.addState(new int[]{android.R.attr.state_pressed}, p);
        s.addState(new int[]{android.R.attr.state_focused}, p);
        s.addState(new int[]{}, round(c, fill, radiusDp, stroke));
        return s;
    }

    /** שורה ברשימה: שקופה, מודגשת בלחיצה, ועם טבעת צבעונית כשממוקדת במקשים. */
    public static StateListDrawable rowBg(Context c, Pal p, float radiusDp) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed}, round(c, p.press, radiusDp, 0));
        GradientDrawable f = round(c, alpha(p.accent, 0x22), radiusDp, 0);
        f.setStroke(Math.max(2, dp(c, 2)), p.accent);
        s.addState(new int[]{android.R.attr.state_focused}, f);
        s.addState(new int[]{}, round(c, 0, radiusDp, 0));
        return s;
    }

    /** כפתור ראשי בגרדיאנט עם מצבי לחיצה/מיקוד. */
    public static StateListDrawable primaryBg(Context c, Pal p, float radiusDp) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed},
                grad(c, mix(p.accent, 0xFF000000, 0.22f), mix(p.accent2, 0xFF000000, 0.22f), radiusDp, true));
        GradientDrawable f = grad(c, p.accent, p.accent2, radiusDp, true);
        f.setStroke(Math.max(2, dp(c, 2)), 0xFFFFFFFF);
        s.addState(new int[]{android.R.attr.state_focused}, f);
        s.addState(new int[]{}, grad(c, p.accent, p.accent2, radiusDp, true));
        return s;
    }

    /** רקע עם פינות שונות (למשל רק למעלה או רק למטה). */
    public static GradientDrawable corners(Context c, int fill, float tl, float tr, float br, float bl, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        float a = dp(c, tl), b = dp(c, tr), d = dp(c, br), e = dp(c, bl);
        g.setCornerRadii(new float[]{a, a, b, b, d, d, e, e});
        if (stroke != 0) g.setStroke(Math.max(1, dp(c, 1)), stroke);
        return g;
    }

    /** כדור כתום מדורג עם זוהר (כפתור התפריט הראשי). */
    public static Drawable orb(Context c) {
        GradientDrawable glow2 = shape(true, 0x22FF7A00, 0);
        GradientDrawable glow1 = shape(true, 0x33FF7A00, 0);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFFFFB347, 0xFFFF6A00});
        g.setShape(GradientDrawable.OVAL);
        g.setStroke(Math.max(2, dp(c, 3)), 0xFFFFFFFF);
        LayerDrawable ld = new NoPadLayer(new Drawable[]{glow2, glow1, g});
        ld.setLayerInset(0, 0, 0, 0, 0);
        ld.setLayerInset(1, dp(c, 2), dp(c, 2), dp(c, 2), dp(c, 2));
        ld.setLayerInset(2, dp(c, 3), dp(c, 3), dp(c, 3), dp(c, 3));
        return ld;
    }

    // ===================== אנימציות =====================

    /** כפתור שמתכווץ קצת בלחיצה וקופץ חזרה (לא צורך את האירוע, אז הלחיצה עובדת כרגיל). */
    public static void press(View v) {
        v.setOnTouchListener(new View.OnTouchListener() {
            public boolean onTouch(View view, MotionEvent e) {
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) {
                    view.animate().scaleX(0.9f).scaleY(0.9f).setStartDelay(0).setDuration(90)
                            .setInterpolator(new DecelerateInterpolator()).start();
                } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                    view.animate().scaleX(1f).scaleY(1f).setStartDelay(0).setDuration(260)
                            .setInterpolator(new OvershootInterpolator(2.6f)).start();
                }
                return false;
            }
        });
    }

    /** כניסה בקפיצה (קנה מידה + שקיפות). */
    public static void popIn(View v, long delay) {
        v.animate().cancel();
        v.setAlpha(0f);
        v.setScaleX(0.5f);
        v.setScaleY(0.5f);
        v.animate().alpha(1f).scaleX(1f).scaleY(1f).setStartDelay(delay).setDuration(420)
                .setInterpolator(new OvershootInterpolator(1.8f)).start();
    }

    /** "פופ" קצר לרכיב שהתעדכן (למשל חץ הפנייה). */
    public static void pop(View v) {
        v.animate().cancel();
        v.setAlpha(1f);
        v.setScaleX(0.6f);
        v.setScaleY(0.6f);
        v.animate().scaleX(1f).scaleY(1f).setStartDelay(0).setDuration(340)
                .setInterpolator(new OvershootInterpolator(2.6f)).start();
    }

    /** החלקה פנימה מכיוון נתון (px) עם דהייה. */
    public static void slideIn(View v, float fromX, float fromY, long delay) {
        v.animate().cancel();
        v.setAlpha(0f);
        v.setTranslationX(fromX);
        v.setTranslationY(fromY);
        v.animate().alpha(1f).translationX(0f).translationY(0f).setStartDelay(delay).setDuration(380)
                .setInterpolator(new DecelerateInterpolator(1.8f)).start();
    }

    /** כניסה עדינה של רכיב שהוחלף (מעט מלמטה). */
    public static void bump(View v) {
        slideIn(v, 0f, dp(v.getContext(), 14), 0);
    }

    /** כניסה מדורגת של כל הילדים של קונטיינר (אחד אחרי השני). */
    public static void cascade(ViewGroup g, float dy, long stepMs) {
        int n = g.getChildCount();
        for (int i = 0; i < n; i++) {
            View ch = g.getChildAt(i);
            ch.animate().cancel();
            ch.setAlpha(0f);
            ch.setTranslationY(dy);
            ch.animate().alpha(1f).translationY(0f).setStartDelay(Math.min(i, 12) * stepMs).setDuration(320)
                    .setInterpolator(new DecelerateInterpolator(1.6f)).start();
        }
    }

    /** פעימה מתמשכת (קנה מידה). חובה לעצור עם cancel() כשלא צריך. */
    public static ObjectAnimator pulse(View v, float to, long durMs) {
        PropertyValuesHolder sx = PropertyValuesHolder.ofFloat("scaleX", 1f, to);
        PropertyValuesHolder sy = PropertyValuesHolder.ofFloat("scaleY", 1f, to);
        ObjectAnimator a = ObjectAnimator.ofPropertyValuesHolder(v, sx, sy);
        a.setDuration(durMs);
        a.setRepeatMode(ValueAnimator.REVERSE);
        a.setRepeatCount(ValueAnimator.INFINITE);
        a.setInterpolator(new AccelerateDecelerateInterpolator());
        a.start();
        return a;
    }

    /** מבטל פעימה ומחזיר את הרכיב לגודל רגיל. */
    public static void stopPulse(ObjectAnimator a, View v) {
        if (a != null) a.cancel();
        if (v != null) { v.setScaleX(1f); v.setScaleY(1f); }
    }

    // ===================== הודעה קצרה (במקום Toast) =====================
    private static View lastSnack;

    public static void snack(final Activity a, Pal p, String msg, boolean top, int marginDp) {
        ViewGroup content = (ViewGroup) a.findViewById(android.R.id.content);
        if (content == null || a.isFinishing()) {
            android.widget.Toast.makeText(a, msg, android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        if (lastSnack != null && lastSnack.getParent() instanceof ViewGroup) {
            ((ViewGroup) lastSnack.getParent()).removeView(lastSnack);
        }
        final TextView t = new TextView(a);
        t.setText(msg);
        t.setTextColor(0xFFFFFFFF);
        t.setTextSize(15);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setMaxWidth(a.getResources().getDisplayMetrics().widthPixels - dp(a, 36));
        t.setPadding(dp(a, 18), dp(a, 11), dp(a, 18), dp(a, 11));
        t.setBackground(floatLayer(a, 0xF0121C2E, 22, false, 0x33FFFFFF, 0));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2,
                (top ? Gravity.TOP : Gravity.BOTTOM) | Gravity.CENTER_HORIZONTAL);
        if (top) lp.topMargin = dp(a, marginDp); else lp.bottomMargin = dp(a, marginDp);
        content.addView(t, lp);
        lastSnack = t;
        final float off = dp(a, top ? -22 : 22);
        t.setAlpha(0f);
        t.setTranslationY(off);
        t.animate().alpha(1f).translationY(0f).setStartDelay(0).setDuration(260)
                .setInterpolator(new OvershootInterpolator(1.3f)).start();
        long stay = Math.min(6000, 2300 + 35L * Math.max(0, msg.length() - 30));
        t.postDelayed(new Runnable() {
            public void run() {
                t.animate().alpha(0f).translationY(off).setStartDelay(0).setDuration(220)
                        .setInterpolator(new DecelerateInterpolator())
                        .withEndAction(new Runnable() {
                            public void run() {
                                if (t.getParent() instanceof ViewGroup) ((ViewGroup) t.getParent()).removeView(t);
                                if (lastSnack == t) lastSnack = null;
                            }
                        }).start();
            }
        }, stay);
    }

    /** שדה הקלדה בעיצוב חדש (פינות מעוגלות, טבעת בפוקוס). */
    public static void styleInput(EditText e, Pal p) {
        Context c = e.getContext();
        e.setTextColor(p.text);
        e.setHintTextColor(p.hint);
        e.setTextSize(17);
        int fill = p.dark ? 0xFF0C1523 : 0xFFF1F5FB;
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused}, round(c, fill, 14, p.accent));
        s.addState(new int[]{}, round(c, fill, 14, p.stroke));
        e.setBackground(s);
        e.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12));
    }