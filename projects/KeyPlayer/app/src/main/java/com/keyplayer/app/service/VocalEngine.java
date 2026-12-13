package com.keyplayer.app.service;

import java.util.Arrays;

/**
 * שלב 19: הסרת שירה / קול זמר בהפרדת ערוצים, באיכות גבוהה, בלי ספריות חיצוניות.
 *
 * הרעיון: קול זמר כמעט תמיד מוקלט במרכז (שמאל = ימין). הפרדה פשוטה (שמאל פחות ימין) מוחקת גם בס, תופים
 * ומוסיקה שבמרכז, והצליל יוצא דק ומעוות. כאן העבודה בתחום התדר (STFT, חלון sqrt-Hann, חפיפה של 75%):
 *   1. לכל תדר בכל פריים: מחשבים מרכז S=(L+R)/2 וצדדים D=(L-R)/2, ויחס אנרגיה rho=|D|^2/|S|^2.
 *      rho קטן = המקור במרכז (שירה), rho גדול = מקור מוזז לצדדים (כלי נגינה, סטריאו רחב).
 *   2. מסכה רכה (smoothstep) בין שני ספים: מרכז מלא = הסרה מלאה, צדדים = בלי שינוי, ביניהם הסרה חלקית.
 *   3. שמירת בס: מתחת ל~110Hz אין הסרה, עד ~220Hz עולה בהדרגה (בס ותוף בס נשארים). בהגברה של תדרים גבוהים מאוד
 *      (מצילות, אוויר) ההסרה נחלשת.
 *   4. החלקת המסכה בתדר (3 נקודות) ובזמן (חלקית בין פריימים): מונעת "רעש מוזיקלי" (בועות וצלצולים).
 *   5. הסרה חלקית הולכת ועולה (רמפה של ~150ms) בהפעלה/כיבוי: בלי קליק.
 *   6. זיהוי שיר מונו (שמאל = ימין): אין מה להפריד, ההסרה הייתה מוחקת הכול. ההסרה מתבטלת ו-{@link #monoLike()} נדלק.
 *
 * ממשק כמו AudioStretch: put (short משולב) / get (short משולב). האיחור (latency) הוא פריים אחד (~46ms), אבל התוכן
 * מיושר: מדלגים על חצי הפריים הראשון כדי שהצליל לא יוסט, וב-{@link #flush()} מוציאים את הזנב בסוף השיר.
 * כל הקריאות מתהליכון הניגון; setConfig מכל תהליכון.
 */
final class VocalEngine {
    // ---- הגדרות (נכתבות מכל תהליכון)
    private volatile int mode;            // 0 כבוי, 1 עדין, 2 רגיל, 3 חזק
    private volatile boolean keepBass = true;
    private volatile boolean hq = true;

    // ---- תוכנית (תלויה בקצב דגימה ובאיכות)
    private int sr = 44100;
    private boolean planHq = true;
    private int n, hop, half;
    private float[] win, win2, cosT, sinT, binW;
    private int[] rev;
    private float passNorm, fftNorm;
    private boolean planBass = true;
    private boolean ready, stereo;

    // ---- מצב
    private float[] re, im;
    private float[] bufL = new float[1 << 15], bufR = new float[1 << 15];
    private int bufN;
    private float[] olaL, olaR;
    private float[] rawMask, mask;
    private float amt;                    // 0..1: כמה מההסרה פעילה כרגע (רמפה)
    private int skipOut;                  // פריימי פלט שנזרקים (הריפוד בתחילת הזרם)
    private long inTotal, outReal;

    // ---- פלט (float משולב)
    private float[] ob = new float[1 << 15];
    private int obS, obE;

    // ---- זיהוי מונו (נשמר בין חיפושים, מתאפס רק בשיר חדש)
    private double sumS, sumD;
    private int activeFrames;
    private volatile boolean mono, monoDecided;

    void setConfig(int m, boolean bass, boolean highQuality) {
        mode = m;
        keepBass = bass;
        hq = highQuality;
    }

    boolean monoLike() { return mono; }

    /** שיר חדש (או מבנה ערוצים חדש). ch שאינו 2: אין עיבוד. */
    void init(int sampleRate, int channels) {
        sr = sampleRate;
        stereo = channels == 2;
        sumS = 0;
        sumD = 0;
        activeFrames = 0;
        mono = false;
        monoDecided = false;
        amt = 0f;
        ready = false;
        if (stereo) plan();
    }

    boolean usable() { return stereo; }

    // ---------------------------------------------------------------- תוכנית

