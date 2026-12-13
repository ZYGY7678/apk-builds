package com.smsgroups.app.util;

import android.content.Context;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;

/** Plays the user-chosen send/receive sound, or stays silent if disabled. */
public final class SoundUtil {
    private SoundUtil() { }

    public static void playSend(Context ctx) { play(ctx, Prefs.get(ctx).sendSoundUri()); }
    public static void playReceive(Context ctx) { play(ctx, Prefs.get(ctx).receiveSoundUri()); }

    private static void play(Context ctx, String uriStr) {
        if (uriStr == null || uriStr.length() == 0) return; // user chose "no sound"
        try {
            Uri uri = Uri.parse(uriStr);
            Ringtone r = RingtoneManager.getRingtone(ctx.getApplicationContext(), uri);
            if (r != null) r.play();
        } catch (Exception ignored) { }
    }
}
