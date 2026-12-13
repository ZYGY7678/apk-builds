package com.simple.contacts;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.os.PowerManager;
import android.provider.CallLog;
import android.telephony.TelephonyManager;

/**
 * Tracks phone state to (1) make sure every call ends up in the call log, (2) show the call
 * screen over the lock screen via a full-screen notification and (3) start/stop call recording.
 */
public class CallTracker extends BroadcastReceiver {
    private static final int NOTIF_RINGING = 4101;

    @Override
    public void onReceive(final Context c, Intent i) {
        String action = i.getAction();
        SharedPreferences p = c.getSharedPreferences("calltrack", 0);
        if ("android.intent.action.NEW_OUTGOING_CALL".equals(action)) {
            String out = i.getStringExtra("android.intent.extra.PHONE_NUMBER");
            p.edit().putString("out", out == null ? "" : out).apply();
            return;
        }
        if (!"android.intent.action.PHONE_STATE".equals(action)) {
            return;
        }
        String state = i.getStringExtra("state");
        if (state == null) {
            return;
        }
        String number = i.getStringExtra("incoming_number");
        String prev = p.getString("prev", TelephonyManager.EXTRA_STATE_IDLE);
        long now = System.currentTimeMillis();

        if (TelephonyManager.EXTRA_STATE_RINGING.equals(state)) {
            SharedPreferences.Editor e = p.edit();
            e.putInt("dir", 1);
            if (number != null && number.length() > 0) {
                e.putString("num", number);
            }
            if (p.getLong("ring_ts", 0L) == 0L) {
                e.putLong("ring_ts", now);
            }
            e.putString("prev", state);
            e.apply();
            wake(c);
            postRinging(c, p.getString("num", ""));
        } else if (TelephonyManager.EXTRA_STATE_OFFHOOK.equals(state)) {
            if (TelephonyManager.EXTRA_STATE_OFFHOOK.equals(prev)) {
                return;
            }
            SharedPreferences.Editor e = p.edit();
            if (TelephonyManager.EXTRA_STATE_RINGING.equals(prev)) {
                e.putLong("conn_ts", now);
            } else {
                e.putInt("dir", 2);
                e.putString("num", p.getString("out", ""));
                e.putLong("ring_ts", now);
                e.putLong("conn_ts", now);
            }
            e.putString("prev", state);
            e.apply();
            cancelRinging(c);
            CallRecordService.startIfEnabled(c, p.getString("num", ""), p.getInt("dir", 2));
        } else if (TelephonyManager.EXTRA_STATE_IDLE.equals(state)) {
            if (TelephonyManager.EXTRA_STATE_IDLE.equals(prev)) {
                return;
            }
            int dir = p.getInt("dir", 0);
            String num = p.getString("num", "");
            long ringTs = p.getLong("ring_ts", 0L);
            long connTs = p.getLong("conn_ts", 0L);
            p.edit().clear().putString("prev", TelephonyManager.EXTRA_STATE_IDLE).apply();
            cancelRinging(c);
            CallRecordService.stop(c);
            if (ringTs == 0L) {
                ringTs = now;
            }
            int type;
            long duration;
            if (dir == 1) {
                if (connTs > 0L) {
                    type = CallLog.Calls.INCOMING_TYPE;
                    duration = Math.max(0L, (now - connTs) / 1000L);
                } else {
                    type = CallLog.Calls.MISSED_TYPE;
                    duration = 0L;
                    if (num.length() == 0) {
                        num = "-2";
                    }
                }
            } else if (dir == 2) {
                type = CallLog.Calls.OUTGOING_TYPE;
                duration = Math.max(0L, (now - connTs) / 1000L);
            } else {
                return;
            }
            if (num.length() == 0) {
                num = dir == 1 ? "-2" : "";
            }
            if (num.length() == 0) {
                return;
            }
            logIfMissing(c, goAsync(), num, type, ringTs, duration);
        }
    }

    // -------------------------------------------------------------- call log

