package com.example.navmaps;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;

/** קורא את שם השיר שמתנגן כעת מהשידורים (metachanged) שרוב נגני המוזיקה שולחים. */
public final class NowPlaying {
    public interface Listener { void onTitle(String title); }

    private static final String[] ACTIONS = {
            "com.android.music.metachanged", "com.android.music.playstatechanged",
            "com.miui.player.metachanged", "com.htc.music.metachanged",
            "com.sec.android.app.music.metachanged", "com.sonyericsson.music.metachanged",
            "com.android.mediacenter.metachanged", "com.nullsoft.winamp.metachanged",
            "com.amazon.mp3.metachanged", "com.rdio.android.metachanged",
            "com.spotify.music.metadatachanged", "com.maxmpz.audioplayer.TPOS_SAVED",
            "fm.last.android.metachanged", "com.jrtstudio.music.metachanged",
            "com.piratemedia.musicmod.metachanged", "org.videolan.vlc.metachanged"};

    private BroadcastReceiver rcv;
    private Context ctx;

    public void start(Context c, final Listener l) {
        stop();
        ctx = c;
        rcv = new BroadcastReceiver() {
            public void onReceive(Context cc, Intent i) {
                String t = i.getStringExtra("track");
                if (t == null) t = i.getStringExtra("title");
                if (t == null) return;
                String a = i.getStringExtra("artist");
                boolean playing = i.getBooleanExtra("playing", true);
                l.onTitle(playing ? (a != null && a.length() > 0 ? t + " - " + a : t) : null);
            }
        };
        IntentFilter f = new IntentFilter();
        for (String a : ACTIONS) f.addAction(a);
        try { c.registerReceiver(rcv, f); } catch (Throwable ignored) { rcv = null; }
    }

    public void stop() {
        if (rcv != null && ctx != null) { try { ctx.unregisterReceiver(rcv); } catch (Throwable ignored) {} }
        rcv = null;
    }
}