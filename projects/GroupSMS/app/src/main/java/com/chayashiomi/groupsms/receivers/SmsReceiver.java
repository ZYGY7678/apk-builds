package com.chayashiomi.groupsms.receivers;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.telephony.SmsMessage;

import com.chayashiomi.groupsms.models.Group;
import com.chayashiomi.groupsms.models.Message;
import com.chayashiomi.groupsms.utils.DataManager;
import com.chayashiomi.groupsms.utils.SmsHelper;
import com.chayashiomi.groupsms.utils.SoundHelper;

public class SmsReceiver extends BroadcastReceiver {

    public static final String ACTION_NEW_MESSAGE = "com.chayashiomi.groupsms.NEW_MESSAGE";
    public static final String EXTRA_GROUP_ID     = "group_id";
    public static final String EXTRA_MESSAGE_ID   = "message_id";

    @Override
    public void onReceive(Context context, Intent intent) {
        Bundle bundle = intent.getExtras();
        if (bundle == null) return;

        Object[] pdus = (Object[]) bundle.get("pdus");
        if (pdus == null) return;

        for (Object pdu : pdus) {
            SmsMessage smsMessage = SmsMessage.createFromPdu((byte[]) pdu);
            String sender  = smsMessage.getOriginatingAddress();
            String rawBody = smsMessage.getMessageBody();

            if (rawBody == null) continue;

            // Try to parse as group message
            SmsHelper.ParsedMessage parsed = SmsHelper.parseSms(rawBody);
            if (parsed == null) continue;

            // Find group by symbol
            DataManager dm = DataManager.getInstance(context);
            Group group = dm.findGroupBySymbol(parsed.symbol);
            if (group == null) continue;

            // Verify sender is a member of this group
            if (!group.hasMember(sender)) continue;

            // Save message
            Message msg = new Message(
                group.getId(),
                parsed.senderName,
                sender,
                parsed.content,
                Message.TYPE_RECEIVED
            );
            dm.saveMessage(msg);

            // Play receive sound
            SoundHelper.playReceiveSound(context);

            // Broadcast to UI
            Intent broadcast = new Intent(ACTION_NEW_MESSAGE);
            broadcast.putExtra(EXTRA_GROUP_ID,  group.getId());
            broadcast.putExtra(EXTRA_MESSAGE_ID, msg.getId());
            context.sendBroadcast(broadcast);
        }
    }
}
