package com.hardmute;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * שתי שכבות:
 * 1. תוכנה: כל עוצמות הקול ל-0 + מצב צלצול "שקט".
 * 2. root: חסימת הרשאות על התקני הפליטה (pcm*p) ב-/dev/snd והפעלה מחדש של mediaserver,
 *    כך שאף אפליקציה לא יכולה לפתוח התקן פליטה.
 */
final class MuteEngine {

    static final String PREFS = "hardmute";
    static final String K_ENABLED = "enabled";
    static final String K_SAVED = "saved";
    static final String K_STATUS = "status";

    static final int[] STREAMS = {
            AudioManager.STREAM_VOICE_CALL,
            AudioManager.STREAM_SYSTEM,
            AudioManager.STREAM_RING,
            AudioManager.STREAM_MUSIC,
            AudioManager.STREAM_ALARM,
            AudioManager.STREAM_NOTIFICATION,
            AudioManager.STREAM_DTMF
    };

    private static final Pattern PLAYBACK = Pattern.compile("pcmC\\d+D\\d+p");
    private static final String DEV = "/dev/snd/";

    private MuteEngine() {}

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static AudioManager audio(Context c) {
        return (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
    }

    static void setStatus(Context c, String s) {
        prefs(c).edit().putString(K_STATUS, s).commit();
        Intent i = new Intent(MuteService.ACTION_STATUS);
        i.setPackage(c.getPackageName());
        c.sendBroadcast(i);
    }

    // ---------------------------------------------------------------- שכבת תוכנה

    static void saveOriginalState(Context c) {
        SharedPreferences p = prefs(c);
        if (p.getBoolean(K_SAVED, false)) return;
        AudioManager am = audio(c);
        SharedPreferences.Editor e = p.edit();
        for (int s : STREAMS) {
            try { e.putInt("vol_" + s, am.getStreamVolume(s)); } catch (Exception ignored) {}
        }
        e.putInt("ringer", am.getRingerMode());
        e.putBoolean(K_SAVED, true);
        e.commit();
    }

    /** מאפס כל עוצמה שאינה 0. כותב רק כשצריך, ולכן אין לולאת עדכונים. */
    static void enforceVolumes(Context c) {
        AudioManager am = audio(c);
        for (int s : STREAMS) {
            try {
                if (am.getStreamVolume(s) != 0) am.setStreamVolume(s, 0, 0);
            } catch (Exception ignored) {}
        }
        try {
            if (am.getRingerMode() != AudioManager.RINGER_MODE_SILENT) {
                am.setRingerMode(AudioManager.RINGER_MODE_SILENT);
            }
        } catch (Exception ignored) {}
    }

    static void restoreVolumes(Context c) {
        SharedPreferences p = prefs(c);
        AudioManager am = audio(c);
        for (int s : STREAMS) {
            int v = p.getInt("vol_" + s, -1);
            if (v >= 0) {
                try { am.setStreamVolume(s, v, 0); } catch (Exception ignored) {}
            }
        }
        try {
            am.setRingerMode(p.getInt("ringer", AudioManager.RINGER_MODE_NORMAL));
        } catch (Exception ignored) {}
        p.edit().putBoolean(K_SAVED, false).commit();
    }

    // ---------------------------------------------------------------- שכבת root

    /** מחזיר טקסט סטטוס להצגה. */
    static synchronized String engageRoot(Context c) {
        if (!RootShell.hasRoot()) {
            return "⚠ אין הרשאת root. פועלת רק השתקת עוצמות, וזו לא חסימה מוחלטת.";
        }
        int total = applyBlock(c);
        if (total == 0) {
            return "⚠ לא נמצאו התקני פליטה ב-/dev/snd. פועלת רק השתקת עוצמות "
                    + "(ייתכן שהמכשיר משתמש בנתיב אחר).";
        }
        int blocked = 0;
        for (String[] n : listPlaybackNodes()) {
            if (isBlocked(n[1])) blocked++;
        }
        if (blocked == total) {
            return "✔ השתקה מוחלטת פעילה. נחסמו " + blocked + " התקני פליטה.";
        }
        return "⚠ נחסמו " + blocked + " מתוך " + total + " התקני פליטה.";
    }

    /** חוסם התקני פליטה שעדיין פתוחים. מחזיר כמה התקנים נמצאו. */
    static synchronized int applyBlock(Context c) {
        List<String[]> nodes = listPlaybackNodes();
        SharedPreferences p = prefs(c);
        SharedPreferences.Editor e = p.edit();
        List<String> cmds = new ArrayList<String>();

        for (String[] n : nodes) {
            if (isBlocked(n[1])) continue;
            String key = "mode_" + n[0];
            if (!p.contains(key)) {
                int m = modeBits(n[1]);
                e.putString(key, toOctal(m == 0 ? 432 /* 0660 */ : m));
            }
            cmds.add("chmod 000 " + DEV + n[0]);
        }
        if (!cmds.isEmpty()) {
            e.commit();
            RootShell.run(cmds.toArray(new String[cmds.size()]));
            restartMediaServer();
        }
        return nodes.size();
    }

    /** מחזיר את ההרשאות המקוריות ומאתחל את mediaserver. */
    static synchronized void disengageRoot(Context c) {
        SharedPreferences p = prefs(c);
        SharedPreferences.Editor e = p.edit();
        List<String> cmds = new ArrayList<String>();

        for (Map.Entry<String, ?> en : p.getAll().entrySet()) {
            String k = en.getKey();
            if (!k.startsWith("mode_")) continue;
            String name = k.substring(5);
            String mode = String.valueOf(en.getValue());
            if (PLAYBACK.matcher(name).matches() && mode.matches("[0-7]{3,4}")) {
                cmds.add("chmod " + mode + " " + DEV + name);
            }
            e.remove(k);
        }
        e.commit();
        if (cmds.isEmpty()) return;
        RootShell.run(cmds.toArray(new String[cmds.size()]));
        restartMediaServer();
    }

    private static void restartMediaServer() {
        RootShell.Result r = RootShell.run("ps");
        for (String line : r.out.split("\n")) {
            line = line.trim();
            if (line.endsWith("mediaserver")) {
                String[] t = line.split("\\s+");
                if (t.length > 1 && t[1].matches("\\d+")) {
                    RootShell.run("kill -9 " + t[1]);
                }
            }
        }
        try { Thread.sleep(1500); } catch (InterruptedException ignored) {}
    }

    /** כל איבר: {שם קובץ, מחרוזת הרשאות כמו crw-rw----} */
    private static List<String[]> listPlaybackNodes() {
        List<String[]> out = new ArrayList<String[]>();
        RootShell.Result r = RootShell.run("ls -l " + DEV);
        for (String line : r.out.split("\n")) {
            line = line.trim();
            if (line.length() < 10) continue;
            String[] t = line.split("\\s+");
            String name = t[t.length - 1];
            if (t[0].length() >= 10 && PLAYBACK.matcher(name).matches()) {
                out.add(new String[]{name, t[0]});
            }
        }
        return out;
    }

    private static boolean isBlocked(String perms) {
        return perms.length() >= 10 && perms.substring(1, 10).equals("---------");
    }

    private static int modeBits(String perms) {
        int m = 0;
        for (int i = 1; i < 10 && i < perms.length(); i++) {
            m <<= 1;
            if (perms.charAt(i) != '-') m |= 1;
        }
        return m;
    }

    private static String toOctal(int m) {
        String s = Integer.toOctalString(m);
        while (s.length() < 3) s = "0" + s;
        return s;
    }
}