package com.keyplayer.app.ui.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.keyplayer.app.service.PlaybackEngine;
import com.keyplayer.app.ui.Theme;
import com.keyplayer.app.util.Dp;
import com.keyplayer.app.util.KeyAction;

import java.io.FileInputStream;

/**
 * מסך חיתוך מלא: פס זמן לכל השיר, פס מוגדל סביב הנקודה הפעילה לדיוק, האזנה לקטע ולקצוות.
 *   ← →  או 4 6   הזזת הנקודה הפעילה בצעד הנוכחי
 *   7 / 9           הזזה מהירה (פי 10 מהצעד)
 *   ↑ / ↓           צעד גדול / קטן (10 שנ' ... 0.1 שנ')
 *   OK              החלפה בין נקודת התחלה לנקודת סיום
 *   5               האזנה לכל הקטע (שוב = עצירה)
 *   1 / 3           האזנה ל-3 שניות מההתחלה / לפני הסיום
 *   אפשרויות        גזור          Back  סגירה
 */
public class CutterView extends FrameLayout {
    public interface Listener {
        void onCut(long startMs, long endMs);

        void onDismiss();
    }

    private static final long[] STEPS = {10000, 5000, 1000, 500, 100};
    private static final long EDGE_MS = 3000;

    private final Listener listener;
    private final long dur;
    private long a, b;
    private int active = 0;          // 0 = התחלה, 1 = סוף
    private int stepIdx = 2;
    private long playPos = -1;
    private MediaPlayer mp;
    private long playEnd;
    private boolean resumeEngine;
    private boolean dismissed;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (mp == null) return;
            try {
                playPos = mp.getCurrentPosition();
            } catch (RuntimeException e) {
                stopPlay();
                return;
            }
            if (playPos >= playEnd) {
                stopPlay();
                return;
            }
            refresh();
            h.postDelayed(this, 80);
        }
    };

    private final TextView title, info, hint;
    private final BarView full, zoom;

    public static CutterView show(ViewGroup host, String name, String path, long durationMs, Listener l) {
        CutterView v = new CutterView(host.getContext(), name, path, durationMs, l);
        host.addView(v, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return v;
    }

    private final String path;

    private CutterView(Context c, String name, String path, long durationMs, Listener l) {
        super(c);
        this.listener = l;
        this.path = path;
        this.dur = Math.max(1000, durationMs);
        this.a = 0;
        this.b = dur;
        setBackgroundColor(Theme.bg);
        setClickable(true);

        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(Dp.px(6), Dp.px(4), Dp.px(6), Dp.px(4));
        addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        title = text(c, "חותך אודיו \u00B7 " + name, 13, Theme.text);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        col.addView(title);

        info = text(c, "", 14, Theme.accent);
        info.setGravity(Gravity.CENTER_HORIZONTAL);
        info.setPadding(0, Dp.px(6), 0, Dp.px(6));
        col.addView(info);

        col.addView(text(c, "כל השיר", 11, Theme.dim));
        full = new BarView(c, false);
        col.addView(full, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Dp.px(44)));

        TextView z = text(c, "תצוגה מוגדלת סביב הנקודה הפעילה", 11, Theme.dim);
        z.setPadding(0, Dp.px(8), 0, 0);
        col.addView(z);
        zoom = new BarView(c, true);
        col.addView(zoom, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Dp.px(64)));

        hint = text(c, "\u2190\u2192 הזז \u00B7 \u2191\u2193 צעד \u00B7 OK התחלה/סוף\n5 האזן לקטע \u00B7 1/3 האזן לקצוות \u00B7 7/9 מהיר\nאפשרויות = גזור", 11, Theme.dim);
        hint.setPadding(0, Dp.px(8), 0, 0);
        col.addView(hint);

        refresh();
    }

    private TextView text(Context c, String s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    static String fmt(long ms) {
        long t = Math.max(0, ms) / 100;      // עשיריות שנייה
        long s = t / 10;
        long m = s / 60;
        return m + ":" + (s % 60 < 10 ? "0" : "") + (s % 60) + "." + (t % 10);
    }

    private long step() { return STEPS[stepIdx]; }

    private void refresh() {
        String st = step() >= 1000 ? (step() / 1000) + " שנ'" : (step() / 1000.0) + " שנ'";
        info.setText((active == 0 ? "\u25B6 " : "") + "התחלה " + fmt(a)
                + "    " + (active == 1 ? "\u25B6 " : "") + "סוף " + fmt(b)
                + "\nאורך " + fmt(b - a) + "  \u00B7  צעד " + st);
        full.invalidate();
        zoom.invalidate();
    }

    private void move(long delta) {
        stopPlay();
        if (active == 0) a = Math.max(0, Math.min(b - 100, a + delta));
        else b = Math.max(a + 100, Math.min(dur, b + delta));
        refresh();
    }

    // ---------------------------------------------------------------- האזנה

    private void playRange(long from, long to) {
        boolean again = mp != null;
        stopPlay();
        if (again && from == a && to == b) return;   // 5 שוב = עצירה
        PlaybackEngine eng = PlaybackEngine.get(getContext());
        FileInputStream in = null;
        MediaPlayer p = new MediaPlayer();
        try {
            in = new FileInputStream(path);
            p.setAudioStreamType(AudioManager.STREAM_MUSIC);
            p.setDataSource(in.getFD());
            p.prepare();
            p.seekTo((int) Math.max(0, from));
            resumeEngine = eng.isPlaying();
            if (resumeEngine) eng.pause();
            p.start();
            mp = p;
            playEnd = to;
            playPos = from;
            h.postDelayed(tick, 80);
        } catch (Exception e) {
            try {
                p.release();
            } catch (RuntimeException ignored) {
            }
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (java.io.IOException ignored) {
                }
            }
        }
        refresh();
    }

    private void stopPlay() {
        h.removeCallbacks(tick);
        MediaPlayer p = mp;
        mp = null;
        playPos = -1;
        if (p != null) {
            try {
                p.stop();
            } catch (RuntimeException ignored) {
            }
            try {
                p.release();
            } catch (RuntimeException ignored) {
            }
            if (resumeEngine) PlaybackEngine.get(getContext()).play();
            resumeEngine = false;
        }
        full.invalidate();
        zoom.invalidate();
    }

    // ---------------------------------------------------------------- מקשים

    public void onAction(KeyAction k) {
        switch (k) {
            case LEFT:
            case PREVIOUS:
                move(-step());
                break;
            case RIGHT:
            case NEXT:
                move(step());
                break;
            case SEEK_BACK:
                move(-step() * 10);
                break;
            case SEEK_FORWARD:
                move(step() * 10);
                break;
            case UP:
                if (stepIdx > 0) stepIdx--;
                refresh();
                break;
            case DOWN:
                if (stepIdx < STEPS.length - 1) stepIdx++;
                refresh();
                break;
            case OK:
                active = 1 - active;
                refresh();
                break;
            case PLAY_PAUSE:
                playRange(a, b);
                break;
            case FAVORITE:
                playRange(a, Math.min(b, a + EDGE_MS));
                break;
            case ADD_TO_PLAYLIST:
                playRange(Math.max(a, b - EDGE_MS), b);
                break;
            case OPTIONS:
                stopPlay();
                listener.onCut(a, b);
                dismiss();
                return;
            case BACK:
                dismiss();
                return;
            default:
                break;
        }
    }

    public void dismiss() {
        if (dismissed) return;
        dismissed = true;
        stopPlay();
        ViewParent p = getParent();
        if (p instanceof ViewGroup) ((ViewGroup) p).removeView(this);
        listener.onDismiss();
    }

    // ---------------------------------------------------------------- ציור הפסים

    private final class BarView extends View {
        private final boolean zoomed;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();

        BarView(Context c, boolean zoomed) {
            super(c);
            this.zoomed = zoomed;
        }

        @Override
        protected void onDraw(Canvas cv) {
            float w = getWidth(), hgt = getHeight();
            if (w <= 0) return;
            long from = 0, to = dur;
            if (zoomed) {
                long span = Math.max(4000, step() * 12);
                long c = active == 0 ? a : b;
                from = c - span / 2;
                to = c + span / 2;
                if (from < 0) {
                    to -= from;
                    from = 0;
                }
                if (to > dur) {
                    from = Math.max(0, from - (to - dur));
                    to = dur;
                }
            }
            double k = w / (double) Math.max(1, to - from);

            p.setStyle(Paint.Style.FILL);
            p.setColor(Theme.surface);
            r.set(0, hgt * 0.25f, w, hgt * 0.75f);
            cv.drawRoundRect(r, Dp.px(4), Dp.px(4), p);

            float xa = (float) ((a - from) * k), xb = (float) ((b - from) * k);
            p.setColor(Theme.accent);
            p.setAlpha(110);
            r.set(Math.max(0, xa), hgt * 0.25f, Math.min(w, xb), hgt * 0.75f);
            if (r.right > r.left) cv.drawRect(r, p);
            p.setAlpha(255);

            if (zoomed) {
                long tick = (to - from) <= 6000 ? 100 : ((to - from) <= 30000 ? 500 : 1000);
                p.setColor(Theme.dim);
                p.setStrokeWidth(1);
                for (long t = (from / tick) * tick; t <= to; t += tick) {
                    if (t < from) continue;
                    float x = (float) ((t - from) * k);
                    boolean major = t % 1000 == 0;
                    cv.drawLine(x, hgt * (major ? 0.25f : 0.4f), x, hgt * (major ? 0.75f : 0.6f), p);
                }
            }

            drawHandle(cv, xa, active == 0, w, hgt);
            drawHandle(cv, xb, active == 1, w, hgt);

            if (playPos >= 0) {
                float x = (float) ((playPos - from) * k);
                p.setColor(Theme.text);
                p.setStrokeWidth(Dp.px(2));
                cv.drawLine(x, 0, x, hgt, p);
            }
        }

        private void drawHandle(Canvas cv, float x, boolean on, float w, float hgt) {
            if (x < -2 || x > w + 2) return;
            p.setColor(on ? Theme.accent : Theme.text);
            p.setStrokeWidth(Dp.px(on ? 3 : 2));
            cv.drawLine(x, 0, x, hgt, p);
            if (on) cv.drawCircle(x, hgt * 0.5f, Dp.px(5), p);
        }
    }
}
