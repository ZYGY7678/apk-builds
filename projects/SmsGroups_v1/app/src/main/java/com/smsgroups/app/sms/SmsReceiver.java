package com.smsgroups.app.sms;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Telephony;
import android.telephony.SmsMessage;

import com.smsgroups.app.db.Repo;
import com.smsgroups.app.model.Group;
import com.smsgroups.app.model.Message;
import com.smsgroups.app.model.Participant;
import com.smsgroups.app.util.AvatarUtil;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Manifest-registered receiver for incoming SMS. Only messages carrying our
 * "[SG#code]" tag are captured into a group; everything else is left untouched
 * for the phone's normal SMS app (we are not the default SMS handler).
 *
 * A tag whose code has no matching local group is not an error: every group's
 * code is generated locally on the device that created it, so the first tagged
 * message a different device ever sees for that code is expected to be new.
 * We auto-create the matching group on the fly rather than dropping the message.
 */
public class SmsReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (intent == null || !Telephony.Sms.Intents.SMS_RECEIVED_ACTION.equals(intent.getAction())) {
            return;
        }
        Map<String, StringBuilder> bySender = collect(intent);
        if (bySender.isEmpty()) return;

        Context app = context.getApplicationContext();
        Repo repo = Repo.get(app);

        for (Map.Entry<String, StringBuilder> e : bySender.entrySet()) {
            String address = e.getKey();
            String fullBody = e.getValue().toString();
            SmsProtocol.Incoming in = SmsProtocol.parse(fullBody);
            if (!in.hadTag || in.code == null) continue;      // not a group SMS -> ignore

            Group g = repo.findGroupByCode(in.code);
            if (g == null) {
                // First message ever seen for this code on this device: the code was
                // generated on the sender's phone, so we have no local group for it yet.
                // Auto-create one instead of silently dropping a legitimately tagged message.
                g = new Group();
                g.code = in.code;
                String label = in.senderName != null ? in.senderName : address;
                g.name = app.getString(com.smsgroups.app.R.string.auto_group_name, label);
                g.color = AvatarUtil.colorForKey(in.code);
                g.createdAt = System.currentTimeMillis();
                g.lastMessageAt = System.currentTimeMillis();
                long newId = repo.createGroup(g);
                g.id = newId;
            }

            Participant p = repo.findByPhone(g.id, address);
            if (p == null) {
                p = new Participant();
                p.groupId = g.id;
                p.name = in.senderName != null ? in.senderName : address;
                p.phone = address;
                p.color = AvatarUtil.colorForKey(address);
                p.joinedAt = System.currentTimeMillis();
                repo.addParticipant(p);
            }
            if (p.blocked) continue;                          // blocked member -> drop silently

            Message m = new Message();
            m.groupId = g.id;
            m.participantId = p.id;
            m.direction = Message.DIR_IN;
            m.senderName = p.displayName();
            m.senderPhone = address;
            m.body = in.text;
            m.ts = System.currentTimeMillis();
            m.status = Message.ST_SENT;
            m.read = false;
            repo.insertMessage(m);
            repo.incReceived(p.id);

            if (!g.muted && !p.muted) {
                Notifier.showGroupMessage(app, g, p.displayName(), in.text);
            }
            notifyUi(app, g.id, m.id);
        }
    }

    /** Concatenate multipart PDUs, keyed by originating address (order preserved). */
    private Map<String, StringBuilder> collect(Intent intent) {
        Map<String, StringBuilder> map = new LinkedHashMap<>();
        SmsMessage[] msgs = getMessages(intent);
        if (msgs == null) return map;
        for (SmsMessage sm : msgs) {
            if (sm == null) continue;
            String addr = sm.getDisplayOriginatingAddress();
            if (addr == null) addr = sm.getOriginatingAddress();
            if (addr == null) addr = "";
            String body = sm.getMessageBody();
            StringBuilder sb = map.get(addr);
            if (sb == null) { sb = new StringBuilder(); map.put(addr, sb); }
            if (body != null) sb.append(body);
        }
        return map;
    }

    private SmsMessage[] getMessages(Intent intent) {
        try {
            SmsMessage[] m = Telephony.Sms.Intents.getMessagesFromIntent(intent);
            if (m != null && m.length > 0) return m;
        } catch (Throwable ignored) { }
        // Fallback for odd OEMs.
        try {
            Bundle b = intent.getExtras();
            if (b == null) return null;
            Object[] pdus = (Object[]) b.get("pdus");
            if (pdus == null) return null;
            String format = b.getString("format");
            SmsMessage[] out = new SmsMessage[pdus.length];
            for (int i = 0; i < pdus.length; i++) {
                out[i] = SmsMessage.createFromPdu((byte[]) pdus[i], format);
            }
            return out;
        } catch (Throwable ignored) { }
        return null;
    }

    private void notifyUi(Context app, long groupId, long msgId) {
        Intent i = new Intent(SmsSender.ACTION_DATA_CHANGED).setPackage(app.getPackageName());
        i.putExtra(SmsSender.EXTRA_GROUP_ID, groupId);
        i.putExtra(SmsSender.EXTRA_MSG_ID, msgId);
        app.sendBroadcast(i);
    }
}
