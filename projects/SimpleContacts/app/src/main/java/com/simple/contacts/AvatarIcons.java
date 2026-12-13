package com.simple.contacts;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;

final class AvatarIcons {
    static final String KEY = "def_icon";
    static final int REQ = 7731;
    static final int LETTERS = 0;
    static final int RANDOM = 9;
    static final int CUSTOM = 10;
    static final String[] NAMES = {"חייכן", "חתול", "רובוט", "חייזר", "רוח רפאים", "ינשוף", "לב פועם", "כוכב"};
    static final int[] BG = {0xFF3949AB, 0xFF00897B, 0xFF8E24AA, 0xFF1E88E5, 0xFF5E35B1, 0xFF00ACC1, 0xFF546E7A};

    private static TextView valueView;
    private static Bitmap customBmp;
    private static long customStamp;

    private AvatarIcons() {
    }

    static int mode(Context c) {
        return Prefs.sp(c).getInt(KEY, RANDOM);
    }

    private static void setMode(Context c, int m) {
        Prefs.sp(c).edit().putInt(KEY, m).apply();
    }

    /** Called from Avatar.bind when the contact has no photo. Returns true if it drew an icon. */
    static boolean apply(TextView v, String name, int size, boolean rounded) {
        try {
            Context c = v.getContext();
            int m = mode(c);
            if (m == LETTERS) {
                return false;
            }
            String n = name != null ? name.trim() : "";
            int h = n.hashCode() & Integer.MAX_VALUE;
            Drawable d;
            if (m == CUSTOM) {
                Bitmap b = custom(c);
                if (b == null) {
                    return false;
                }
                d = new BitmapDrawable(v.getResources(), shape(b, rounded));
            } else {
                int type = m == RANDOM ? h % 8 : m - 1;
                int color = BG[(h / 8) % BG.length];
                boolean anim = Prefs.on(c, "anim");
                d = new IconDrawable(type, color, rounded, anim, size >= 200 ? 33 : 90);
            }
            v.setText("");
            v.setBackground(d);
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    private static Bitmap custom(Context c) {
        File f = new File(c.getFilesDir(), "def_avatar.png");
        if (!f.exists()) {
            return null;
        }
        if (customBmp != null && customStamp == f.lastModified()) {
            return customBmp;
        }
        Bitmap b = BitmapFactory.decodeFile(f.getAbsolutePath());
        customBmp = b;
        customStamp = f.lastModified();
        return b;
    }

    private static Bitmap shape(Bitmap src, boolean rounded) {
        int s = Math.min(src.getWidth(), src.getHeight());
        Bitmap out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(out);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setShader(new BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        if (rounded) {
            cv.drawRoundRect(new RectF(0, 0, s, s), s / 4f, s / 4f, paint);
        } else {
            cv.drawCircle(s / 2f, s / 2f, s / 2f, paint);
        }
        return out;
    }

    // ---------------------------------------------------------------- settings UI

    static String label(Context c) {
        int m = mode(c);
        if (m == LETTERS) {
            return "אותיות (כמו קודם)";
        }
        if (m == RANDOM) {
            return "אקראי לפי שם";
        }
        if (m == CUSTOM) {
            return "תמונה מהקבצים";
        }
        return NAMES[(m - 1) % 8];
    }

    static void addRows(final Activity a, LinearLayout box) {
        TextView[] v = new TextView[1];
        View row = Ui.settingRow(a, "אייקון ברירת מחדל (למי שאין תמונה)", v);
        valueView = v[0];
        valueView.setText(label(a));
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View x) {
                showPicker(a);
            }
        });
        box.addView(row, Ui.margins(Ui.lp(-1, -2), 0, Ui.dp(a, 8f), 0, 0));
    }

    private static Drawable previewFor(Context c, int value) {
        int dp44 = Ui.dp(c, 44f);
        Drawable d;
        if (value >= 1 && value <= 8) {
            d = new IconDrawable(value - 1, BG[value % BG.length], false, true, 70);
        } else if (value == CUSTOM && custom(c) != null) {
            d = new BitmapDrawable(c.getResources(), shape(custom(c), false));
        } else {
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(value == LETTERS ? 0xFF1E88E5 : 0xFF78909C);
            d = g;
        }
        d.setBounds(0, 0, dp44, dp44);
        return d;
    }

