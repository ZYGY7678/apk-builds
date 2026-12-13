package com.chordengine;

import android.content.Context;
import android.net.Uri;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtSession;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.Collections;
import java.util.List;

/**
 * On-device chord recognition.
 * Usage:
 *   try (ChordEngine e = new ChordEngine(context, ChordEngine.Model.CHORDNET_2E1D)) {
 *       List<ChordSegment> chords = e.analyzeFile(context, uri, progress -> {});
 *   }
 * Call from a background thread.
 */
public final class ChordEngine implements AutoCloseable {
    public enum Model {
        /** BTC (ChordMini weights), 13 MB, slightly heavier. */
        BTC("btc_chordmini.onnx", false),
        /** ChordNet 2E1D, 9.6 MB, lighter and faster; uses time smoothing. */
        CHORDNET_2E1D("chordnet_2e1d.onnx", true);
        final String asset; final boolean smooth;
        Model(String a, boolean s) { asset = a; smooth = s; }
    }
    public interface Progress { void onProgress(float fraction); }

    private static final String INPUT = "log_cqt";
    private final OrtEnvironment env = OrtEnvironment.getEnvironment();
    private final OrtSession session;
    private final CqtExtractor cqt;
    private final String[] labels;
    private final boolean smooth;

    public ChordEngine(Context ctx, Model model) throws Exception {
        smooth = model.smooth;
        try (InputStream in = ctx.getAssets().open(model.asset)) {
            OrtSession.SessionOptions opt = new OrtSession.SessionOptions();
            opt.setIntraOpNumThreads(Math.max(2, Runtime.getRuntime().availableProcessors() / 2));
            session = env.createSession(readAll(in), opt);
        }
        try (InputStream in = ctx.getAssets().open("cqt_kernel.bin")) { cqt = new CqtExtractor(in); }
        try (BufferedReader r = new BufferedReader(new InputStreamReader(ctx.getAssets().open("chord_labels.txt")))) {
            labels = r.lines().toArray(String[]::new);
        }
    }

    public List<ChordSegment> analyzeFile(Context ctx, Uri uri, Progress p) throws Exception {
        return analyze(AudioDecoder.decodeMono22050(ctx, uri), p);
    }

    /** @param pcm mono float samples at 22050 Hz */
    public List<ChordSegment> analyze(float[] pcm, Progress p) throws Exception {
        if (p != null) p.onProgress(0.05f);
        float[][] feat = cqt.compute(pcm, Math.max(2, Runtime.getRuntime().availableProcessors()));
        if (p != null) p.onProgress(0.4f);
        int frames = feat.length, win = Decoder.WINDOW, nWin = (frames + win - 1) / win;
        float[][][] logits = new float[nWin][][];
        final int batch = 8;
        for (int w0 = 0; w0 < nWin; w0 += batch) {
            int b = Math.min(batch, nWin - w0);
            float[][][] in = new float[b][win][CqtExtractor.BINS];       // zero-padded tail like the Python reference
            for (int i = 0; i < b; i++)
                for (int t = 0; t < win; t++) {
                    int f = (w0 + i) * win + t;
                    if (f < frames) in[i][t] = feat[f];
                }
            try (OnnxTensor tensor = OnnxTensor.createTensor(env, in);
                 OrtSession.Result res = session.run(Collections.singletonMap(INPUT, tensor))) {
                float[][][] out = (float[][][]) res.get(0).getValue();
                for (int i = 0; i < b; i++) logits[w0 + i] = out[i];
            }
            if (p != null) p.onProgress(0.4f + 0.6f * (w0 + b) / nWin);
        }
        int[] idx = Decoder.argmaxFrames(logits, frames, smooth);
        return Decoder.toSegments(idx, labels, (double) CqtExtractor.HOP / CqtExtractor.SAMPLE_RATE, 3);
    }

    @Override public void close() throws Exception { session.close(); }

    private static byte[] readAll(InputStream in) throws java.io.IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream(1 << 20);
        byte[] buf = new byte[1 << 16]; int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        return bo.toByteArray();
    }
}