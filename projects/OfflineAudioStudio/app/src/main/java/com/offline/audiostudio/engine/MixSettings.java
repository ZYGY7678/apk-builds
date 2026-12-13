package com.offline.audiostudio.engine;

/** כל הגדרות המיקס החי. נקרא ע"י מנוע הניגון בכל באפר – כל שינוי נשמע מיד. */
public final class MixSettings {
    public static final String[] STEM_NAMES = {"שירה", "ליווי והרמוניה", "בס", "תופים וקצב"};

    public final float[] gain = {1f, 1f, 1f, 1f};
    public final boolean[] mute = new boolean[4];
    public final boolean[] solo = new boolean[4];

    public volatile int semitones = 0;
    public volatile int cents = 0;
    public volatile float tempo = 1f;

    public volatile float eqLow, eqMid, eqHigh;
    public volatile int eqVersion;

    public volatile boolean reverbOn;
    public volatile float reverbAmount = 0.3f, roomSize = 0.5f;

    public volatile boolean delayOn;
    public volatile float delayMs = 300f, delayFeedback = 0.3f, delayMix = 0.25f;

    public volatile boolean limiterOn = true;
    public volatile float masterGain = 1f;

    public volatile boolean metronomeOn;
    public volatile int bpm = 100;
    public volatile float metronomeVolume = 0.6f;
    public volatile boolean countIn = true;

    public volatile float overdubGain = 1f;
    public volatile boolean overdubMute;
    public volatile int latencyMs = 120;

    public volatile boolean loopOn;
    public volatile int loopA = -1, loopB = -1;

    public double pitchFactor() {
        return Math.pow(2.0, (semitones + cents / 100.0) / 12.0);
    }

    /** עוצמה אפקטיבית לכל ערוץ בהתחשב בהשתקה ובבידוד. */
    public void effectiveGains(float[] out) {
        boolean anySolo = solo[0] || solo[1] || solo[2] || solo[3];
        for (int i = 0; i < 4; i++) {
            if (anySolo) out[i] = solo[i] ? gain[i] : 0f;
            else out[i] = mute[i] ? 0f : gain[i];
        }
    }

    public boolean loopValid() { return loopA >= 0 && loopB > loopA + 441; }

    public void touchEq() { eqVersion++; }

    /** עותק עצמאי (לייצוא עם בחירת ערוצים בלי לשנות את המיקס החי). */
    public MixSettings copy() {
        MixSettings m = new MixSettings();
        System.arraycopy(gain, 0, m.gain, 0, 4);
        System.arraycopy(mute, 0, m.mute, 0, 4);
        System.arraycopy(solo, 0, m.solo, 0, 4);
        m.semitones = semitones; m.cents = cents; m.tempo = tempo;
        m.eqLow = eqLow; m.eqMid = eqMid; m.eqHigh = eqHigh; m.eqVersion = eqVersion;
        m.reverbOn = reverbOn; m.reverbAmount = reverbAmount; m.roomSize = roomSize;
        m.delayOn = delayOn; m.delayMs = delayMs; m.delayFeedback = delayFeedback; m.delayMix = delayMix;
        m.limiterOn = limiterOn; m.masterGain = masterGain;
        m.overdubGain = overdubGain; m.overdubMute = overdubMute;
        return m;
    }
}
