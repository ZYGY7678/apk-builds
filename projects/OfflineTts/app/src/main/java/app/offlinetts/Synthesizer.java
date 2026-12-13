package app.offlinetts;

/**
 * A neural voice model. Stage 2 implements this interface (Piper / sherpa-onnx or similar)
 * and plugs into NeuralEngine. Calls are serialized by the engine.
 */
public interface Synthesizer {

    /** Sample rate of the PCM returned by synthesize(), e.g. 22050. */
    int sampleRate();

    /** Returns mono 16-bit PCM for one sentence. speed: 1.0 = normal. */
    short[] synthesize(String sentence, float speed) throws Exception;

    void release();
}
