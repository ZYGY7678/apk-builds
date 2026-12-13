package com.chiya.groupsms.receivers;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.telephony.SmsMessage;

import com.chiya.groupsms.models.Group;
import com.chiya.groupsms.models.Message;
import com.chiya.groupsms.utils.DataManager;

public class SmsReceiver extends BroadcastReceiver {

    public static final String ACTION_SMS_RECEIVED = "com.chiya.groupsms.SMS_RECEIVED";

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

            if (body == null || sender == null) continue;

            // Check if message starts with a group symbol
            String detectedSymbol = null;
            for (String sym : DataManager.GROUP_SYMBOLS) {
                if (body.startsWith(sym)) {
                    detectedSymbol = sym;
                    break;
                }
            }

            if (detectedSymbol == null) continue;

            // Find which group this symbol belongs to
            Group group = DataManager.getGroupBySymbol(context, detectedSymbol);
            if (group == null) {
                // Try by sender phone as fallback
                group = DataManager.getGroupByPhone(context, sender);
                if (group == null) continue;
            }

            // Parse the message: symbol + "name"\n\ncontent
            // Format: <symbol>"name"\n\ncontent
            String afterSymbol = body.substring(detectedSymbol.length());

            String senderDisplayName;
            String messageContent;

            // Try to parse "name"\n\ncontent format
            if (afterSymbol.startsWith("\"")) {
                int closeQuote = afterSymbol.indexOf("\"", 1);
                if (closeQuote > 0) {
                    senderDisplayName = "\"" + afterSymbol.substring(1, closeQuote) + "\"";
                    String rest = afterSymbol.substring(closeQuote + 1);
                    // Skip leading newlines
                    messageContent = rest.replaceAll("^\\n+", "").trim();
                } else {
                    senderDisplayName = sender;
                    messageContent = afterSymbol.trim();
                }
            } else {
                senderDisplayName = sender;
                messageContent = afterSymbol.trim();
            }

            // Save message
            Message message = new Message(
                    group.getId(),
                    senderDisplayName,
                    sender,
                    messageContent,
                    System.currentTimeMillis(),
                    false
            );
            DataManager.addMessage(context, message);

            // Play receive sound
            playSound(context, DataManager.getReceiveSoundUri(context));

            // Broadcast to update UI
            Intent updateIntent = new Intent(ACTION_SMS_RECEIVED);
            updateIntent.putExtra("groupId", group.getId());
            context.sendBroadcast(updateIntent);
        }
    }

    private void playSound(Context context, String soundUri) {
        try {
            Uri uri;
            if (soundUri.equals("default_receive")) {
                uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
            } else {
                uri = Uri.parse(soundUri);
            }
            MediaPlayer player = MediaPlayer.create(context, uri);
            if (player != null) {
                player.setOnCompletionListener(MediaPlayer::release);
                player.start();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
