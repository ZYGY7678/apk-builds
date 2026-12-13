package com.nokia.snake;

import android.content.Context;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Handler;

public class SoundManager {

    private boolean soundEnabled;

    public SoundManager(Context context) {
        soundEnabled = GameSettings.isSoundOn(context);
    }

    public void playEat() {
        if (!soundEnabled) return;
        playTone(ToneGenerator.TONE_PROP_BEEP, 80, 200);
    }

    public void playGameOver() {
        if (!soundEnabled) return;
        playTone(ToneGenerator.TONE_PROP_NACK, 300, 500);
    }

    private void playTone(final int tone, final int durationMs, final long releaseDelayMs) {
        try {
            final ToneGenerator tg = new ToneGenerator(AudioManager.STREAM_MUSIC, 60);
            tg.startTone(tone, durationMs);
            new Handler().postDelayed(new Runnable() {
                @Override
                public void run() {
                    try { tg.release(); } catch (Exception ignored) {}
                }
            }, releaseDelayMs);
        } catch (Exception ignored) {}
    }

    public void setSoundEnabled(boolean enabled) {
        this.soundEnabled = enabled;
    }

    public void release() {
        // nothing persistent to release
    }
}
