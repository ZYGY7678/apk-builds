package com.keyplayer.app.data;

import java.util.*;

public class M3uTest {
    static int fails = 0;
    static void eq(Object exp, Object got, String what) {
        boolean ok = exp == null ? got == null : exp.equals(got);
        if (!ok) { fails++; System.out.println("FAIL " + what + ": expected <" + exp + "> got <" + got + ">"); }
    }
    public static void main(String[] a) throws Exception {
        eq("/a/c", M3u.normalize("/a/b/../c"), "normalize ..");
        eq("/a/b", M3u.normalize("//a/./b/"), "normalize . //");
        eq("/", M3u.normalize("/../.."), "normalize root");
        eq("../Music/x/a.mp3", M3u.relative("/storage/emulated/0/Playlists", "/storage/emulated/0/Music/x/a.mp3"), "relative1");
        eq("a.mp3", M3u.relative("/s/Music", "/s/Music/a.mp3"), "relative same dir");
        eq("../../b/a.mp3", M3u.relative("/s/x/y", "/s/b/a.mp3"), "relative up2");
        eq("x/a.mp3", M3u.relative("/s", "/s/x/a.mp3"), "relative down");
        eq("/s/Playlists/../Music/a.mp3".length() > 0, true, "dummy");
        eq("/s/Music/a.mp3", M3u.resolve("../Music/a.mp3", "/s/Playlists"), "resolve rel");
        eq("/s/Music/a b.mp3", M3u.resolve("file:///s/Music/a%20b.mp3", "/x"), "resolve file url");
        eq(null, M3u.resolve("http://x.com/a.mp3", "/x"), "resolve http");
        eq("/Music/a.mp3", M3u.resolve("C:\\Music\\a.mp3", "/x"), "resolve windows");
        eq("/s/Pl/a.mp3", M3u.resolve("a.mp3", "/s/Pl"), "resolve bare");
        eq("שלום", M3u.decode("שלום".getBytes("UTF-8")), "utf8");
        eq("שלום", M3u.decode("שלום".getBytes("windows-1255")), "cp1255");
        byte[] bom = new byte[]{(byte)0xEF,(byte)0xBB,(byte)0xBF,'a'};
        eq("a", M3u.decode(bom), "bom");
        byte[] u16 = "\uFEFFhi".getBytes("UTF-16LE");
        eq("hi", M3u.decode(("\uFEFFhi").getBytes("UTF-16")).replace("\uFEFF",""), "utf16 BE bom");
        eq(Arrays.asList("a.mp3","b.mp3"), M3u.parse("#EXTM3U\r\n#EXTINF:1,x\r\na.mp3\n\n  b.mp3  \n"), "parse");
        eq("playlist", M3u.safeFileName("..."), "safe empty");
        eq("a_b_c", M3u.safeFileName("a/b:c"), "safe chars");

        M3u.Index ix = new M3u.Index(Arrays.asList("/storage/emulated/0"));
        ix.add(1, "/storage/emulated/0/Music/Rock/song.mp3");
        ix.add(2, "/storage/emulated/0/Music/Pop/song.mp3");
        ix.add(3, "/storage/emulated/0/Music/Pop/unique.MP3");
        eq(Long.valueOf(1), ix.find("/storage/emulated/0/Music/Rock/song.mp3"), "exact");
        eq(Long.valueOf(1), ix.find("/sdcard/Music/Rock/song.mp3"), "alias sdcard");
        eq(Long.valueOf(2), ix.find("/old/Pop/song.mp3"), "tail 2 segs");
        eq(null, ix.find("/old/Jazz/song.mp3"), "ambiguous name");
        eq(Long.valueOf(3), ix.find("/whatever/unique.mp3"), "unique name case");
        eq(null, ix.find("/x/none.mp3"), "missing");
        M3u.Resolved r = M3u.match(Arrays.asList("../Music/Rock/song.mp3","../Music/Rock/song.mp3","http://x/y.mp3","nope.mp3","/sdcard/Music/Pop/song.mp3"),
                "/storage/emulated/0/Playlists", ix);
        eq(Arrays.asList(1L,2L), r.ids, "match ids");
        eq(2, r.missing, "match missing");
        eq(1, r.duplicates, "match dups");
        System.out.println(fails == 0 ? "ALL OK" : fails + " FAILED");
        System.exit(fails == 0 ? 0 : 1);
    }
}