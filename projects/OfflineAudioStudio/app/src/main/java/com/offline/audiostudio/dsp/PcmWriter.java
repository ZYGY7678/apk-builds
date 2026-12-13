package com.offline.audiostudio.dsp;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/** כותב PCM גולמי 16 ביט little-endian. */
public final class PcmWriter {
    private final OutputStream out;
    private final byte[] b = new byte[16384];
    private int len;
    public long samplesWritten;

    public PcmWriter(File f) throws IOException {
        out = new BufferedOutputStream(new FileOutputStream(f), 65536);
    }

    public void write(float v) throws IOException {
        int s = Math.round(v * 32767f);
        if (s > 32767) s = 32767; else if (s < -32768) s = -32768;
        writeShort(s);
    }

    public void writeShort(int s) throws IOException {
        if (len + 2 > b.length) flushBuf();
        b[len++] = (byte) s;
        b[len++] = (byte) (s >> 8);
        samplesWritten++;
    }

    private void flushBuf() throws IOException {
        out.write(b, 0, len);
        len = 0;
    }

    public void close() throws IOException {
        flushBuf();
        out.close();
    }
}