    private void plan() {
        planHq = hq;
        planBass = keepBass;
        n = sr >= 32000 ? 2048 : 1024;
        hop = planHq ? n / 4 : n / 2;
        half = n / 2;
        win = new float[n];
        win2 = new float[n];
        for (int i = 0; i < n; i++) {
            double h = 0.5 - 0.5 * Math.cos(2.0 * Math.PI * i / n);   // Hann מחזורי
            win2[i] = (float) h;
            win[i] = (float) Math.sqrt(h);
        }
        cosT = new float[half];
        sinT = new float[half];
        for (int i = 0; i < half; i++) {
            cosT[i] = (float) Math.cos(2.0 * Math.PI * i / n);
            sinT[i] = (float) Math.sin(2.0 * Math.PI * i / n);
        }
        rev = new int[n];
        int bits = Integer.numberOfTrailingZeros(n);
        for (int i = 0; i < n; i++) rev[i] = Integer.reverse(i) >>> (32 - bits);
        // סכום Hann על פני הקפיצות = (n/hop)/2; הנרמול להחזרה מדויקת (ה-FFT ההפוך לא מנורמל: עוד חלוקה ב-n)
        passNorm = 2f * hop / n;
        fftNorm = 2f * hop / ((float) n * n);
        re = new float[n];
        im = new float[n];
        olaL = new float[n];
        olaR = new float[n];
        rawMask = new float[half + 1];
        mask = new float[half + 1];
        buildBandWeights();
        ready = true;
        reset();
    }

    /** משקל לכל תדר: בס נשמר, ובתדרים גבוהים מאוד ההסרה נחלשת. */
    private void buildBandWeights() {
        binW = new float[half + 1];
        float binHz = (float) sr / n;
        for (int k = 0; k <= half; k++) {
            float f = k * binHz;
            float w = 1f;
            if (k == 0 || k == half) {
                w = 0f;
            } else if (planBass) {
                if (f < 110f) w = 0f;
                else if (f < 220f) {
                    float t = (f - 110f) / 110f;
                    w = t * t * (3f - 2f * t);
                }
            } else if (f < 35f) {
                w = 0f;   // תת-בס נמוך מאוד: לא נוגעים (אין בו שירה)
            }
            if (f > 9000f) {
                float t = Math.min(1f, (f - 9000f) / 6000f);
                w *= 1f - 0.5f * t;   // מצילות ואוויר: ההסרה נחלשת עד חצי
            }
            binW[k] = w;
        }
    }

    /** מנקה את הזרם (חיפוש בשיר או התחלה). מזין ריפוד אפסים כך שהפריים הראשון מלא והתוכן מיושר. */
    void reset() {
        if (!ready) return;
        bufN = 0;
        Arrays.fill(olaL, 0f);
        Arrays.fill(olaR, 0f);
        Arrays.fill(mask, 0f);
        obS = 0;
        obE = 0;
        inTotal = 0;
        outReal = 0;
        // ריפוד: (n - hop) אפסים לפני הקלט, והפלט המתאים נזרק, כדי שלא תהיה דעיכה בתחילת הצליל
        int pad = n - hop;
        ensureIn(pad);
        Arrays.fill(bufL, 0, pad, 0f);
        Arrays.fill(bufR, 0, pad, 0f);
        bufN = pad;
        skipOut = pad;
    }

    // ---------------------------------------------------------------- קלט / פלט

    private void ensureIn(int extra) {
        if (bufN + extra > bufL.length) {
            int cap = Math.max(bufL.length * 2, bufN + extra);
            bufL = Arrays.copyOf(bufL, cap);
            bufR = Arrays.copyOf(bufR, cap);
        }
    }

    private void ensureOut(int extraFrames) {
        int need = extraFrames * 2;
        if (obE + need > ob.length) {
            if (obS > 0) {
                System.arraycopy(ob, obS, ob, 0, obE - obS);
                obE -= obS;
                obS = 0;
            }
            if (obE + need > ob.length) ob = Arrays.copyOf(ob, Math.max(ob.length * 2, obE + need));
        }
    }

    void put(short[] d, int frames) {
        if (!stereo) return;
        if (!ready || planHq != hq || planBass != keepBass) {
            if (planHq != hq || !ready) {
                plan();
            } else {
                planBass = keepBass;
                buildBandWeights();
            }
        }
        ensureIn(frames);
        float[] l = bufL;
        float[] r = bufR;
        int e = bufN;
        final float s = 1f / 32768f;
        for (int i = 0, j = 0; i < frames; i++, j += 2) {
            l[e + i] = d[j] * s;
            r[e + i] = d[j + 1] * s;
        }
        bufN = e + frames;
        inTotal += frames;
        runFrames();
    }

