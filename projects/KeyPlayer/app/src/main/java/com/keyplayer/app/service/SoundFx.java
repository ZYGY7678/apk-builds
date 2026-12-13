package com.keyplayer.app.service;

import android.content.Context;
import android.media.MediaPlayer;
import android.media.audiofx.BassBoost;
import android.media.audiofx.Equalizer;
import android.media.audiofx.LoudnessEnhancer;
import android.media.audiofx.Virtualizer;

import com.keyplayer.app.data.Prefs;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * שלב 13: אפקטי שמע (אקולייזר, בס, וירטואלייזר, לאודנס). כל קריאה בתהליכון הראשי.
 * המנוע קורא attach(mp) לכל MediaPlayer חדש ו-detach(mp) לפני שחרור. האפקטים נוצרים רק כשהאקולייזר פעיל.
 * מה שהמכשיר לא תומך בו פשוט לא נוצר (אין קריסה), והמסך מציג \"לא נתמך\".
 */
public final class SoundFx {
    private static SoundFx instance;

    public static synchronized SoundFx get(Context c) {
        if (instance == null) instance = new SoundFx(c.getApplicationContext());
        return instance;
    }

    /** מצבים מוגדרים מראש: 5 נקודות עוגן (-1..1) שמתפרשות על מספר הלהקות של המכשיר. */
    public static final String[] PRESET_NAMES = {"שטוח", "בס", "גבהים", "קול", "רוק", "פופ", "ג'אז", "קלאסי"};
    private static final float[][] PRESET_ANCHORS = {
            {0f, 0f, 0f, 0f, 0f},
            {1f, 0.7f, 0f, 0f, 0f},
            {0f, 0f, 0f, 0.7f, 1f},
            {-0.4f, 0f, 0.7f, 0.5f, -0.2f},
            {0.8f, 0.4f, -0.4f, 0.4f, 0.8f},
            {-0.3f, 0.5f, 0.7f, 0.3f, -0.4f},
            {0.5f, 0.3f, -0.3f, 0.3f, 0.6f},
            {0.6f, 0.3f, -0.2f, 0.2f, 0.5f}
    };

    private static final class Fx {
        Equalizer eq;
        BassBoost bass;
        Virtualizer virt;
        LoudnessEnhancer loud;
        int session;

        void release() {
            try { if (eq != null) eq.release(); } catch (Throwable ignored) {}
            try { if (bass != null) bass.release(); } catch (Throwable ignored) {}
            try { if (virt != null) virt.release(); } catch (Throwable ignored) {}
            try { if (loud != null) loud.release(); } catch (Throwable ignored) {}
            eq = null;
            bass = null;
            virt = null;
            loud = null;
        }
    }

    private final Context app;
    private final HashMap<MediaPlayer, Fx> live = new HashMap<MediaPlayer, Fx>();

    private boolean probed;
    private boolean eqOk, bassOk, virtOk, loudOk;
    private int bands, minLevel, maxLevel;
    private int[] centerHz = new int[0];

    private SoundFx(Context app) {
        this.app = app;
    }

    // ---------------------------------------------------------------- יכולות המכשיר

