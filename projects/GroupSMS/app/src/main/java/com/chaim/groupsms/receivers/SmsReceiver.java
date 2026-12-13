package com.chaim.groupsms.receivers;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.telephony.SmsMessage;

import com.chaim.groupsms.models.Group;
import com.chaim.groupsms.models.Message;
import com.chaim.groupsms.utils.DataManager;
import com.chaim.groupsms.utils.SmsHelper;
import com.chaim.groupsms.utils.SoundHelper;

public class SmsReceiver extends BroadcastReceiver {

    public static final String ACTION_SMS_RECEIVED = "com.chaim.groupsms.SMS_RECEIVED";
    public static final String EXTRA_GROUP_ID = "group_id";

    @Override
    public void onReceive(Context context, Intent intent) {
        Bundle bundle = intent.getExtras();
        if (bundle == null) return;

        Object[] pdus = (Object[]) bundle.get("pdus");
        if (pdus == null) return;

        for (Object pdu : pdus) {
            SmsMessage smsMessage = SmsMessage.createFromPdu((byte[]) pdu);
            String fromPhone = smsMessage.getOriginatingAddress();
            String body = smsMessage.getMessageBody();

            if (body == null || fromPhone == null) continue;

            // Try to parse as group message
            SmsHelper.ParsedSms parsed = SmsHelper.parse(body);
            if (parsed == null) continue;

            DataManager dm = DataManager.getInstance(context);

            // Find group by symbol
            Group group = dm.getGroupBySymbol(parsed.symbol);
            if (group == null) {
                // fallback: find by phone
                group = dm.getGroupByPhone(fromPhone);
            }
            if (group == null) continue;

            // Build message
            Message message = new Message(group.getId(), parsed.senderName, parsed.content, Message.TYPE_RECEIVED);
            message.setSenderPhone(fromPhone);
            dm.addMessage(message);

            // Play receive sound
            SoundHelper.playReceive(context, dm.getReceiveSound());

            // Broadcast to update UI if open
            Intent broadcast = new Intent(ACTION_SMS_RECEIVED);
            broadcast.putExtra(EXTRA_GROUP_ID, group.getId());
            context.sendBroadcast(broadcast);

            // Abort so default SMS app doesn't show it (optional – comment out if needed)
            // abortBroadcast();
        }
    }
}
