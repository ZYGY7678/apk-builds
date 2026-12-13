package com.chayashiomi.groupsms.utils;

import android.content.Context;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;

import com.chayashiomi.groupsms.R;

public class SoundHelper {

    public static void playSendSound(Context context) {
        String setting = PrefsManager.getInstance(context).getSendSound();
        playSound(context, setting, R.raw.send_sound);
    }

    public static void playReceiveSound(Context context) {
        String setting = PrefsManager.getInstance(context).getReceiveSound();
        playSound(context, setting, R.raw.receive_sound);
    }

    private static void playSound(Context context, String setting, int defaultRaw) {
        try {
            if ("none".equals(setting)) return;

            MediaPlayer mp;
            if ("default".equals(setting)) {
                mp = MediaPlayer.create(context, defaultRaw);
            } else {
                // custom file path
                mp = new MediaPlayer();
                mp.setAudioStreamType(AudioManager.STREAM_NOTIFICATION);
                mp.setDataSource(setting);
                mp.prepare();
            }
            if (mp != null) {
                mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                    @Override
                    public void onCompletion(MediaPlayer mediaPlayer) {
                        mediaPlayer.release();
                    }
                });
                mp.start();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
