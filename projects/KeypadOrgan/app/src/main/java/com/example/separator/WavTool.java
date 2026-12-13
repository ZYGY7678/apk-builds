package com.example.separator;

import java.io.*;

/** PC tool: java com.example.separator.WavTool song.wav  ->  song_vocals.wav + song_music.wav */
public class WavTool {
    static int le16(byte[] d, int p) { return (d[p] & 255) | ((d[p + 1] & 255) << 8); }
    static int le32(byte[] d, int p) { return le16(d, p) | (le16(d, p + 2) << 16); }

    public static void main(String[] a) throws Exception {
        File f = new File(a[0]);
        byte[] d = new byte[(int) f.length()];
        DataInputStream in = new DataInputStream(new FileInputStream(f));
        in.readFully(d); in.close();
        int ch = 0, sr = 0, bits = 0, dp = -1, dl = 0, pos = 12;
        while (pos + 8 <= d.length) {
            String id = new String(d, pos, 4, "US-ASCII");
            int len = le32(d, pos + 4);
            if (id.equals("fmt ")) { ch = le16(d, pos + 10); sr = le32(d, pos + 12); bits = le16(d, pos + 22); }
            else if (id.equals("data")) { dp = pos + 8; dl = Math.min(len, d.length - dp); break; }
            pos += 8 + len + (len & 1);
        }
        if (ch != 2 || bits != 16 || dp < 0) { System.err.println("Need 16-bit stereo PCM WAV"); return; }
        short[] pcm = new short[dl / 2];
        for (int i = 0; i < pcm.length; i++) pcm[i] = (short) le16(d, dp + 2 * i);
        String base = a[0].replaceAll("\\.wav$", "");
        write(base + "_vocals.wav", ChannelSeparator.processAll(pcm, sr, ChannelSeparator.VOCALS), sr);
        write(base + "_music.wav", ChannelSeparator.processAll(pcm, sr, ChannelSeparator.MUSIC), sr);
        System.out.println("done");
    }

    static void write(String name, short[] s, int sr) throws IOException {
        DataOutputStream o = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(name)));
        int n = s.length * 2;
        o.writeBytes("RIFF"); o.writeInt(Integer.reverseBytes(36 + n)); o.writeBytes("WAVEfmt ");
        o.writeInt(Integer.reverseBytes(16)); o.writeShort(Short.reverseBytes((short) 1));
        o.writeShort(Short.reverseBytes((short) 2)); o.writeInt(Integer.reverseBytes(sr));
        o.writeInt(Integer.reverseBytes(sr * 4)); o.writeShort(Short.reverseBytes((short) 4));
        o.writeShort(Short.reverseBytes((short) 16)); o.writeBytes("data"); o.writeInt(Integer.reverseBytes(n));
        for (int i = 0; i < s.length; i++) o.writeShort(Short.reverseBytes(s[i]));
        o.close();
    }
}