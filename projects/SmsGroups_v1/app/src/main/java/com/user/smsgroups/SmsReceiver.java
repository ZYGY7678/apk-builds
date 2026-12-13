package com.user.smsgroups;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Telephony;
import android.support.v4.app.NotificationCompat;
import android.telephony.SmsMessage;

import java.util.List;

/**
 * Listens for every incoming SMS. If the body starts with a known group's
 * hidden marker character followed by "<name>\n\n", it's treated as a group
 * message: stored under that group and (optionally) notified. Anything else
 * is ignored by this app and left for the phone's normal SMS app to handle.
 */
public class SmsReceiver extends BroadcastReceiver {

    public static final String ACTION_NEW_GROUP_MESSAGE = "com.user.smsgroups.NEW_MESSAGE";
    public static final String EXTRA_GROUP_ID = "group_id";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (!Telephony.Sms.Intents.SMS_RECEIVED_ACTION.equals(intent.getAction())) return;

        SmsMessage[] messages = getMessages(intent);
        if (messages == null || messages.length == 0) return;

        String sender = messages[0].getOriginatingAddress();
        StringBuilder fullBody = new StringBuilder();
        for (SmsMessage sms : messages) {
            if (sms != null && sms.getMessageBody() != null) fullBody.append(sms.getMessageBody());
        }
        String body = fullBody.toString();

        DBHelper db = new DBHelper(context);
        List<Group> groups = db.getAllGroups();

        for (Group g : groups) {
            GroupMessageFormatter.Parsed parsed = GroupMessageFormatter.parse(g.marker, body);
            if (parsed == null) continue;

            Member sendingMember = db.getMemberByPhone(g.id, sender);
            // Even if the phone number isn't saved as a member, trust the marker match
            // and fall back to the name embedded in the message itself.
            String displayName = (sendingMember != null) ? sendingMember.name : parsed.senderName;

            db.addMessage(g.id, displayName, parsed.body, false);

            Intent localIntent = new Intent(ACTION_NEW_GROUP_MESSAGE);
            localIntent.putExtra(EXTRA_GROUP_ID, g.id);
            context.sendBroadcast(localIntent);

            notifyUser(context, g, displayName, parsed.body);
            return; // matched one group, stop scanning others
        }
        // No marker matched -> not a group message, this app does nothing further with it.
    }

    private SmsMessage[] getMessages(Intent intent) {
        Object[] pdus = Telephony.Sms.Intents.getMessagesFromIntent(intent);
        if (pdus == null) return null;
        return (SmsMessage[]) pdus;
    }

    private void notifyUser(Context context, Group g, String senderName, String body) {
        Intent openIntent = new Intent(context, GroupChatActivity.class);
        openIntent.putExtra(GroupChatActivity.EXTRA_GROUP_ID, g.id);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        PendingIntent pi = PendingIntent.getActivity(context, (int) g.id, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT);

        Notification notification = new NotificationCompat.Builder(context)
                .setSmallIcon(android.R.drawable.ic_dialog_email)
                .setContentTitle(g.name + " - " + senderName)
                .setContentText(body)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build();

        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        nm.notify((int) g.id, notification);
    }
}
