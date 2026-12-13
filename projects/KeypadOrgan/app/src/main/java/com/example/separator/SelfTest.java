package com.example.separator;

/** Synthetic mix: center voice(880Hz) + center bass(60Hz) + left-only guitar(330) + right-only keys(523) + mild-pan(440). */
public class SelfTest {
    static double amp(short[] s, int ch, double f, int sr) {
        double c = 0, q = 0; int n = 0;
        for (int i = sr; i < s.length / 2; i++, n++) {
            double t = i / (double) sr, x = s[2 * i + ch];
            c += x * Math.cos(2 * Math.PI * f * t); q += x * Math.sin(2 * Math.PI * f * t);
        }
        return 2 * Math.sqrt(c * c + q * q) / n / 32767.0;
    }
    static String db(double v, double ref) { return String.format("%6.1f dB", 20 * Math.log10(Math.max(v, 1e-9) / ref)); }

    public static void main(String[] a) {
        int sr = 44100, n = sr * 4;
        short[] in = new short[2 * n];
        for (int i = 0; i < n; i++) {
            double t = i / (double) sr, w = 2 * Math.PI * t;
            double v = .25 * Math.sin(w * 880) + .1 * Math.sin(w * 1760), b = .3 * Math.sin(w * 60);
            double g = .3 * Math.sin(w * 330), k = .3 * Math.sin(w * 523), p = .2 * Math.sin(w * 440);
            in[2 * i] = (short) (32767 * (v + b + g + .7 * p));
            in[2 * i + 1] = (short) (32767 * (v + b + k + .3 * p));
        }
        double[] f = {880, 60, 330, 523, 440};
        String[] nm = {"voice  880 (center)", "bass    60 (center)", "guitar 330 (L only)", "keys   523 (R only)", "pan    440 (70/30)"};
        double[] ref = {.25, .3, .3, .3, .14};
        int[] chn = {0, 0, 0, 1, 0};
        double[] refR = {.25, .3, .3, .3, .14};
        short[] voc = ChannelSeparator.processAll(in, sr, ChannelSeparator.VOCALS);
        short[] mus = ChannelSeparator.processAll(in, sr, ChannelSeparator.MUSIC);
        System.out.println("component              in vocals-only   in music-only (relative to original level)");
        for (int i = 0; i < f.length; i++) {
            double r = (i == 4) ? .14 : ref[i];
            System.out.println(nm[i] + "   " + db(amp(voc, chn[i], f[i], sr), r) + "      " + db(amp(mus, chn[i], f[i], sr), r));
        }
    }
}