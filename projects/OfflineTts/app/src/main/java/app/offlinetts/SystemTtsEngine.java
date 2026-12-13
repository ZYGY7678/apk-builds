package app.offlinetts;

import android.content.Context;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;

/** Reads with whatever speech engine is installed on the phone. Works with no extra libraries. */
public class SystemTtsEngine implements ReaderEngine {

    private TextToSpeech tts;
    private boolean ttsUp = false;
    private Listener listener;
    private boolean initDone = false;
    private boolean ok = false;
    private String message = "";
    private Locale locale;
    private float speed = 1f;

    private List<String> sentences;
    private int current;
    private boolean active;
    private int gen;

    public SystemTtsEngine(Context ctx, Locale locale) {
        this.locale = locale;
        tts = new TextToSpeech(ctx.getApplicationContext(), new TextToSpeech.OnInitListener() {
            @Override
            public void onInit(int status) {
                handleInit(status);
            }
        });
    }

    private void handleInit(int status) {
        if (status != TextToSpeech.SUCCESS) {
            finishInit(false, "מנוע הדיבור של המערכת לא עלה");
            return;
        }
        ttsUp = true;
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override
            public void onStart(String utteranceId) {
            }

            @Override
            public void onDone(String utteranceId) {
                onUtteranceEnd(utteranceId);
            }

            @Override
            public void onError(String utteranceId) {
                onUtteranceEnd(utteranceId);
            }
        });
        applyLanguage();
    }

    private void applyLanguage() {
        int r = tts.setLanguage(locale);
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
            finishInit(false, "אין קול זמין לשפה הזו במערכת. התקן מנוע דיבור או הורד נתוני קול דרך 'הגדרות דיבור'");
        } else {
            tts.setSpeechRate(speed);
            finishInit(true, "מוכן");
        }
    }

    private void finishInit(boolean ok, String msg) {
        this.initDone = true;
        this.ok = ok;
        this.message = msg;
        Listener l = listener;
        if (l != null) l.onReady(ok, msg);
    }

    @Override
    public void setListener(Listener l) {
        listener = l;
        if (initDone && l != null) l.onReady(ok, message);
    }

    @Override
    public void setLanguage(Locale l) {
        locale = l;
        stop();
        if (ttsUp) applyLanguage();
    }

    @Override
    public void setSpeed(float s) {
        speed = s;
        if (ttsUp) tts.setSpeechRate(s);
    }

    @Override
    public synchronized void speak(List<String> s, int startIndex) {
        if (!ttsUp) return;
        sentences = s;
        current = startIndex;
        gen++;
        active = true;
        speakCurrent();
    }

    private void speakCurrent() {
        List<String> s = sentences;
        Listener l = listener;
        if (!active || s == null || current >= s.size()) {
            boolean was = active;
            active = false;
            if (was && l != null) l.onFinished();
            return;
        }
        int idx = current;
        if (l != null) l.onSentenceStart(idx);
        HashMap<String, String> params = new HashMap<String, String>();
        params.put(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, gen + ":" + idx);
        int r = tts.speak(s.get(idx), TextToSpeech.QUEUE_FLUSH, params);
        if (r != TextToSpeech.SUCCESS) {
            active = false;
            if (l != null) l.onError("הדיבור נכשל");
        }
    }

    private synchronized void onUtteranceEnd(String id) {
        if (!active || id == null) return;
        int colon = id.indexOf(':');
        if (colon < 0) return;
        int g;
        int idx;
        try {
            g = Integer.parseInt(id.substring(0, colon));
            idx = Integer.parseInt(id.substring(colon + 1));
        } catch (NumberFormatException e) {
            return;
        }
        if (g != gen || idx != current) return;
        current = idx + 1;
        speakCurrent();
    }

    @Override
    public synchronized void stop() {
        active = false;
        gen++;
        if (ttsUp) tts.stop();
    }

    @Override
    public void shutdown() {
        stop();
        if (tts != null) {
            tts.shutdown();
            tts = null;
        }
        ttsUp = false;
    }
}
