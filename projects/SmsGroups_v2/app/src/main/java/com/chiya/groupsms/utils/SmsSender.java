package com.chiya.groupsms.utils;

import android.content.Context;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.telephony.SmsManager;
import android.widget.Toast;

import com.chiya.groupsms.models.Group;
import com.chiya.groupsms.models.Message;

import java.util.List;

public class SmsSender {

    public static void sendToGroup(Context context, Group group, String content) {
        String myName = DataManager.getMyName(context);
        if (myName.isEmpty()) {
            Toast.makeText(context, "נא להגדיר שם בהגדרות", Toast.LENGTH_SHORT).show();
            return;
        }

        // Build SMS body: symbol + "name"\n\ncontent
        String smsBody = group.getSymbol() + "\"" + myName + "\"\n\n" + content;

        SmsManager smsManager = SmsManager.getDefault();
        int successCount = 0;

        for (String phone : group.getMemberPhones()) {
            try {
                List<String> parts = smsManager.divideMessage(smsBody);
                if (parts.size() == 1) {
                    smsManager.sendTextMessage(phone, null, smsBody, null, null);
                } else {
                    smsManager.sendMultipartTextMessage(phone, null,
                            (java.util.ArrayList<String>) parts, null, null);
                }
                successCount++;
            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        // Save outgoing message locally
        Message message = new Message(
                group.getId(),
                "\"" + myName + "\"",
                null,
                content,
                System.currentTimeMillis(),
                true
        );
        DataManager.addMessage(context, message);

        // Play send sound
        playSound(context, DataManager.getSendSoundUri(context));

        if (successCount < group.getMemberPhones().size()) {
            Toast.makeText(context, "חלק מההודעות לא נשלחו", Toast.LENGTH_SHORT).show();
        }
    }

    private static void playSound(Context context, String soundUri) {
        try {
            Uri uri;
            if (soundUri.equals("default_send")) {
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
