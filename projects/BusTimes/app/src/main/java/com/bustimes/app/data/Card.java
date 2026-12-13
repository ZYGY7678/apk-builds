package com.bustimes.app.data;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;

/** Random-access reader for the sectioned binary data files (bus.dat = "ILBS", israel.map = "ILMP"). */
public final class Card {
    public final String path;
    private RandomAccessFile raf;
    public int size;
    /** Section offsets / lengths, indexed by section id (0..15). */
    public final int[] sOff = new int[16];
    public final int[] sLen = new int[16];

    public Card(String path, String magic) throws IOException {
        this.path = path;
        File f = new File(path);
        if (!f.isFile()) throw new IOException("missing");
        raf = new RandomAccessFile(f, "r");
        long len = raf.length();
        size = (int) Math.min(len, 2147483000L);
        byte[] h = read(0, 8);
        for (int i = 0; i < 4; i++) {
            if (h[i] != magic.charAt(i)) {
                close();
                throw new IOException("bad file");
            }
        }
        int n = u16(h, 6);
        byte[] t = read(8, n * 9);
        for (int i = 0; i < n; i++) {
            int id = t[i * 9] & 255;
            if (id < 16) {
                sOff[id] = s32(t, i * 9 + 1);
                sLen[id] = s32(t, i * 9 + 5);
            }
        }
    }

    public synchronized byte[] read(int off, int len) throws IOException {
        if (len < 0) throw new IOException("bad length");
        byte[] b = new byte[len];
        if (raf == null) throw new IOException("closed");
        raf.seek(off);
        raf.readFully(b, 0, len);
        return b;
    }

    public synchronized void close() {
        if (raf != null) {
            try { raf.close(); } catch (IOException e) { /* ignore */ }
            raf = null;
        }
    }

    // ---- primitive decoders (big endian, LEB128 style varints) ----

    public static int u16(byte[] b, int p) {
        return ((b[p] & 255) << 8) | (b[p + 1] & 255);
    }

    public static int s32(byte[] b, int p) {
        return ((b[p] & 255) << 24) | ((b[p + 1] & 255) << 16) | ((b[p + 2] & 255) << 8) | (b[p + 3] & 255);
    }

    /** Reads a varint at p[0] and advances p[0]. */
    public static int vint(byte[] b, int[] p) {
        int r = 0, sh = 0, i = p[0];
        while (true) {
            int c = b[i++];
            r |= (c & 127) << sh;
            if ((c & 128) == 0) break;
            sh += 7;
        }
        p[0] = i;
        return r;
    }

    public static String str(byte[] b, int[] p) {
        int n = vint(b, p);
        String s = utf8(b, p[0], n);
        p[0] += n;
        return s;
    }

    public static String utf8(byte[] b, int off, int len) {
        StringBuilder sb = new StringBuilder(len);
        int end = off + len;
        while (off < end) {
            int c = b[off++] & 255;
            if (c < 128) {
                sb.append((char) c);
            } else if (c < 224) {
                sb.append((char) (((c & 31) << 6) | (b[off++] & 63)));
            } else if (c < 240) {
                sb.append((char) (((c & 15) << 12) | ((b[off] & 63) << 6) | (b[off + 1] & 63)));
                off += 2;
            } else {
                off += 3;
                sb.append('?');
            }
        }
        return sb.toString();
    }
}