    /** מחזיר עד maxFrames פריימים מוכנים (short משולב). 0 = אין כרגע. */
    int get(short[] dst, int maxFrames) {
        int avail = (obE - obS) / 2;
        int c = Math.min(avail, maxFrames);
        if (c <= 0) return 0;
        float[] a = ob;
        int s0 = obS;
        int total = c * 2;
        for (int i = 0; i < total; i++) {
            float v = a[s0 + i] * 32768f;
            if (v > 32767f) v = 32767f;
            else if (v < -32768f) v = -32768f;
            dst[i] = (short) v;
        }
        obS += total;
        if (obS >= obE) {
            obS = 0;
            obE = 0;
        }
        return c;
    }

    /** סוף השיר: מוציא את הזנב שעדיין בתוך העיבוד (מזין אפסים), ומקצץ את העודף. אחרי זה אפשר לקרוא get. */
    void flush() {
        if (!stereo || !ready) return;
        int guard = 0;
        while (outReal < inTotal && guard++ < 16) {
            int z = hop;
            ensureIn(z);
            Arrays.fill(bufL, bufN, bufN + z, 0f);
            Arrays.fill(bufR, bufN, bufN + z, 0f);
            bufN += z;
            runFrames();
        }
        long excess = outReal - inTotal;
        if (excess > 0) {
            int cut = (int) Math.min(excess, (obE - obS) / 2);
            obE -= cut * 2;
            outReal -= cut;
            if (obE < obS) {
                obS = 0;
                obE = 0;
            }
        }
    }

    // ---------------------------------------------------------------- עיבוד

    private void runFrames() {
        while (bufN >= n) {
            frame();
            System.arraycopy(bufL, hop, bufL, 0, bufN - hop);
            System.arraycopy(bufR, hop, bufR, 0, bufN - hop);
            bufN -= hop;
        }
    }

    private void frame() {
        int m = mode;
        boolean want = m > 0 && !mono;
        float ramp = (float) hop / (sr * 0.15f);
        if (want) amt = Math.min(1f, amt + ramp);
        else amt = Math.max(0f, amt - ramp);

        final float[] w = win;
        if (amt <= 0f && !want) {
            // מעבר ישר (בלי FFT): נשאר באותה צנרת כדי שהאיחור והיישור לא ישתנו
            final float[] w2 = win2;
            final float pn = passNorm;
            for (int i = 0; i < n; i++) {
                float g = w2[i] * pn;
                olaL[i] += bufL[i] * g;
                olaR[i] += bufR[i] * g;
            }
            Arrays.fill(mask, 0f);
        } else {
            for (int i = 0; i < n; i++) {
                re[i] = bufL[i] * w[i];
                im[i] = bufR[i] * w[i];
            }
            fft(false);
            buildMask(m);
            applyMask();
            fft(true);
            final float fn = fftNorm;
            for (int i = 0; i < n; i++) {
                float g = w[i] * fn;
                olaL[i] += re[i] * g;
                olaR[i] += im[i] * g;
            }
        }
        emitHop();
    }

    /** מוציא hop פריימים גמורים מה-OLA, ומזיז. */
    private void emitHop() {
        int out = hop;
        int from = 0;
        if (skipOut > 0) {
            int s = Math.min(skipOut, out);
            skipOut -= s;
            from = s;
        }
        int cnt = out - from;
        if (cnt > 0) {
            ensureOut(cnt);
            float[] o = ob;
            int e = obE;
            for (int i = from; i < out; i++) {
                o[e++] = olaL[i];
                o[e++] = olaR[i];
            }
            obE = e;
            outReal += cnt;
        }
        System.arraycopy(olaL, hop, olaL, 0, n - hop);
        System.arraycopy(olaR, hop, olaR, 0, n - hop);
        Arrays.fill(olaL, n - hop, n, 0f);
        Arrays.fill(olaR, n - hop, n, 0f);
    }

    /**
     * ספים לפי עוצמה. rho = |D|^2/|S|^2: 0.01 = הפרש עוצמה ~1.7dB בין הערוצים, 0.1 = ~5.7dB, 0.25 = 9.5dB.
     * lo = מתחתיו מרכז מלא (הסרה מלאה), hi = מעליו בלי הסרה. max = הסרה מרבית (עדין משאיר קצת).
     */
    private static final float[] LO = {0f, 0.008f, 0.02f, 0.05f};
    private static final float[] HI = {1f, 0.05f, 0.10f, 0.22f};
    private static final float[] MAX = {0f, 0.85f, 0.95f, 1f};

