package com.aharoni.kvavat.util;

import android.content.Context;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;

import com.aharoni.kvavat.R;

public class SoundUtil {

    public static void playSendSound(Context context) {
        AppPreferences prefs = AppPreferences.getInstance(context);
        String uri = prefs.getSendSoundUri();
        int resId = prefs.getSendSound();
        play(context, uri, resId, R.raw.send_sound);
    }

    public static void playReceiveSound(Context context) {
        AppPreferences prefs = AppPreferences.getInstance(context);
        String uri = prefs.getRecvSoundUri();
        int resId = prefs.getRecvSound();
        play(context, uri, resId, R.raw.recv_sound);
    }

    private static void play(Context context, String customUri, int builtinResId, int defaultResId) {
        try {
            MediaPlayer mp;
            if (customUri != null && !customUri.isEmpty()) {
                mp = MediaPlayer.create(context, Uri.parse(customUri));
            } else if (builtinResId != 0) {
                mp = MediaPlayer.create(context, builtinResId);
            } else {
                mp = MediaPlayer.create(context, defaultResId);
            }
            if (mp != null) {
                mp.setOnCompletionListener(MediaPlayer::release);
                mp.start();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
