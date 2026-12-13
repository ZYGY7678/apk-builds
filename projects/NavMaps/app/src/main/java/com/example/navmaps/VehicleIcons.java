package com.example.navmaps;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;

/**
 * סמלי כלי הנסיעה (מבט מלמעלה) בעיצוב מודרני: צל רך, גרדיאנטים והדגשות.
 * הסמל מצויר בגודל קבוע בפיקסלים ומסתובב לפי כיוון הנסיעה.
 * פרופילים: 0 רכב, 1 אופניים, 2 הולך רגל, 3 אופניים חשמליים, 4 קורקינט חשמלי, 5 אופנוע, 6 משאית. 9 = חץ.
 */
final class VehicleIcons {
    private VehicleIcons() {}

    static final int COUNT = 7;
    static final String[] NAMES = {"רכב", "אופניים", "הליכה", "אופניים חשמליים", "קורקינט חשמלי", "אופנוע", "משאית"};
    /** מהירות ממוצעת מומלצת (קמ״ש); 0 = אוטומטי לפי השרת. */
    static final int[] DEFAULT_KMH = {0, 15, 5, 25, 22, 0, 0};

    private static final int WHITE = 0xFFFFFFFF;

    static Bitmap render(int profile, float bearing, int size) {
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bmp);
        cv.rotate(bearing, size / 2f, size / 2f);
        switch (profile) {
            case 9: arrow(cv, size); break;
            case 1: bike(cv, size, false); break;
            case 2: walker(cv, size); break;
            case 3: bike(cv, size, true); break;
            case 4: scooter(cv, size); break;
            case 5: moto(cv, size); break;
            case 6: truck(cv, size); break;
            default: car(cv, size);
        }
        return bmp;
    }

    // ---------- כלים משותפים ----------
    private static Paint fill(int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        return p;
    }

    private static Paint stroke(int color, float w) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(w);
        p.setColor(color);
        return p;
    }

    private static Paint grad(float x0, float y0, float x1, float y1, int c0, int c1) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(x0, y0, x1, y1, c0, c1, Shader.TileMode.CLAMP));
        return p;
    }

    /** צל רך מתחת לכלי (מטושטש). */
    private static void shadow(Canvas cv, RectF r, float radius, float s) {
        Paint p = fill(0x55000000);
        p.setMaskFilter(new BlurMaskFilter(Math.max(2f, s * 0.05f), BlurMaskFilter.Blur.NORMAL));
        RectF q = new RectF(r.left + s * 0.02f, r.top + s * 0.04f, r.right + s * 0.02f, r.bottom + s * 0.04f);
        cv.drawRoundRect(q, radius, radius, p);
    }

    private static void ring(Canvas cv, RectF r, float radius, float w) {
        cv.drawRoundRect(r, radius, radius, stroke(WHITE, w));
    }

    private static void glow(Canvas cv, float s, int color) {
        Paint p = fill(color);
        p.setMaskFilter(new BlurMaskFilter(s * 0.10f, BlurMaskFilter.Blur.NORMAL));
        cv.drawCircle(s / 2f, s / 2f, s * 0.36f, p);
    }

    private static void wheel(Canvas cv, RectF r, float s) {
        float pad = Math.max(1.5f, s * 0.03f);
        cv.drawRoundRect(new RectF(r.left - pad, r.top - pad, r.right + pad, r.bottom + pad), r.width() / 2, r.width() / 2, fill(WHITE));
        cv.drawRoundRect(r, r.width() / 2, r.width() / 2, fill(0xFF1B1F2A));
        float m = r.width() * 0.28f;
        cv.drawRoundRect(new RectF(r.left + m, r.top + r.height() * 0.15f, r.right - m, r.bottom - r.height() * 0.15f),
                r.width() / 4, r.width() / 4, fill(0xFF3A4152));
    }

    // ---------- חץ ניווט ----------
    private static void arrow(Canvas cv, int s) {
        float cx = s / 2f;
        glow(cv, s, 0x665AC8FA);
        Path a = new Path();
        a.moveTo(cx, s * 0.10f);
        a.lineTo(s * 0.80f, s * 0.84f);
        a.lineTo(cx, s * 0.66f);
        a.lineTo(s * 0.20f, s * 0.84f);
        a.close();
        float ow = Math.max(2f, s * 0.07f);
        cv.drawPath(a, stroke(WHITE, ow * 2f));
        cv.drawPath(a, grad(cx, s * 0.1f, cx, s * 0.84f, 0xFF7AD7FF, 0xFF2D7DF0));
    }

    // ---------- רכב ----------
    private static void car(Canvas cv, int s) {
        float cx = s / 2f, w = s * 0.46f, h = s * 0.84f;
        RectF b = new RectF(cx - w / 2, (s - h) / 2, cx + w / 2, (s + h) / 2);
        float r = w * 0.42f, ow = Math.max(2f, s * 0.045f);
        shadow(cv, b, r, s);
        // מראות
        cv.drawRoundRect(new RectF(b.left - w * 0.12f, b.top + h * 0.30f, b.left + w * 0.05f, b.top + h * 0.38f), 3, 3, fill(0xFF0F3FB8));
        cv.drawRoundRect(new RectF(b.right - w * 0.05f, b.top + h * 0.30f, b.right + w * 0.12f, b.top + h * 0.38f), 3, 3, fill(0xFF0F3FB8));
        ring(cv, b, r, ow * 2);
        cv.drawRoundRect(b, r, r, grad(b.left, 0, b.right, 0, 0xFF3C8BFF, 0xFF1546D6));
        // שמשה קדמית
        Path front = new Path();
        front.moveTo(cx - w * 0.38f, b.top + h * 0.33f);
        front.lineTo(cx - w * 0.30f, b.top + h * 0.20f);
        front.lineTo(cx + w * 0.30f, b.top + h * 0.20f);
        front.lineTo(cx + w * 0.38f, b.top + h * 0.33f);
        front.close();
        cv.drawPath(front, grad(0, b.top, 0, b.top + h * 0.33f, 0xFF0A1B4D, 0xFF254C9E));
        // גג
        RectF roof = new RectF(cx - w * 0.33f, b.top + h * 0.36f, cx + w * 0.33f, b.top + h * 0.66f);
        cv.drawRoundRect(roof, w * 0.2f, w * 0.2f, grad(roof.left, 0, roof.right, 0, 0xFF5AA2FF, 0xFF2A63E8));
        // שמשה אחורית
        RectF rear = new RectF(cx - w * 0.32f, b.top + h * 0.70f, cx + w * 0.32f, b.top + h * 0.80f);
        cv.drawRoundRect(rear, 4, 4, fill(0xFF0A1B4D));
        // פנסים וזנב
        Paint lamp = fill(0xFFFFF0A0);
        float lr = Math.max(2f, w * 0.09f);
        cv.drawCircle(cx - w * 0.28f, b.top + h * 0.065f, lr, lamp);
        cv.drawCircle(cx + w * 0.28f, b.top + h * 0.065f, lr, lamp);
        Paint tail = fill(0xFFFF4D5E);
        cv.drawRoundRect(new RectF(cx - w * 0.36f, b.bottom - h * 0.055f, cx - w * 0.14f, b.bottom - h * 0.025f), 2, 2, tail);
        cv.drawRoundRect(new RectF(cx + w * 0.14f, b.bottom - h * 0.055f, cx + w * 0.36f, b.bottom - h * 0.025f), 2, 2, tail);
    }

    // ---------- משאית ----------
    private static void truck(Canvas cv, int s) {
        float cx = s / 2f, w = s * 0.44f;
        RectF cargo = new RectF(cx - w / 2, s * 0.30f, cx + w / 2, s * 0.94f);
        RectF cab = new RectF(cx - w * 0.46f, s * 0.04f, cx + w * 0.46f, s * 0.31f);
        RectF all = new RectF(cab.left, cab.top, cargo.right, cargo.bottom);
        float ow = Math.max(2f, s * 0.045f);
        shadow(cv, all, w * 0.2f, s);
        ring(cv, cargo, w * 0.12f, ow * 2);
        ring(cv, cab, w * 0.3f, ow * 2);
        cv.drawRoundRect(cargo, w * 0.12f, w * 0.12f, grad(cargo.left, 0, cargo.right, 0, 0xFFF7F9FF, 0xFFB9C3DA));
        cv.drawRoundRect(new RectF(cargo.left + w * 0.12f, cargo.top + s * 0.06f, cargo.right - w * 0.12f, cargo.bottom - s * 0.06f),
                w * 0.08f, w * 0.08f, stroke(0xFFAAB6D0, 2f));
        cv.drawRoundRect(cab, w * 0.3f, w * 0.3f, grad(cab.left, 0, cab.right, 0, 0xFF3C8BFF, 0xFF1546D6));
        Path ws = new Path();
        ws.moveTo(cab.left + w * 0.10f, cab.top + (cab.height()) * 0.55f);
        ws.lineTo(cab.left + w * 0.18f, cab.top + (cab.height()) * 0.25f);
        ws.lineTo(cab.right - w * 0.18f, cab.top + (cab.height()) * 0.25f);
        ws.lineTo(cab.right - w * 0.10f, cab.top + (cab.height()) * 0.55f);
        ws.close();
        cv.drawPath(ws, fill(0xFF0A1B4D));
        Paint lamp = fill(0xFFFFF0A0);
        cv.drawCircle(cab.left + w * 0.16f, cab.top + s * 0.02f, Math.max(2f, w * 0.07f), lamp);
        cv.drawCircle(cab.right - w * 0.16f, cab.top + s * 0.02f, Math.max(2f, w * 0.07f), lamp);
    }

    // ---------- אופנוע ----------
    private static void moto(Canvas cv, int s) {
        float cx = s / 2f;
        float ww = s * 0.11f, wh = s * 0.27f;
        RectF fw = new RectF(cx - ww / 2, s * 0.05f, cx + ww / 2, s * 0.05f + wh);
        RectF rw = new RectF(cx - ww / 2, s * 0.95f - wh, cx + ww / 2, s * 0.95f);
        shadow(cv, new RectF(cx - s * 0.2f, s * 0.05f, cx + s * 0.2f, s * 0.95f), s * 0.1f, s);
        wheel(cv, fw, s); wheel(cv, rw, s);
        float ow = Math.max(2f, s * 0.04f);
        cv.drawLine(cx, fw.centerY(), cx, rw.centerY(), stroke(WHITE, ow * 3f));
        // מיכל ומושב
        RectF tank = new RectF(cx - s * 0.12f, s * 0.30f, cx + s * 0.12f, s * 0.58f);
        cv.drawRoundRect(new RectF(tank.left - 2, tank.top - 2, tank.right + 2, tank.bottom + 2), s * 0.1f, s * 0.1f, fill(WHITE));
        cv.drawRoundRect(tank, s * 0.1f, s * 0.1f, grad(tank.left, 0, tank.right, 0, 0xFFFF6B5E, 0xFFD62839));
        RectF seat = new RectF(cx - s * 0.09f, s * 0.58f, cx + s * 0.09f, s * 0.72f);
        cv.drawRoundRect(seat, s * 0.06f, s * 0.06f, fill(0xFF1B1F2A));
        // הגה
        cv.drawLine(cx - s * 0.24f, s * 0.26f, cx + s * 0.24f, s * 0.26f, stroke(WHITE, ow * 3f));
        cv.drawLine(cx - s * 0.24f, s * 0.26f, cx + s * 0.24f, s * 0.26f, stroke(0xFF455A64, ow * 1.4f));
        // רוכב
        cv.drawCircle(cx, s * 0.46f, s * 0.085f + 2, fill(WHITE));
        cv.drawCircle(cx, s * 0.46f, s * 0.085f, fill(0xFF0B2A66));
        cv.drawCircle(cx, s * 0.455f, s * 0.045f, fill(0xFF3C8BFF));
    }

    // ---------- אופניים (רגילים / חשמליים) ----------
    private static void bike(Canvas cv, int s, boolean electric) {
        float cx = s / 2f, ow = Math.max(2f, s * 0.04f);
        float ww = s * 0.10f, wh = s * 0.30f;
        RectF fw = new RectF(cx - ww / 2, s * 0.05f, cx + ww / 2, s * 0.05f + wh);
        RectF rw = new RectF(cx - ww / 2, s * 0.95f - wh, cx + ww / 2, s * 0.95f);
        shadow(cv, new RectF(cx - s * 0.2f, s * 0.05f, cx + s * 0.2f, s * 0.95f), s * 0.1f, s);
        wheel(cv, fw, s); wheel(cv, rw, s);
        int accent = electric ? 0xFF16C784 : 0xFF3C8BFF;
        int accent2 = electric ? 0xFF0B8F5B : 0xFF1546D6;
        float barY = s * 0.30f, bh = s * 0.21f;
        cv.drawLine(cx, fw.centerY(), cx, rw.centerY(), stroke(WHITE, ow * 3f));
        cv.drawLine(cx - bh, barY, cx + bh, barY, stroke(WHITE, ow * 3f));
        cv.drawLine(cx, fw.centerY(), cx, rw.centerY(), stroke(0xFF455A64, ow * 1.3f));
        cv.drawLine(cx - bh, barY, cx + bh, barY, stroke(0xFF455A64, ow * 1.3f));
        if (electric) { // סוללה על השלדה
            RectF bat = new RectF(cx - s * 0.045f, s * 0.54f, cx + s * 0.045f, s * 0.70f);
            cv.drawRoundRect(new RectF(bat.left - 2, bat.top - 2, bat.right + 2, bat.bottom + 2), 4, 4, fill(WHITE));
            cv.drawRoundRect(bat, 4, 4, grad(0, bat.top, 0, bat.bottom, 0xFF2B3347, 0xFF141824));
            bolt(cv, cx, (bat.top + bat.bottom) / 2f, s * 0.06f, 0xFFFFE066);
        }
        RectF sh = new RectF(cx - s * 0.17f, s * 0.38f, cx + s * 0.17f, s * 0.56f);
        cv.drawOval(new RectF(sh.left - 2, sh.top - 2, sh.right + 2, sh.bottom + 2), fill(WHITE));
        cv.drawOval(sh, grad(sh.left, 0, sh.right, 0, accent, accent2));
        cv.drawCircle(cx, s * 0.455f, s * 0.085f + 2, fill(WHITE));
        cv.drawCircle(cx, s * 0.455f, s * 0.085f, fill(0xFF0B2A66));
        if (electric) glowDot(cv, cx, s * 0.12f, s * 0.035f);
    }

    // ---------- קורקינט חשמלי ----------
    private static void scooter(Canvas cv, int s) {
        float cx = s / 2f, ow = Math.max(2f, s * 0.04f);
        float ww = s * 0.10f, wh = s * 0.20f;
        RectF fw = new RectF(cx - ww / 2, s * 0.06f, cx + ww / 2, s * 0.06f + wh);
        RectF rw = new RectF(cx - ww / 2, s * 0.94f - wh, cx + ww / 2, s * 0.94f);
        shadow(cv, new RectF(cx - s * 0.19f, s * 0.06f, cx + s * 0.19f, s * 0.94f), s * 0.1f, s);
        wheel(cv, fw, s); wheel(cv, rw, s);
        // מדרך
        RectF deck = new RectF(cx - s * 0.12f, s * 0.38f, cx + s * 0.12f, s * 0.88f);
        cv.drawRoundRect(new RectF(deck.left - 2, deck.top - 2, deck.right + 2, deck.bottom + 2), s * 0.07f, s * 0.07f, fill(WHITE));
        cv.drawRoundRect(deck, s * 0.07f, s * 0.07f, grad(deck.left, 0, deck.right, 0, 0xFF2B3347, 0xFF141824));
        cv.drawRoundRect(new RectF(deck.left + s * 0.03f, deck.top + s * 0.04f, deck.right - s * 0.03f, deck.top + s * 0.07f), 3, 3, fill(0xFF16C784));
        cv.drawRoundRect(new RectF(deck.left + s * 0.03f, deck.top + s * 0.10f, deck.right - s * 0.03f, deck.top + s * 0.13f), 3, 3, fill(0xFF16C784));
        // מוט + הגה
        cv.drawLine(cx, fw.centerY(), cx, s * 0.40f, stroke(WHITE, ow * 3f));
        cv.drawLine(cx, fw.centerY(), cx, s * 0.40f, stroke(0xFF59637A, ow * 1.4f));
        cv.drawLine(cx - s * 0.20f, s * 0.31f, cx + s * 0.20f, s * 0.31f, stroke(WHITE, ow * 3f));
        cv.drawLine(cx - s * 0.20f, s * 0.31f, cx + s * 0.20f, s * 0.31f, stroke(0xFF59637A, ow * 1.4f));
        glowDot(cv, cx, s * 0.31f, s * 0.04f);
        // רוכב
        RectF sh = new RectF(cx - s * 0.15f, s * 0.42f, cx + s * 0.15f, s * 0.58f);
        cv.drawOval(new RectF(sh.left - 2, sh.top - 2, sh.right + 2, sh.bottom + 2), fill(WHITE));
        cv.drawOval(sh, grad(sh.left, 0, sh.right, 0, 0xFF3CD7A0, 0xFF0B8F5B));
        cv.drawCircle(cx, s * 0.49f, s * 0.08f + 2, fill(WHITE));
        cv.drawCircle(cx, s * 0.49f, s * 0.08f, fill(0xFF0B2A66));
    }

    // ---------- הולך רגל ----------
    private static void walker(Canvas cv, int s) {
        float cx = s / 2f, cy = s * 0.58f, pad = Math.max(1.5f, s * 0.04f);
        glow(cv, s, 0x553C8BFF);
        Path ar = new Path();
        ar.moveTo(cx, s * 0.06f);
        ar.lineTo(cx - s * 0.13f, s * 0.25f);
        ar.lineTo(cx, s * 0.20f);
        ar.lineTo(cx + s * 0.13f, s * 0.25f);
        ar.close();
        cv.drawPath(ar, stroke(WHITE, pad * 2f));
        cv.drawPath(ar, grad(cx, s * 0.06f, cx, s * 0.25f, 0xFF7AD7FF, 0xFF2D7DF0));
        RectF sh = new RectF(cx - s * 0.27f, cy - s * 0.12f, cx + s * 0.27f, cy + s * 0.14f);
        cv.drawOval(new RectF(sh.left - pad, sh.top - pad, sh.right + pad, sh.bottom + pad), fill(WHITE));
        cv.drawOval(sh, grad(sh.left, 0, sh.right, 0, 0xFF3C8BFF, 0xFF1546D6));
        float hr = s * 0.12f;
        cv.drawCircle(cx, cy, hr + pad, fill(WHITE));
        cv.drawCircle(cx, cy, hr, grad(cx, cy - hr, cx, cy + hr, 0xFF1D2B5C, 0xFF0A1236));
    }

    private static void bolt(Canvas cv, float cx, float cy, float r, int color) {
        Path p = new Path();
        p.moveTo(cx + r * 0.2f, cy - r);
        p.lineTo(cx - r * 0.6f, cy + r * 0.1f);
        p.lineTo(cx - r * 0.05f, cy + r * 0.1f);
        p.lineTo(cx - r * 0.2f, cy + r);
        p.lineTo(cx + r * 0.6f, cy - r * 0.1f);
        p.lineTo(cx + r * 0.05f, cy - r * 0.1f);
        p.close();
        cv.drawPath(p, fill(color));
    }

    private static void glowDot(Canvas cv, float x, float y, float r) {
        Paint g = fill(0xAAFFF0A0);
        g.setMaskFilter(new BlurMaskFilter(r * 1.5f, BlurMaskFilter.Blur.NORMAL));
        cv.drawCircle(x, y, r * 1.6f, g);
        cv.drawCircle(x, y, r * 0.7f, fill(0xFFFFFFFF));
    }
}