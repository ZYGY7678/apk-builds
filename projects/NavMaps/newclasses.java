    /** מתג מונפש (במקום Switch הישן). */
    public static class Toggle extends View {
        private boolean on;
        private float t;
        private final Pal pal;
        private ValueAnimator anim;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        public Toggle(Context c, Pal pal, boolean on) {
            super(c);
            this.pal = pal; this.on = on; this.t = on ? 1f : 0f;
            setFocusable(false); setClickable(false);
        }

        public void setChecked(boolean v, boolean animate) {
            if (v == on && !animate) return;
            on = v;
            if (anim != null) anim.cancel();
            if (!animate) { t = v ? 1f : 0f; invalidate(); return; }
            anim = ValueAnimator.ofFloat(t, v ? 1f : 0f);
            anim.setDuration(220);
            anim.setInterpolator(new DecelerateInterpolator());
            anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                public void onAnimationUpdate(ValueAnimator a) { t = (Float) a.getAnimatedValue(); invalidate(); }
            });
            anim.start();
        }

        @Override
        protected void onMeasure(int w, int h) { setMeasuredDimension(Ui.dp(getContext(), 50), Ui.dp(getContext(), 30)); }

        @Override
        protected void onDraw(Canvas cv) {
            float w = getWidth(), h = getHeight();
            p.setStyle(Paint.Style.FILL);
            p.setColor(Ui.mix(pal.dark ? 0xFF33445C : 0xFFCBD5E3, pal.accent, t));
            cv.drawRoundRect(new RectF(0, h * 0.1f, w, h * 0.9f), h, h, p);
            float r = h * 0.36f;
            float x = h * 0.5f + (w - h) * t;
            p.setColor(0x33000000);
            cv.drawCircle(x, h * 0.5f + h * 0.04f, r, p);
            p.setColor(0xFFFFFFFF);
            cv.drawCircle(x, h * 0.5f, r, p);
        }
    }

    /** פס התקדמות עם גרדיאנט (ממלא מימין בכיוון RTL). */
    public static class Progress extends View {
        private float f, shown;
        private final Pal pal;
        private ValueAnimator anim;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        public Progress(Context c, Pal pal) { super(c); this.pal = pal; }

        public void setProgress(float v, boolean animate) {
            f = Math.max(0f, Math.min(1f, v));
            if (anim != null) anim.cancel();
            if (!animate) { shown = f; invalidate(); return; }
            anim = ValueAnimator.ofFloat(shown, f);
            anim.setDuration(700);
            anim.setInterpolator(new DecelerateInterpolator());
            anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                public void onAnimationUpdate(ValueAnimator a) { shown = (Float) a.getAnimatedValue(); invalidate(); }
            });
            anim.start();
        }

        @Override
        protected void onDraw(Canvas cv) {
            float w = getWidth(), h = getHeight();
            boolean rtl = getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
            p.setShader(null);
            p.setColor(pal.stroke);
            cv.drawRoundRect(new RectF(0, 0, w, h), h, h, p);
            float fw = Math.max(h, w * shown);
            if (shown <= 0f) return;
            float l = rtl ? w - fw : 0, r = rtl ? w : fw;
            p.setShader(new LinearGradient(l, 0, r, 0, pal.accent, pal.accent2, Shader.TileMode.CLAMP));
            cv.drawRoundRect(new RectF(l, 0, r, h), h, h, p);
            p.setShader(null);
        }
    }

    /** לוגו האפליקציה (לפתיחה). */
    public static class Logo extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        public Logo(Context c) { super(c); }

        @Override
        protected void onDraw(Canvas cv) {
            float m = Math.min(getWidth(), getHeight());
            float cx = getWidth() / 2f, cy = getHeight() / 2f;
            p.setStyle(Paint.Style.FILL);
            p.setShader(new RadialGradient(cx, cy, m * 0.5f, 0x55FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
            cv.drawCircle(cx, cy, m * 0.5f, p);
            p.setShader(null);
            p.setColor(0xFFFFFFFF);
            cv.drawRoundRect(new RectF(cx - m * 0.34f, cy - m * 0.34f, cx + m * 0.34f, cy + m * 0.34f), m * 0.2f, m * 0.2f, p);
            Path a = new Path();
            a.moveTo(cx, cy - m * 0.22f);
            a.lineTo(cx + m * 0.17f, cy + m * 0.2f);
            a.lineTo(cx, cy + m * 0.1f);
            a.lineTo(cx - m * 0.17f, cy + m * 0.2f);
            a.close();
            p.setShader(new LinearGradient(cx, cy - m * 0.22f, cx, cy + m * 0.2f, 0xFF2F80FF, 0xFF7C5CFF, Shader.TileMode.CLAMP));
            cv.drawPath(a, p);
            p.setShader(null);
        }
    }

    /** כותרת מסך בגרדיאנט עם כפתור חזרה ותגית. */
    public static final class Header {
        public LinearLayout view;
        public TextView title, chip;
        public Icon back;
    }

    public static Header header(final Activity a, Pal p, String titleText) {
        Header h = new Header();
        LinearLayout head = new LinearLayout(a);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setBackground(gradCorners(a, p.dark ? 0xFF1B3F7A : 0xFF2F80FF, p.dark ? 0xFF4A2F9A : 0xFF7C5CFF,
                true, 0, 0, 26, 26));
        head.setPadding(dp(a, 8), dp(a, 10), dp(a, 16), dp(a, 14));
        Icon back = new Icon(a, Icon.BACK, 0xFFFFFFFF);
        back.setFocusable(true);
        back.setBackground(stateBg(a, 0x26FFFFFF, 0x55FFFFFF, 22, 0));
        back.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { a.finish(); } });
        press(back);
        head.addView(back, new LinearLayout.LayoutParams(dp(a, 44), dp(a, 44)));
        TextView t = new TextView(a);
        t.setText(titleText);
        t.setTextSize(21);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(0xFFFFFFFF);
        t.setPadding(dp(a, 10), 0, dp(a, 8), 0);
        head.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView chip = new TextView(a);
        chip.setTextSize(13);
        chip.setTypeface(Typeface.DEFAULT_BOLD);
        chip.setTextColor(0xFFFFFFFF);
        chip.setBackground(round(a, 0x33FFFFFF, 14, 0));
        chip.setPadding(dp(a, 12), dp(a, 5), dp(a, 12), dp(a, 5));
        chip.setVisibility(View.GONE);
        head.addView(chip);
        h.view = head; h.title = t; h.chip = chip; h.back = back;
        return h;
    }

    private static final class MaxScroll extends ScrollView {
        private final int max;
        MaxScroll(Context c, int max) { super(c); this.max = max; }
        @Override
        protected void onMeasure(int w, int h) {
            super.onMeasure(w, MeasureSpec.makeMeasureSpec(max, MeasureSpec.AT_MOST));
        }
    }

    private static final class Radio extends View {
        private final boolean on;
        private final Pal pal;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Radio(Context c, Pal pal, boolean on) { super(c); this.pal = pal; this.on = on; }
        @Override
        protected void onMeasure(int w, int h) { setMeasuredDimension(Ui.dp(getContext(), 24), Ui.dp(getContext(), 24)); }
        @Override
        protected void onDraw(Canvas cv) {
            float cx = getWidth() / 2f, cy = getHeight() / 2f, r = getWidth() * 0.42f;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(2f, getWidth() * 0.09f));
            p.setColor(on ? pal.accent : pal.hint);
            cv.drawCircle(cx, cy, r, p);
            if (on) { p.setStyle(Paint.Style.FILL); cv.drawCircle(cx, cy, r * 0.5f, p); }
        }
    }

    /** חלונית תחתונה מודרנית (במקום AlertDialog): עולה מלמטה, שורות מדורגות, מקשי 1-9 לבחירה. */
    public static class Sheet extends Dialog {
        public static class Builder {
            final Activity act;
            final Pal pal;
            CharSequence title, message, posT, negT, neuT;
            String[] items;
            int checked = -1;
            boolean single, cancelable = true;
            DialogInterface.OnClickListener itemL, posL, negL, neuL;
            View view;

            public Builder(Activity a, Pal p) { act = a; pal = p; }
            public Builder setTitle(CharSequence t) { title = t; return this; }
            public Builder setMessage(CharSequence m) { message = m; return this; }
            public Builder setItems(String[] it, DialogInterface.OnClickListener l) { items = it; itemL = l; single = false; return this; }
            public Builder setSingleChoiceItems(String[] it, int c, DialogInterface.OnClickListener l) { items = it; checked = c; itemL = l; single = true; return this; }
            public Builder setView(View v) { view = v; return this; }
            public Builder setPositiveButton(CharSequence t, DialogInterface.OnClickListener l) { posT = t; posL = l; return this; }
            public Builder setNegativeButton(CharSequence t, DialogInterface.OnClickListener l) { negT = t; negL = l; return this; }
            public Builder setNeutralButton(CharSequence t, DialogInterface.OnClickListener l) { neuT = t; neuL = l; return this; }
            public Builder setCancelable(boolean c) { cancelable = c; return this; }
            public Sheet create() { return new Sheet(this); }
            public Sheet show() { Sheet s = create(); s.show(); return s; }
        }

        private final Builder b;
        private View posView, firstFocus;
        private LinearLayout list;

        private int d(float v) { return Ui.dp(getContext(), v); }

        private Sheet(Builder b) {
            super(b.act, android.R.style.Theme_Holo_Dialog_NoActionBar);
            this.b = b;
            requestWindowFeature(Window.FEATURE_NO_TITLE);
            setCancelable(b.cancelable);
            setCanceledOnTouchOutside(b.cancelable);
            build();
        }

        public void clickPositive() { if (posView != null) posView.performClick(); }

        private void choose(int i) {
            dismiss();
            if (b.itemL != null) b.itemL.onClick(this, i);
        }

        private TextView button(CharSequence text, boolean primary, final int which, final DialogInterface.OnClickListener l) {
            Context c = getContext();
            TextView t = new TextView(c);
            t.setText(text);
            t.setTextSize(15);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            t.setGravity(Gravity.CENTER);
            t.setFocusable(true);
            t.setClickable(true);
            t.setPadding(d(14), d(12), d(14), d(12));
            if (primary) {
                t.setTextColor(0xFFFFFFFF);
                t.setBackground(Ui.primaryBg(c, b.pal, 22));
            } else {
                t.setTextColor(b.pal.accent);
                t.setBackground(Ui.stateBg(c, b.pal.press, b.pal.stroke, 22, 0));
            }
            t.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    dismiss();
                    if (l != null) l.onClick(Sheet.this, which);
                }
            });
            Ui.press(t);
            return t;
        }

        private void build() {
            Context c = getContext();
            Pal pal = b.pal;
            LinearLayout card = new LinearLayout(c);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            card.setBackground(Ui.corners(c, pal.card, 28, 28, 0, 0, 0));
            card.setPadding(d(16), d(10), d(16), d(14));

            View grab = new View(c);
            grab.setBackground(Ui.round(c, pal.stroke, 3, 0));
            LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(d(40), d(4));
            gl.gravity = Gravity.CENTER_HORIZONTAL;
            gl.bottomMargin = d(10);
            card.addView(grab, gl);

            if (b.title != null) {
                TextView t = new TextView(c);
                t.setText(b.title);
                t.setTextSize(19);
                t.setTypeface(Typeface.DEFAULT_BOLD);
                t.setTextColor(pal.text);
                t.setPadding(d(4), d(2), d(4), d(8));
                card.addView(t, new LinearLayout.LayoutParams(-1, -2));
            }
            if (b.message != null) {
                TextView t = new TextView(c);
                t.setText(b.message);
                t.setTextSize(15);
                t.setTextColor(pal.sub);
                t.setPadding(d(4), 0, d(4), d(12));
                card.addView(t, new LinearLayout.LayoutParams(-1, -2));
            }
            if (b.view != null) {
                if (b.view.getParent() instanceof ViewGroup) ((ViewGroup) b.view.getParent()).removeView(b.view);
                card.addView(b.view, new LinearLayout.LayoutParams(-1, -2));
            }
            if (b.items != null) {
                int maxH = Math.max(d(180), (int) (c.getResources().getDisplayMetrics().heightPixels * 0.5f));
                MaxScroll sc = new MaxScroll(c, maxH);
                list = new LinearLayout(c);
                list.setOrientation(LinearLayout.VERTICAL);
                sc.addView(list, new ScrollView.LayoutParams(-1, -2));
                for (int i = 0; i < b.items.length; i++) {
                    final int idx = i;
                    LinearLayout r = new LinearLayout(c);
                    r.setOrientation(LinearLayout.HORIZONTAL);
                    r.setGravity(Gravity.CENTER_VERTICAL);
                    r.setPadding(d(10), d(12), d(12), d(12));
                    r.setFocusable(true);
                    r.setClickable(true);
                    r.setBackground(Ui.rowBg(c, pal, 14));
                    r.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { choose(idx); } });
                    if (!b.single && i < 9) {
                        TextView n = new TextView(c);
                        n.setText(String.valueOf(i + 1));
                        n.setTextSize(13);
                        n.setTypeface(Typeface.DEFAULT_BOLD);
                        n.setTextColor(pal.accent);
                        n.setGravity(Gravity.CENTER);
                        n.setBackground(Ui.round(c, pal.chip, 9, 0));
                        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(d(26), d(26));
                        nl.setMargins(0, 0, 0, 0);
                        nl.rightMargin = 0;
                        r.addView(n, nl);
                    }
                    TextView tv = new TextView(c);
                    tv.setText(b.items[i]);
                    tv.setTextSize(16);
                    tv.setTextColor(pal.text);
                    tv.setPadding(d(10), 0, d(10), 0);
                    r.addView(tv, new LinearLayout.LayoutParams(0, -2, 1f));
                    if (b.single) r.addView(new Radio(c, pal, i == b.checked));
                    if (firstFocus == null) firstFocus = r;
                    LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
                    rl.bottomMargin = d(2);
                    list.addView(r, rl);
                }
                card.addView(sc, new LinearLayout.LayoutParams(-1, -2));
            }
            if (b.posT != null || b.negT != null || b.neuT != null) {
                LinearLayout bar = new LinearLayout(c);
                bar.setOrientation(LinearLayout.HORIZONTAL);
                bar.setPadding(0, d(10), 0, 0);
                if (b.posT != null) {
                    posView = button(b.posT, true, DialogInterface.BUTTON_POSITIVE, b.posL);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
                    lp.setMargins(d(4), 0, d(4), 0);
                    bar.addView(posView, lp);
                    if (firstFocus == null) firstFocus = posView;
                }
                if (b.neuT != null) {
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
                    lp.setMargins(d(4), 0, d(4), 0);
                    bar.addView(button(b.neuT, false, DialogInterface.BUTTON_NEUTRAL, b.neuL), lp);
                }
                if (b.negT != null) {
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
                    lp.setMargins(d(4), 0, d(4), 0);
                    bar.addView(button(b.negT, false, DialogInterface.BUTTON_NEGATIVE, b.negL), lp);
                }
                card.addView(bar, new LinearLayout.LayoutParams(-1, -2));
            }
            setContentView(card);
            Window w = getWindow();
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setDimAmount(0.55f);
            w.setWindowAnimations(R.style.NavSheetAnim);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }

        @Override
        public void show() {
            super.show();
            if (list != null) Ui.cascade(list, d(12), 26);
            if (firstFocus != null) firstFocus.requestFocus();
        }

        @Override
        public boolean onKeyDown(int k, KeyEvent e) {
            if (b.items != null && !b.single && k >= KeyEvent.KEYCODE_1 && k <= KeyEvent.KEYCODE_9) {
                int i = k - KeyEvent.KEYCODE_1;
                if (i < b.items.length) { choose(i); return true; }
            }
            return super.onKeyDown(k, e);
        }
    }