    private static void logIfMissing(final Context c, final PendingResult pr, final String number,
                                     final int type, final long date, final long duration) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    // give the system a moment to write its own entry
                    Thread.sleep(3000L);
                    if (!alreadyLogged(c, number, date)) {
                        ContentValues v = new ContentValues();
                        v.put("number", number);
                        v.put("type", Integer.valueOf(type));
                        v.put("date", Long.valueOf(date));
                        v.put("duration", Long.valueOf(duration));
                        v.put("new", Integer.valueOf(type == CallLog.Calls.MISSED_TYPE ? 1 : 0));
                        c.getContentResolver().insert(CallLog.Calls.CONTENT_URI, v);
                    }
                } catch (Throwable ignored) {
                } finally {
                    if (pr != null) {
                        pr.finish();
                    }
                }
            }
        }, "calltrack-log").start();
    }

    private static String tail(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= '0' && ch <= '9') {
                b.append(ch);
            }
        }
        String d = b.toString();
        return d.length() > 8 ? d.substring(d.length() - 8) : d;
    }

    private static boolean alreadyLogged(Context c, String number, long date) {
        Cursor cur = null;
        try {
            cur = c.getContentResolver().query(CallLog.Calls.CONTENT_URI,
                new String[] {"number", "date"}, "date>=?",
                new String[] {String.valueOf(date - 20000L)}, "date DESC LIMIT 20");
            if (cur == null) {
                return false;
            }
            boolean hidden = number.startsWith("-");
            String want = tail(number);
            while (cur.moveToNext()) {
                String n = cur.getString(0);
                if (n == null) {
                    n = "";
                }
                boolean nHidden = n.length() == 0 || n.startsWith("-");
                if (hidden ? nHidden : (!nHidden && tail(n).equals(want))) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (cur != null) {
                cur.close();
            }
        }
        return false;
    }

    // ----------------------------------------------- lock-screen incoming call

    private static void wake(Context c) {
        try {
            PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
            PowerManager.WakeLock wl = pm.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK
                | PowerManager.ACQUIRE_CAUSES_WAKEUP | PowerManager.ON_AFTER_RELEASE, "SimpleContacts:ring");
            wl.acquire(10000L);
        } catch (Throwable ignored) {
        }
    }

    private static int icon(Context c) {
        int id = c.getResources().getIdentifier("ic_dialer", "mipmap", c.getPackageName());
        return id != 0 ? id : android.R.drawable.sym_action_call;
    }

    private static void postRinging(Context c, String number) {
        try {
            String title = null;
            if (number != null && number.length() > 0 && !number.startsWith("-")) {
                try {
                    ContactLookup.Info info = ContactLookup.find(c, number);
                    if (info != null && info.name != null) {
                        title = info.name;
                    }
                } catch (Throwable ignored) {
                }
                if (title == null) {
                    title = number;
                }
            }
            if (title == null) {
                title = "מספר חסוי";
            }
            Intent intent = CallGuard.inCallIntent(c, number, true);
            PendingIntent pi = PendingIntent.getActivity(c, 41, intent, PendingIntent.FLAG_UPDATE_CURRENT);
            Notification.Builder b = new Notification.Builder(c)
                .setSmallIcon(icon(c))
                .setContentTitle(title)
                .setContentText("שיחה נכנסת")
                .setContentIntent(pi)
                .setOngoing(true)
                .setPriority(Notification.PRIORITY_MAX)
                .setFullScreenIntent(pi, true);
            try {
                Notification.Builder.class.getMethod("setCategory", String.class).invoke(b, "call");
                Notification.Builder.class.getMethod("setVisibility", int.class).invoke(b, Integer.valueOf(1));
            } catch (Throwable ignored) {
            }
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            nm.notify(NOTIF_RINGING, b.build());
        } catch (Throwable ignored) {
        }
    }

    private static void cancelRinging(Context c) {
        try {
            ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).cancel(NOTIF_RINGING);
        } catch (Throwable ignored) {
        }
    }
}