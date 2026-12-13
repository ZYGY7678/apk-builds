package com.vocalisolator.app;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;

/**
 * Minimal WAV (RIFF/PCM) reader and writer.
 * Supports 16-bit PCM, mono or stereo, any sample rate.
 * No external dependencies - safe for old Android (API 19+).
 */
public class WavIO {

    public static class WavData {
        public int sampleRate;
        public int numChannels;
        public int bitsPerSample;
        public short[] left;   // samples for left / mono channel
        public short[] right;  // samples for right channel (null if mono)
    }

    public static WavData read(File file) throws IOException {
        FileInputStream fis = new FileInputStream(file);
        try {
            byte[] header = new byte[44];
            int readTotal = 0;
            while (readTotal < 44) {
                int r = fis.read(header, readTotal, 44 - readTotal);
                if (r == -1) throw new IOException("קובץ WAV לא תקין - קצר מדי");
                readTotal += r;
            }

            String riff = new String(header, 0, 4);
            String wave = new String(header, 8, 4);
            if (!riff.equals("RIFF") || !wave.equals("WAVE")) {
                throw new IOException("הקובץ אינו WAV תקין");
            }

            int numChannels = ((header[23] & 0xFF) << 8) | (header[22] & 0xFF);
            int sampleRate = ((header[27] & 0xFF) << 24) | ((header[26] & 0xFF) << 16)
                    | ((header[25] & 0xFF) << 8) | (header[24] & 0xFF);
            int bitsPerSample = ((header[35] & 0xFF) << 8) | (header[34] & 0xFF);

            if (bitsPerSample != 16) {
                throw new IOException("נתמך רק WAV 16-bit PCM");
            }
            if (numChannels != 1 && numChannels != 2) {
                throw new IOException("נתמך רק מונו או סטריאו");
            }

            // Find "data" chunk (it may not always start right at byte 36)
            int dataSize = ((header[43] & 0xFF) << 24) | ((header[42] & 0xFF) << 16)
                    | ((header[41] & 0xFF) << 8) | (header[40] & 0xFF);
            String dataTag = new String(header, 36, 4);

            byte[] audioBytes;
            if (dataTag.equals("data")) {
                audioBytes = new byte[dataSize];
                int off = 0;
                while (off < dataSize) {
                    int r = fis.read(audioBytes, off, dataSize - off);
                    if (r == -1) break;
                    off += r;
                }
            } else {
                // Fallback: read rest of file and search for "data" tag
                ByteArrayOutputStream rest = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int r;
                while ((r = fis.read(buf)) != -1) rest.write(buf, 0, r);
                byte[] all = rest.toByteArray();
                int idx = -1;
                for (int i = 0; i < all.length - 4; i++) {
                    if (all[i] == 'd' && all[i + 1] == 'a' && all[i + 2] == 't' && all[i + 3] == 'a') {
                        idx = i;
                        break;
                    }
                }
                if (idx == -1) throw new IOException("לא נמצא מקטע data בקובץ WAV");
                int size = ((all[idx + 7] & 0xFF) << 24) | ((all[idx + 6] & 0xFF) << 16)
                        | ((all[idx + 5] & 0xFF) << 8) | (all[idx + 4] & 0xFF);
                int start = idx + 8;
                int end = Math.min(all.length, start + size);
                audioBytes = new byte[end - start];
                System.arraycopy(all, start, audioBytes, 0, audioBytes.length);
            }

            int bytesPerSample = 2;
            int frameCount = audioBytes.length / (bytesPerSample * numChannels);

            WavData wd = new WavData();
            wd.sampleRate = sampleRate;
            wd.numChannels = numChannels;
            wd.bitsPerSample = 16;
            wd.left = new short[frameCount];
            wd.right = numChannels == 2 ? new short[frameCount] : null;

            int pos = 0;
            for (int i = 0; i < frameCount; i++) {
                int lLo = audioBytes[pos] & 0xFF;
                int lHi = audioBytes[pos + 1];
                short lVal = (short) ((lHi << 8) | lLo);
                wd.left[i] = lVal;
                pos += 2;
                if (numChannels == 2) {
                    int rLo = audioBytes[pos] & 0xFF;
                    int rHi = audioBytes[pos + 1];
                    short rVal = (short) ((rHi << 8) | rLo);
                    wd.right[i] = rVal;
                    pos += 2;
                }
            }
            return wd;
        } finally {
            fis.close();
        }
    }

    public static void writeMono(File outFile, int sampleRate, short[] samples) throws IOException {
        FileOutputStream fos = new FileOutputStream(outFile);
        try {
            int dataSize = samples.length * 2;
            writeHeader(fos, sampleRate, 1, dataSize);
            byte[] buf = new byte[dataSize];
            int pos = 0;
            for (short s : samples) {
                buf[pos++] = (byte) (s & 0xFF);
                buf[pos++] = (byte) ((s >> 8) & 0xFF);
            }
            fos.write(buf);
        } finally {
            fos.close();
        }
    }

    private static void writeHeader(FileOutputStream fos, int sampleRate, int channels, int dataSize) throws IOException {
        int byteRate = sampleRate * channels * 2;
        int blockAlign = channels * 2;
        int chunkSize = 36 + dataSize;

        DataOutputStream dos = new DataOutputStream(fos);
        dos.writeBytes("RIFF");
        dos.write(intToLE(chunkSize), 0, 4);
        dos.writeBytes("WAVE");
        dos.writeBytes("fmt ");
        dos.write(intToLE(16), 0, 4);        // Subchunk1Size for PCM
        dos.write(shortToLE((short) 1), 0, 2); // AudioFormat = 1 (PCM)
        dos.write(shortToLE((short) channels), 0, 2);
        dos.write(intToLE(sampleRate), 0, 4);
        dos.write(intToLE(byteRate), 0, 4);
        dos.write(shortToLE((short) blockAlign), 0, 2);
        dos.write(shortToLE((short) 16), 0, 2); // bits per sample
        dos.writeBytes("data");
        dos.write(intToLE(dataSize), 0, 4);
        dos.flush();
    }

    private static byte[] intToLE(int v) {
        return new byte[]{
                (byte) (v & 0xFF),
                (byte) ((v >> 8) & 0xFF),
                (byte) ((v >> 16) & 0xFF),
                (byte) ((v >> 24) & 0xFF)
        };
    }

    private static byte[] shortToLE(short v) {
        return new byte[]{
                (byte) (v & 0xFF),
                (byte) ((v >> 8) & 0xFF)
        };
    }
}
