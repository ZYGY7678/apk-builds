package app.offlinetts;

import java.util.List;
import java.util.Locale;

/** A reading engine. System TTS and the neural engine both implement this. */
public interface ReaderEngine {

    /** Callbacks may arrive on any thread. */
    interface Listener {
        void onReady(boolean ok, String message);
        void onSentenceStart(int index);
        void onFinished();
        void onError(String message);
    }

    void setListener(Listener listener);

    void setLanguage(Locale locale);

    void setSpeed(float speed);

    /** Reads sentences from startIndex to the end. Stops anything already playing. */
    void speak(List<String> sentences, int startIndex);

    void stop();

    void shutdown();
}