    private static void showPicker(final Activity a) {
        final String[] labels = new String[11];
        final int[] vals = new int[11];
        labels[0] = "אותיות (כמו קודם)";
        vals[0] = LETTERS;
        labels[1] = "אקראי לפי שם";
        vals[1] = RANDOM;
        for (int i = 0; i < 8; i++) {
            labels[2 + i] = NAMES[i];
            vals[2 + i] = i + 1;
        }
        labels[10] = "תמונה מהקבצים…";
        vals[10] = CUSTOM;
        ArrayAdapter<String> ad = new ArrayAdapter<String>(a, android.R.layout.select_dialog_item, labels) {
            @Override
            public View getView(int pos, View convert, ViewGroup parent) {
                View v = super.getView(pos, convert, parent);
                TextView tv = (TextView) v;
                tv.setCompoundDrawablePadding(Ui.dp(a, 12f));
                tv.setCompoundDrawablesRelative(previewFor(a, vals[pos]), null, null, null);
                String t = vals[pos] == LETTERS ? "א" : (vals[pos] == RANDOM ? "?" : (vals[pos] == CUSTOM ? "+" : ""));
                tv.setText(labels[pos]);
                return v;
            }
        };
        new AlertDialog.Builder(a).setTitle("אייקון ברירת מחדל").setAdapter(ad, new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface d, int which) {
                int val = vals[which];
                if (val == CUSTOM) {
                    try {
                        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                        i.setType("image/*");
                        a.startActivityForResult(Intent.createChooser(i, "בחר תמונה"), REQ);
                    } catch (Exception e) {
                        Toast.makeText(a, "לא נמצאה אפליקציית קבצים לבחירת תמונה", Toast.LENGTH_LONG).show();
                    }
                    return;
                }
                setMode(a, val);
                if (valueView != null) {
                    valueView.setText(label(a));
                }
            }
        }).show();
    }

    static void onResult(Activity a, int req, int res, Intent data) {
        if (req != REQ || res != Activity.RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        FileOutputStream out = null;
        try {
            Bitmap b = Avatar.decode(a.getContentResolver(), data.getData(), 256, true);
            if (b == null) {
                Toast.makeText(a, "לא ניתן לקרוא את התמונה", Toast.LENGTH_LONG).show();
                return;
            }
            out = new FileOutputStream(new File(a.getFilesDir(), "def_avatar.png"));
            b.compress(Bitmap.CompressFormat.PNG, 100, out);
            out.close();
            out = null;
            customBmp = null;
            setMode(a, CUSTOM);
            if (valueView != null) {
                valueView.setText(label(a));
            }
            Toast.makeText(a, "התמונה נשמרה", Toast.LENGTH_SHORT).show();
        } catch (Throwable e) {
            Toast.makeText(a, "שמירת התמונה נכשלה", Toast.LENGTH_LONG).show();
        } finally {
            if (out != null) {
                try {
                    out.close();
                } catch (Exception ignored) {
                }
            }
        }
    }

    // ---------------------------------------------------------------- animated icon

    static float sin(double x) {
        return (float) Math.sin(x);
    }

    static float cos(double x) {
        return (float) Math.cos(x);
    }

    /** 1 = open, dips toward 0.1 for a short moment every `period` seconds. */
    static float blink(float t, float period) {
        float m = t % period;
        float s = period - 0.22f;
        if (m < s) {
            return 1f;
        }
        float x = (m - s) / 0.22f;
        return 1f - 0.9f * sin(x * Math.PI);
    }

    static final class IconDrawable extends Drawable implements Runnable {
        private final int type;
        private final int base;
        private final boolean rounded;
        private final boolean animate;
        private final int step;
        private final long t0 = SystemClock.uptimeMillis();
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final Path heart = new Path();
        private final RectF r = new RectF();

        IconDrawable(int type, int base, boolean rounded, boolean animate, int step) {
            this.type = type;
            this.base = base;
            this.rounded = rounded;
            this.animate = animate;
            this.step = step;
            heart.moveTo(50, 80);
            heart.cubicTo(14, 56, 18, 26, 38, 26);
            heart.cubicTo(46, 26, 50, 32, 50, 37);
            heart.cubicTo(50, 32, 54, 26, 62, 26);
            heart.cubicTo(82, 26, 86, 56, 50, 80);
            heart.close();
        }

        @Override
        protected void onBoundsChange(Rect b) {
            float w = b.width();
            float h = b.height();
            int light = blend(base, 0xFFFFFFFF, 0.35f);
            bg.setShader(new RadialGradient(w / 2f, h * 0.38f, Math.max(w, h) * 0.78f, light, base, Shader.TileMode.CLAMP));
        }

        private static int blend(int a, int b, float f) {
            int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
            int br = (b >> 16) & 255, bgc = (b >> 8) & 255, bb = b & 255;
            return 0xFF000000 | ((int) (ar + (br - ar) * f) << 16) | ((int) (ag + (bgc - ag) * f) << 8) | (int) (ab + (bb - ab) * f);
        }

        @Override
        public void run() {
            invalidateSelf();
        }

        @Override
        public void draw(Canvas c) {
            Rect b = getBounds();
            if (b.isEmpty()) {
                return;
            }
            float w = b.width();
            float h = b.height();
            int save = c.save();
            c.translate(b.left, b.top);
            if (rounded) {
                r.set(0, 0, w, h);
                c.drawRoundRect(r, w / 4f, h / 4f, bg);
            } else {
                c.drawCircle(w / 2f, h / 2f, Math.min(w, h) / 2f, bg);
            }
            c.scale(w / 100f, h / 100f);
            float t = animate ? (SystemClock.uptimeMillis() - t0) / 1000f : 0.6f;
            switch (type) {
                case 0: smiley(c, t); break;
                case 1: cat(c, t); break;
                case 2: robot(c, t); break;
                case 3: alien(c, t); break;
                case 4: ghost(c, t); break;
                case 5: owl(c, t); break;
                case 6: heartIcon(c, t); break;
                default: star(c, t); break;
            }
            c.restoreToCount(save);
            if (animate) {
                unscheduleSelf(this);
                scheduleSelf(this, SystemClock.uptimeMillis() + step);
            }
        }

        // ---- helpers
        private void fill(int col) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(col);
            p.setStrokeWidth(0);
        }

        private void line(int col, float wd) {
            p.setStyle(Paint.Style.STROKE);
            p.setColor(col);
            p.setStrokeWidth(wd);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
        }

        private void oval(Canvas c, float cx, float cy, float rx, float ry) {
            r.set(cx - rx, cy - ry, cx + rx, cy + ry);
            c.drawOval(r, p);
        }

        private void rrect(Canvas c, float l, float t, float rt, float bt, float rad) {
            r.set(l, t, rt, bt);
            c.drawRoundRect(r, rad, rad, p);
        }

        private void arc(Canvas c, float l, float t, float rt, float bt, float start, float sweep) {
            r.set(l, t, rt, bt);
            c.drawArc(r, start, sweep, false, p);
        }

        private void tri(Canvas c, float x1, float y1, float x2, float y2, float x3, float y3) {
            path.reset();
            path.moveTo(x1, y1);
            path.lineTo(x2, y2);
            path.lineTo(x3, y3);
            path.close();
            c.drawPath(path, p);
        }

        // ---- 0: smiley
        private void smiley(Canvas c, float t) {
            c.translate(0, sin(t * 2.4) * 2.2f);
            fill(0xFFFFD43B);
            c.drawCircle(50, 50, 35, p);
            fill(0x44FFFFFF);
            oval(c, 38, 32, 9, 5);
            float ch = 1f + 0.15f * sin(t * 3);
            fill(0x66FF6B6B);
            c.drawCircle(29, 57, 5.5f * ch, p);
            c.drawCircle(71, 57, 5.5f * ch, p);
            float bl = blink(t, 3.4f);
            fill(0xFF2B2B2B);
            oval(c, 38, 44, 4f, 5.4f * bl);
            oval(c, 62, 44, 4f, 5.4f * bl);
            line(0xFF2B2B2B, 3.6f);
            float ry = 14f + 3f * sin(t * 2.5);
            arc(c, 33, 54 - ry, 67, 54 + ry, 25, 130);
        }

        // ---- 1: cat
        private void cat(Canvas c, float t) {
            c.translate(0, sin(t * 2.0) * 1.8f);
            float m = t % 2.6f;
            float tw = m < 0.35f ? 9f * sin(m / 0.35f * Math.PI * 2) : 0f;
            // left ear
            fill(0xFFF2A65A);
            tri(c, 24, 46, 27, 14, 47, 30);
            fill(0xFFFFB5C2);
            tri(c, 30, 39, 31, 23, 41, 31);
            // right ear (twitches)
            int s = c.save();
            c.rotate(tw, 70, 38);
            fill(0xFFF2A65A);
            tri(c, 76, 46, 73, 14, 53, 30);
            fill(0xFFFFB5C2);
            tri(c, 70, 39, 69, 23, 59, 31);
            c.restoreToCount(s);
            // head
            fill(0xFFF2A65A);
            oval(c, 50, 58, 31, 27);
            line(0xFFD9822B, 2.5f);
            c.drawLine(50, 33, 50, 41, p);
            c.drawLine(42, 34, 44, 41, p);
            c.drawLine(58, 34, 56, 41, p);
            fill(0xFFFFE3C2);
            oval(c, 50, 67, 13, 9);
            // eyes
            float bl = blink(t, 3.0f);
            float look = 1.6f * sin(t * 1.3);
            fill(0xFF7CE08A);
            oval(c, 38, 55, 5.8f, 6.6f * bl);
            oval(c, 62, 55, 5.8f, 6.6f * bl);
            fill(0xFF1B1B1B);
            oval(c, 38 + look, 55, 1.9f, 5.6f * bl);
            oval(c, 62 + look, 55, 1.9f, 5.6f * bl);
            // nose + mouth
            fill(0xFFE5566D);
            tri(c, 46.5f, 62, 53.5f, 62, 50, 66);
            line(0xFF8A4B1F, 1.8f);
            arc(c, 43.5f, 64, 50, 71, 0, 180);
            arc(c, 50, 64, 56.5f, 71, 0, 180);
            // whiskers
            float w = 1.6f * sin(t * 3);
            line(0xCCFFFFFF, 1.4f);
            c.drawLine(35, 64, 17, 60 + w, p);
            c.drawLine(35, 67, 16, 67, p);
            c.drawLine(35, 70, 17, 74 - w, p);
            c.drawLine(65, 64, 83, 60 + w, p);
            c.drawLine(65, 67, 84, 67, p);
            c.drawLine(65, 70, 83, 74 - w, p);
        }

        // ---- 2: robot
        private void robot(Canvas c, float t) {
            c.translate(0, sin(t * 2.2) * 1.5f);
            line(0xFF90A4AE, 3f);
            c.drawLine(50, 28, 50, 17, p);
            float a = 0.5f + 0.5f * sin(t * 5);
            fill(0xFFFF5252);
            p.setAlpha((int) (110 + 145 * a));
            c.drawCircle(50, 14, 4.5f, p);
            fill(0xFFFF5252);
            p.setAlpha((int) (70 * a));
            c.drawCircle(50, 14, 4.5f + 3.5f * a, p);
            fill(0xFF78909C);
            rrect(c, 15, 46, 25, 63, 3);
            rrect(c, 75, 46, 85, 63, 3);
            fill(0xFFCFD8DC);
            rrect(c, 24, 28, 76, 80, 12);
            fill(0xFF263238);
            rrect(c, 31, 38, 69, 65, 8);
            float look = 3f * sin(t * 1.8);
            float bl = blink(t, 3.8f);
            fill(0xFF4DD0E1);
            oval(c, 41 + look, 51, 5f, 5.8f * bl);
            oval(c, 59 + look, 51, 5f, 5.8f * bl);
            fill(0xCCFFFFFF);
            c.drawCircle(39.5f + look, 49, 1.5f, p);
            c.drawCircle(57.5f + look, 49, 1.5f, p);
            fill(0xFF546E7A);
            for (int i = 0; i < 4; i++) {
                float hgt = 3f + 7f * Math.abs(sin(t * 6 + i * 1.3));
                float x = 37 + i * 8.5f;
                r.set(x, 72 - hgt / 2f, x + 5, 72 + hgt / 2f);
                c.drawRect(r, p);
            }
            fill(0xFF90A4AE);
            c.drawCircle(29.5f, 33.5f, 1.7f, p);
            c.drawCircle(70.5f, 33.5f, 1.7f, p);
        }

        // ---- 3: alien
        private void alien(Canvas c, float t) {
            c.translate(0, sin(t * 2.0) * 2f);
            float sw = 9f * sin(t * 2.2);
            line(0xFF5BB84A, 2.6f);
            float la = (float) Math.toRadians(-22 + sw);
            float ra = (float) Math.toRadians(22 - sw);
            float lx = 40 + 17 * sin(la), ly = 30 - 17 * cos(la);
            float rx = 60 + 17 * sin(ra), ry = 30 - 17 * cos(ra);
            c.drawLine(40, 32, lx, ly, p);
            c.drawLine(60, 32, rx, ry, p);
            fill(0xFFFFD43B);
            c.drawCircle(lx, ly, 3.8f, p);
            c.drawCircle(rx, ry, 3.8f, p);
            fill(0xFF7ED957);
            oval(c, 50, 55, 28, 30);
            fill(0x33FFFFFF);
            oval(c, 39, 38, 7, 4);
            float bl = blink(t, 3.6f);
            fill(0xFF1B1B1B);
            int s = c.save();
            c.rotate(-24, 37, 54);
            oval(c, 37, 54, 8.5f, 11f * bl);
            c.restoreToCount(s);
            s = c.save();
            c.rotate(24, 63, 54);
            oval(c, 63, 54, 8.5f, 11f * bl);
            c.restoreToCount(s);
            fill(0xFFFFFFFF);
            c.drawCircle(34, 50, 2.2f * bl, p);
            c.drawCircle(60, 50, 2.2f * bl, p);
            line(0xFF2E6B28, 2.2f);
            arc(c, 42, 66, 58, 76, 20, 140);
        }

        // ---- 4: ghost
        private void ghost(Canvas c, float t) {
            c.translate(sin(t * 1.1) * 2f, sin(t * 2.2) * 3.5f);
            float wv = 3f * sin(t * 4);
            path.reset();
            path.moveTo(24, 76);
            path.lineTo(24, 44);
            path.cubicTo(24, 22, 76, 22, 76, 44);
            path.lineTo(76, 76);
            for (int i = 0; i < 4; i++) {
                float x0 = 76 - i * 13;
                float x1 = x0 - 13;
                float sgn = (i % 2 == 0) ? 1f : -1f;
                path.quadTo((x0 + x1) / 2f, 76 + sgn * (8 + wv * sgn), x1, 76);
            }
            path.close();
            fill(0xFFFFFFFF);
            c.drawPath(path, p);
            fill(0x14000000);
            oval(c, 62, 56, 12, 16);
            float bl = blink(t, 3.2f);
            fill(0xFF2B2B4A);
            oval(c, 41, 45, 4f, 5.5f * bl);
            oval(c, 59, 45, 4f, 5.5f * bl);
            fill(0x66FF8FA3);
            c.drawCircle(33, 53, 4f, p);
            c.drawCircle(67, 53, 4f, p);
            fill(0xFF2B2B4A);
            oval(c, 50, 57, 4.5f, 3.5f + 2f * Math.abs(sin(t * 2.5)));
        }

        // ---- 5: owl
        private void owl(Canvas c, float t) {
            c.rotate(4f * sin(t * 1.4), 50, 60);
            fill(0xFF8D6E63);
            tri(c, 26, 40, 28, 16, 44, 28);
            tri(c, 74, 40, 72, 16, 56, 28);
            fill(0xFFA1887F);
            oval(c, 50, 56, 31, 30);
            fill(0xFFD7CCC8);
            oval(c, 50, 70, 18, 15);
            line(0xFFA1887F, 1.6f);
            float[][] ch = {{42, 66}, {50, 66}, {58, 66}, {46, 73}, {54, 73}};
            for (int i = 0; i < ch.length; i++) {
                path.reset();
                path.moveTo(ch[i][0] - 3, ch[i][1] - 2);
                path.lineTo(ch[i][0], ch[i][1] + 1);
                path.lineTo(ch[i][0] + 3, ch[i][1] - 2);
                c.drawPath(path, p);
            }
            float bl = blink(t, 3.5f);
            float lx = 3f * sin(t * 0.9);
            float ly = 2f * cos(t * 1.3);
            float[] ex = {37, 63};
            for (int i = 0; i < 2; i++) {
                float cx = ex[i];
                fill(0xFFFFFFFF);
                c.drawCircle(cx, 48, 11.5f, p);
                line(0xFF6D4C41, 2f);
                c.drawCircle(cx, 48, 11.5f, p);
                fill(0xFF2B2B2B);
                c.drawCircle(cx + lx, 48 + ly, 5.2f, p);
                fill(0xFFFFFFFF);
                c.drawCircle(cx + lx - 1.6f, 48 + ly - 1.6f, 1.6f, p);
                if (bl < 0.99f) {
                    int s = c.save();
                    path.reset();
                    path.addCircle(cx, 48, 11.5f, Path.Direction.CW);
                    c.clipPath(path);
                    fill(0xFFA1887F);
                    r.set(cx - 13, 34, cx + 13, 34 + 28 * (1f - bl));
                    c.drawRect(r, p);
                    c.restoreToCount(s);
                }
            }
            fill(0xFFFFA726);
            tri(c, 45, 54, 55, 54, 50, 64);
        }

        // ---- 6: heart
        private void heartIcon(Canvas c, float t) {
            float ph = (t % 1.1f) / 1.1f;
            float beat = 0f;
            if (ph < 0.2f) {
                beat = 0.16f * sin(ph / 0.2f * Math.PI);
            } else if (ph > 0.26f && ph < 0.38f) {
                beat = 0.1f * sin((ph - 0.26f) / 0.12f * Math.PI);
            }
            // floating mini hearts
            for (int i = 0; i < 2; i++) {
                float fp = ((t * 0.5f) + i * 0.5f) % 1f;
                float x = 74 + 6 * sin(fp * 6 + i * 2);
                float y = 36 - fp * 20;
                fill(0xFFFF8FA3);
                p.setAlpha((int) (200 * (1f - fp)));
                int s = c.save();
                c.translate(x, y);
                c.scale(0.15f, 0.15f);
                c.translate(-50, -52);
                c.drawPath(heart, p);
                c.restoreToCount(s);
            }
            int s = c.save();
            c.scale(1f + beat, 1f + beat, 50, 54);
            fill(0xFFFF4D6D);
            c.drawPath(heart, p);
            fill(0x66FFFFFF);
            int s2 = c.save();
            c.rotate(-35, 33, 38);
            oval(c, 33, 38, 6, 3.6f);
            c.restoreToCount(s2);
            float bl = blink(t, 3.0f);
            fill(0xFF3B1020);
            oval(c, 41, 49, 3f, 3.6f * bl);
            oval(c, 59, 49, 3f, 3.6f * bl);
            line(0xFF3B1020, 2.4f);
            arc(c, 43, 49, 57, 62, 20, 140);
            fill(0x55FFFFFF);
            c.drawCircle(33, 56, 3.4f, p);
            c.drawCircle(67, 56, 3.4f, p);
            c.restoreToCount(s);
        }

        // ---- 7: star
        private void star(Canvas c, float t) {
            int s = c.save();
            float sc = 1f + 0.06f * sin(t * 3);
            c.rotate(8f * sin(t * 1.6), 50, 52);
            c.scale(sc, sc, 50, 52);
            path.reset();
            for (int i = 0; i < 10; i++) {
                double ang = -Math.PI / 2 + i * Math.PI / 5;
                float rad = (i % 2 == 0) ? 33f : 16f;
                float x = 50 + rad * cos(ang);
                float y = 52 + rad * sin(ang);
                if (i == 0) {
                    path.moveTo(x, y);
                } else {
                    path.lineTo(x, y);
                }
            }
            path.close();
            fill(0xFFFFCA28);
            c.drawPath(path, p);
            line(0xFFFFCA28, 6f);
            c.drawPath(path, p);
            float bl = blink(t, 3.2f);
            fill(0xFF4E342E);
            oval(c, 42, 52, 2.8f, 3.6f * bl);
            oval(c, 58, 52, 2.8f, 3.6f * bl);
            fill(0x66FF7043);
            c.drawCircle(36, 59, 3f, p);
            c.drawCircle(64, 59, 3f, p);
            line(0xFF4E342E, 2.2f);
            arc(c, 44, 53, 56, 63, 20, 140);
            c.restoreToCount(s);
            float[][] sp = {{20, 27}, {82, 35}, {77, 78}};
            for (int i = 0; i < sp.length; i++) {
                float k = Math.max(0f, sin(t * 3 + i * 2.1));
                float sz = 5f * k;
                if (sz < 0.3f) {
                    continue;
                }
                float x = sp[i][0], y = sp[i][1];
                path.reset();
                path.moveTo(x, y - sz);
                path.quadTo(x, y, x + sz, y);
                path.quadTo(x, y, x, y + sz);
                path.quadTo(x, y, x - sz, y);
                path.quadTo(x, y, x, y - sz);
                fill(0xFFFFFFFF);
                c.drawPath(path, p);
            }
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(android.graphics.ColorFilter cf) {
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}