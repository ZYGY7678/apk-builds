package com.chaim.groupsms.utils;

import android.content.Context;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.net.Uri;
import android.media.RingtoneManager;
import android.media.Ringtone;

public class SoundHelper {

    public static void playSend(Context context, String soundPref) {
        playSound(context, soundPref, true);
    }

    public static void playReceive(Context context, String soundPref) {
        playSound(context, soundPref, false);
    }

    private static void playSound(Context context, String soundPref, boolean isSend) {
        if ("none".equals(soundPref)) return;

        try {
            if ("default".equals(soundPref) || soundPref == null) {
                Uri uri;
                if (isSend) {
                    uri = Uri.parse("android.resource://" + context.getPackageName() + "/raw/send_sound");
                    try {
                        Ringtone r = RingtoneManager.getRingtone(context, uri);
                        if (r != null) { r.play(); return; }
                    } catch (Exception ignored) {}
                    // fallback tone
                    ToneGenerator tg = new ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80);
                    tg.startTone(ToneGenerator.TONE_PROP_BEEP, 120);
                } else {
                    uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
                    Ringtone r = RingtoneManager.getRingtone(context, uri);
                    if (r != null) r.play();
                }
            } else {
                Uri uri = Uri.parse(soundPref);
                Ringtone r = RingtoneManager.getRingtone(context, uri);
                if (r != null) r.play();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