    private void buildMask(int m) {
        final float lo = LO[m];
        final float hi = HI[m];
        final float inv = 1f / (hi - lo);
        final float[] raw = rawMask;
        final float[] re = this.re;
        final float[] im = this.im;
        final int nn = n;
        int kLo = Math.max(1, (int) (300f * nn / sr));
        int kHi = Math.min(half - 1, (int) (6000f * nn / sr));
        double fs = 0, fd = 0;
        raw[0] = 0f;
        raw[half] = 0f;
        for (int k = 1; k < half; k++) {
            float a = re[k], b = im[k], c = re[nn - k], d = im[nn - k];
            float lr = (a + c) * 0.5f, li = (b - d) * 0.5f;
            float rr = (b + d) * 0.5f, ri = (c - a) * 0.5f;
            float sr_ = (lr + rr) * 0.5f, si = (li + ri) * 0.5f;
            float dr = (lr - rr) * 0.5f, di = (li - ri) * 0.5f;
            float sp = sr_ * sr_ + si * si;
            float dp = dr * dr + di * di;
            if (k >= kLo && k <= kHi) {
                fs += sp;
                fd += dp;
            }
            if (sp + dp < 1e-7f) {
                raw[k] = 0f;
                continue;
            }
            float t = (hi - dp / (sp + 1e-12f)) * inv;
            if (t <= 0f) raw[k] = 0f;
            else if (t >= 1f) raw[k] = 1f;
            else raw[k] = t * t * (3f - 2f * t);
        }
        detectMono(fs, fd);
        // החלקה בתדר (3 נקודות) ואחר כך בזמן (חלקית בין פריימים), ומכפילים במשקל התדר, בהסרה המרבית וברמפה
        final float[] mk = mask;
        final float[] bw = binW;
        final float scale = MAX[m] * amt;
        float prev = raw[0];
        for (int k = 1; k < half; k++) {
            float cur = raw[k];
            float sm = 0.25f * prev + 0.5f * cur + 0.25f * raw[k + 1];
            prev = cur;
            mk[k] += 0.55f * (sm - mk[k]);
            effMask[k] = mk[k] * bw[k] * scale;
        }
    }

    private float[] effMask = new float[0];

    private void applyMask() {
        final float[] e = effMask;
        final float[] re = this.re;
        final float[] im = this.im;
        final int nn = n;
        for (int k = 1; k < half; k++) {
            float g = e[k];
            if (g <= 0.0005f) continue;
            float a = re[k], b = im[k], c = re[nn - k], d = im[nn - k];
            float lr = (a + c) * 0.5f, li = (b - d) * 0.5f;
            float rr = (b + d) * 0.5f, ri = (c - a) * 0.5f;
            float sr_ = (lr + rr) * 0.5f, si = (li + ri) * 0.5f;
            // מחסירים את רכיב המרכז משני הערוצים
            float olr = lr - g * sr_, oli = li - g * si;
            float orr = rr - g * sr_, ori = ri - g * si;
            re[k] = olr - ori;
            im[k] = oli + orr;
            re[nn - k] = olr + ori;
            im[nn - k] = orr - oli;
        }
    }

    /** שיר שבו הערוצים זהים כמעט לגמרי: אין מה להפריד. מחליטים אחרי ~2 שניות של מוזיקה, פעם אחת לשיר. */
    private void detectMono(double fs, double fd) {
        if (monoDecided) return;
        if (fs + fd < 0.5) return;   // שקט
        sumS += fs;
        sumD += fd;
        activeFrames++;
        if ((long) activeFrames * hop >= 2L * sr) {
            monoDecided = true;
            mono = sumD < sumS * 3e-4;   // הפרש של פחות מ-35dB בין מרכז לצדדים
        }
    }

    // ---------------------------------------------------------------- FFT

    private void fft(boolean inverse) {
        final float[] r = re;
        final float[] m = im;
        final int nn = n;
        final int[] rv = rev;
        for (int i = 0; i < nn; i++) {
            int j = rv[i];
            if (j > i) {
                float t = r[i];
                r[i] = r[j];
                r[j] = t;
                t = m[i];
                m[i] = m[j];
                m[j] = t;
            }
        }
        final float sgn = inverse ? 1f : -1f;
        for (int len = 2; len <= nn; len <<= 1) {
            int hl = len >> 1;
            int step = nn / len;
            for (int i = 0; i < nn; i += len) {
                for (int j = 0, k = 0; j < hl; j++, k += step) {
                    float wr = cosT[k];
                    float wi = sgn * sinT[k];
                    int a = i + j;
                    int b = a + hl;
                    float xr = r[b] * wr - m[b] * wi;
                    float xi = r[b] * wi + m[b] * wr;
                    r[b] = r[a] - xr;
                    m[b] = m[a] - xi;
                    r[a] += xr;
                    m[a] += xi;
                }
            }
        }
    }

    // effMask מוקצה לפי הגודל בתוכנית
    {
        effMask = new float[2048 / 2 + 1];
    }
}
