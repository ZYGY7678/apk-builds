package com.aharoni.kvavat.receiver;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.telephony.SmsMessage;

import com.aharoni.kvavat.db.DatabaseHelper;
import com.aharoni.kvavat.model.Group;
import com.aharoni.kvavat.model.Message;
import com.aharoni.kvavat.util.SmsUtil;
import com.aharoni.kvavat.util.SoundUtil;

public class SmsReceiver extends BroadcastReceiver {

    public static final String ACTION_NEW_MESSAGE = "com.aharoni.kvavat.NEW_MESSAGE";
    public static final String EXTRA_GROUP_ID = "group_id";

    @Override
    public void onReceive(Context context, Intent intent) {
        Bundle bundle = intent.getExtras();
        if (bundle == null) return;

        Object[] pdus = (Object[]) bundle.get("pdus");
        if (pdus == null) return;

        for (Object pdu : pdus) {
            SmsMessage smsMessage = SmsMessage.createFromPdu((byte[]) pdu);
            String sender = smsMessage.getOriginatingAddress();
            String body = smsMessage.getMessageBody();

            if (sender == null || body == null) continue;

            // Try to parse as group message
            String[] parsed = SmsUtil.parseSms(body);
            if (parsed == null) continue;

            String symbol = parsed[0];
            String senderName = parsed[1];
            String content = parsed[2];

            DatabaseHelper db = DatabaseHelper.getInstance(context);
            Group group = db.getGroupBySymbolAndPhone(symbol, sender);
            if (group == null) continue;

            // Save message to DB
            long timestamp = System.currentTimeMillis();
            db.insertMessage(group.getId(), senderName, sender, content, timestamp, Message.TYPE_RECEIVED);

            // Play receive sound
            SoundUtil.playReceiveSound(context);

            // Broadcast to update UI
            Intent broadcast = new Intent(ACTION_NEW_MESSAGE);
            broadcast.putExtra(EXTRA_GROUP_ID, group.getId());
            context.sendBroadcast(broadcast);
        }
    }
}
