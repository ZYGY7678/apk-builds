package com.voicelock;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;

public class Store {
    static SharedPreferences sp(Context c) { return c.getSharedPreferences("vl", Context.MODE_PRIVATE); }

    static boolean isEnabled(Context c) { return sp(c).getBoolean("enabled", false); }
    static void setEnabled(Context c, boolean v) { sp(c).edit().putBoolean("enabled", v).commit(); }

    static int getSens(Context c) { return sp(c).getInt("sens", 25); }
    static void setSens(Context c, int v) { sp(c).edit().putInt("sens", v).commit(); }
    static double factor(Context c) { return 1.10 + getSens(c) / 100.0; }

    static boolean hasPin(Context c) { return sp(c).contains("pin_hash"); }
    static int pinLen(Context c) { return sp(c).getInt("pin_len", 0); }

    static void setPin(Context c, String pin) {
        byte[] salt = new byte[8];
        new SecureRandom().nextBytes(salt);
        sp(c).edit()
                .putString("pin_salt", Base64.encodeToString(salt, Base64.NO_WRAP))
                .putString("pin_hash", hash(salt, pin))
                .putInt("pin_len", pin.length())
                .commit();
    }

    static boolean checkPin(Context c, String pin) {
        SharedPreferences s = sp(c);
        String h = s.getString("pin_hash", null), sl = s.getString("pin_salt", null);
        if (h == null || sl == null) return false;
        return h.equals(hash(Base64.decode(sl, Base64.NO_WRAP), pin));
    }

    private static String hash(byte[] salt, String pin) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(salt);
            md.update(pin.getBytes("UTF-8"));
            return Base64.encodeToString(md.digest(), Base64.NO_WRAP);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    static void saveModel(Context c, Model m) {
        SharedPreferences.Editor e = sp(c).edit();
        for (int i = 0; i < 20; i++) e.remove("t" + i);
        e.putInt("n", m.t.size()).putInt("rate", m.rate).putFloat("mu", (float) m.mu);
        for (int i = 0; i < m.t.size(); i++) e.putString("t" + i, enc(m.t.get(i)));
        e.commit();
    }

    static Model loadModel(Context c) {
        SharedPreferences s = sp(c);
        int n = s.getInt("n", 0);
        if (n < 2) return null;
        List<float[][]> t = new ArrayList<float[][]>();
        for (int i = 0; i < n; i++) {
            String v = s.getString("t" + i, null);
            if (v == null) return null;
            t.add(dec(v));
        }
        return new Model(t, s.getInt("rate", 16000), s.getFloat("mu", 1f));
    }

    static void clearModel(Context c) {
        SharedPreferences.Editor e = sp(c).edit();
        for (int i = 0; i < 20; i++) e.remove("t" + i);
        e.remove("n").remove("rate").remove("mu").commit();
    }

    private static String enc(float[][] f) {
        int r = f.length, d = f[0].length;
        ByteBuffer b = ByteBuffer.allocate(8 + r * d * 4);
        b.putInt(r).putInt(d);
        for (float[] row : f) for (float v : row) b.putFloat(v);
        return Base64.encodeToString(b.array(), Base64.NO_WRAP);
    }

    private static float[][] dec(String s) {
        ByteBuffer b = ByteBuffer.wrap(Base64.decode(s, Base64.NO_WRAP));
        int r = b.getInt(), d = b.getInt();
        float[][] f = new float[r][d];
        for (int i = 0; i < r; i++) for (int j = 0; j < d; j++) f[i][j] = b.getFloat();
        return f;
    }
}