    private void probe() {
        if (probed) return;
        probed = true;
        MediaPlayer mp = null;
        try {
            mp = new MediaPlayer();
            int sid = mp.getAudioSessionId();
            Equalizer e = null;
            try {
                e = new Equalizer(0, sid);
                bands = e.getNumberOfBands();
                short[] r = e.getBandLevelRange();
                minLevel = r[0];
                maxLevel = r[1];
                centerHz = new int[bands];
                for (int i = 0; i < bands; i++) centerHz[i] = e.getCenterFreq((short) i) / 1000;
                eqOk = bands > 0 && maxLevel > minLevel;
            } catch (Throwable t) {
                eqOk = false;
            } finally {
                try { if (e != null) e.release(); } catch (Throwable ignored) {}
            }
            BassBoost b = null;
            try {
                b = new BassBoost(0, sid);
                bassOk = b.getStrengthSupported();
            } catch (Throwable t) {
                bassOk = false;
            } finally {
                try { if (b != null) b.release(); } catch (Throwable ignored) {}
            }
            Virtualizer v = null;
            try {
                v = new Virtualizer(0, sid);
                virtOk = v.getStrengthSupported();
            } catch (Throwable t) {
                virtOk = false;
            } finally {
                try { if (v != null) v.release(); } catch (Throwable ignored) {}
            }
            LoudnessEnhancer l = null;
            try {
                l = new LoudnessEnhancer(sid);
                loudOk = true;
            } catch (Throwable t) {
                loudOk = false;
            } finally {
                try { if (l != null) l.release(); } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {
        } finally {
            try { if (mp != null) mp.release(); } catch (Throwable ignored) {}
        }
    }

    public boolean eqSupported() { probe(); return eqOk; }
    public boolean bassSupported() { probe(); return bassOk; }
    public boolean virtSupported() { probe(); return virtOk; }
    public boolean loudSupported() { probe(); return loudOk; }
    public int bandCount() { probe(); return eqOk ? bands : 0; }
    public int minLevel() { probe(); return minLevel; }
    public int maxLevel() { probe(); return maxLevel; }

    public String bandLabel(int i) {
        probe();
        if (i < 0 || i >= centerHz.length) return "";
        int hz = centerHz[i];
        if (hz >= 1000) {
            float k = hz / 1000f;
            return (k == (int) k ? String.valueOf((int) k) : String.format(java.util.Locale.US, "%.1f", k)) + " kHz";
        }
        return hz + " Hz";
    }

    // ---------------------------------------------------------------- הגדרות שמורות

    public boolean isOn() { return Prefs.fxOn(app); }

    public void setOn(boolean on) {
        Prefs.setFxOn(app, on);
        applyAll();
    }

    public int preset() { return Prefs.fxPreset(app); }

    public String presetName() {
        int p = preset();
        return p >= 0 && p < PRESET_NAMES.length ? PRESET_NAMES[p] : "מותאם אישית";
    }

    public int bandLevel(int i) {
        probe();
        String s = Prefs.fxBands(app);
        if (s.length() > 0) {
            String[] parts = s.split(",");
            if (parts.length == bands && i >= 0 && i < parts.length) {
                try {
                    return clamp(Integer.parseInt(parts[i].trim()));
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return 0;
    }

    private void saveBands(int[] levels) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < levels.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(levels[i]);
        }
        Prefs.setFxBands(app, sb.toString());
    }

    public void setBandLevel(int i, int mb) {
        probe();
        if (i < 0 || i >= bands) return;
        int[] lv = new int[bands];
        for (int k = 0; k < bands; k++) lv[k] = bandLevel(k);
        lv[i] = clamp(mb);
        saveBands(lv);
        Prefs.setFxPreset(app, -1);
        applyAll();
    }

    public void applyPreset(int p) {
        probe();
        if (p < 0 || p >= PRESET_NAMES.length || bands <= 0) return;
        float[] a = PRESET_ANCHORS[p];
        int[] lv = new int[bands];
        for (int i = 0; i < bands; i++) {
            float t = bands == 1 ? 0f : (i * 4f) / (bands - 1);
            int lo = (int) Math.floor(t);
            if (lo >= 4) lo = 3;
            float frac = t - lo;
            float v = a[lo] * (1f - frac) + a[lo + 1] * frac;
            int mb = Math.round(v * 0.6f * maxLevel / 100f) * 100;
            lv[i] = clamp(mb);
        }
        saveBands(lv);
        Prefs.setFxPreset(app, p);
        applyAll();
    }

    public int bass() { return Prefs.fxBass(app); }
    public int virt() { return Prefs.fxVirt(app); }
    public int loud() { return Prefs.fxLoud(app); }

    public void setBass(int v) { Prefs.setFxBass(app, Math.max(0, Math.min(1000, v))); applyAll(); }
    public void setVirt(int v) { Prefs.setFxVirt(app, Math.max(0, Math.min(1000, v))); applyAll(); }
    public void setLoud(int v) { Prefs.setFxLoud(app, Math.max(0, Math.min(1000, v))); applyAll(); }

    /** איפוס לשטוח, בלי בס/וירטואלייזר/לאודנס. */
    public void reset() {
        probe();
        Prefs.setFxBass(app, 0);
        Prefs.setFxVirt(app, 0);
        Prefs.setFxLoud(app, 0);
        if (bands > 0) applyPreset(0);
        else applyAll();
    }

    private int clamp(int mb) {
        return Math.max(minLevel, Math.min(maxLevel, mb));
    }

    // ---------------------------------------------------------------- חיבור לשחקנים

    /** נקרא ע\"י המנוע לכל MediaPlayer חדש (לפני setDataSource). */
    public void attach(MediaPlayer mp) {
        try {
            Fx fx = new Fx();
            fx.session = mp.getAudioSessionId();
            live.put(mp, fx);
            if (isOn()) build(fx);
        } catch (Throwable ignored) {
        }
    }

    /** נקרא ע\"י המנוע לפני שחרור MediaPlayer. */
    public void detach(MediaPlayer mp) {
        Fx fx = live.remove(mp);
        if (fx != null) fx.release();
    }

    private void build(Fx fx) {
        probe();
        if (fx.session == 0) return;
        if (eqOk && fx.eq == null) {
            try { fx.eq = new Equalizer(0, fx.session); } catch (Throwable ignored) {}
        }
        if (bassOk && fx.bass == null) {
            try { fx.bass = new BassBoost(0, fx.session); } catch (Throwable ignored) {}
        }
        if (virtOk && fx.virt == null) {
            try { fx.virt = new Virtualizer(0, fx.session); } catch (Throwable ignored) {}
        }
        if (loudOk && fx.loud == null) {
            try { fx.loud = new LoudnessEnhancer(fx.session); } catch (Throwable ignored) {}
        }
        push(fx);
    }

    private void push(Fx fx) {
        if (fx.eq != null) {
            try {
                for (int i = 0; i < bands; i++) fx.eq.setBandLevel((short) i, (short) bandLevel(i));
                fx.eq.setEnabled(true);
            } catch (Throwable ignored) {}
        }
        if (fx.bass != null) {
            try {
                fx.bass.setStrength((short) bass());
                fx.bass.setEnabled(bass() > 0);
            } catch (Throwable ignored) {}
        }
        if (fx.virt != null) {
            try {
                fx.virt.setStrength((short) virt());
                fx.virt.setEnabled(virt() > 0);
            } catch (Throwable ignored) {}
        }
        if (fx.loud != null) {
            try {
                fx.loud.setTargetGain(loud());
                fx.loud.setEnabled(loud() > 0);
            } catch (Throwable ignored) {}
        }
    }

    /** מחיל את ההגדרות על כל השחקנים החיים (יוצר/משחרר אפקטים לפי מתג ההפעלה). */
    private void applyAll() {
        boolean on = isOn();
        ArrayList<Map.Entry<MediaPlayer, Fx>> entries =
                new ArrayList<Map.Entry<MediaPlayer, Fx>>(live.entrySet());
        for (Map.Entry<MediaPlayer, Fx> e : entries) {
            Fx fx = e.getValue();
            if (on) build(fx);
            else fx.release();
        }
    }
}