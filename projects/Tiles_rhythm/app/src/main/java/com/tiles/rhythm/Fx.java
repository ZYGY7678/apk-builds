package com.tiles.rhythm;

import android.graphics.Path;

/** Small drawing helpers shared by the menu and the game. */
final class Fx {
    private Fx() {
    }

    static void star(Path path, float cx, float cy, float r) {
        path.reset();
        for (int i = 0; i < 10; i++) {
            double a = -Math.PI / 2 + i * Math.PI / 5;
            float rr = (i % 2 == 0) ? r : r * 0.42f;
            float x = (float) (cx + Math.cos(a) * rr);
            float y = (float) (cy + Math.sin(a) * rr);
            if (i == 0) path.moveTo(x, y);
            else path.lineTo(x, y);
        }
        path.close();
    }

    /** Multiplies the alpha channel of a color by a (0..1). */
    static int alpha(int color, float a) {
        if (a < 0) a = 0;
        if (a > 1) a = 1;
        int al = (int) (((color >>> 24) & 0xFF) * a);
        return (al << 24) | (color & 0xFFFFFF);
    }

    static int mix(int a, int b, float t) {
        if (t < 0) t = 0;
        if (t > 1) t = 1;
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        int r = (int) (ar + (br - ar) * t);
        int g = (int) (ag + (bg - ag) * t);
        int bl = (int) (ab + (bb - ab) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }
}