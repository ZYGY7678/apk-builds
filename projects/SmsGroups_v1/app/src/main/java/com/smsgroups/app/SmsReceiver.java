package com.smsgroups.app;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.telephony.SmsMessage;
import androidx.core.app.NotificationCompat;

// ✅ חדש: מקבל SMS נכנס ומציג התראה
public class SmsReceiver extends BroadcastReceiver {

    private static final String CHANNEL_ID = "sms_channel";
    private static final int NOTIF_ID = 1001;

    @Override
    public void onReceive(Context context, Intent intent) {
        Bundle bundle = intent.getExtras();
        if (bundle == null) return;

        Object[] pdus = (Object[]) bundle.get("pdus");
        String format = bundle.getString("format");
        if (pdus == null) return;

        for (Object pdu : pdus) {
            SmsMessage sms;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                sms = SmsMessage.createFromPdu((byte[]) pdu, format);
            } else {
                sms = SmsMessage.createFromPdu((byte[]) pdu);
            }

            String sender = sms.getDisplayOriginatingAddress();
            String body = sms.getMessageBody();

            // שמור הודעה ב-DataManager אם יש צ'אט תואם
            Chat matchedChat = findMatchingChat(sender, body);
            if (matchedChat != null) {
                String time = new java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                        .format(new java.util.Date());
                Message msg = new Message(System.currentTimeMillis(), body, Message.TYPE_RECEIVED, time);
                if (matchedChat.getType().equals(Chat.TYPE_GROUP)) {
                    msg.setSenderName(sender);
                }
                matchedChat.addMessage(msg);
                DataManager.getInstance().saveToPrefs(context);
                showNotification(context, matchedChat, body);
            } else {
                // הודעה ממספר לא מוכר — הצג התראה כללית
                showGenericNotification(context, sender, body);
            }
        }
    }

    private Chat findMatchingChat(String sender, String body) {
        for (Chat c : DataManager.getInstance().getAllChats()) {
            if (c.getType().equals(Chat.TYPE_PRIVATE)) {
                String phone = c.getPhone();
                if (phone != null && normalizePhone(phone).equals(normalizePhone(sender))) {
                    return c;
                }
            } else {
                // קבוצה: בדוק אם הגוף מתחיל ב-@
                if (body != null && body.startsWith("@")) {
                    for (String member : c.getMembers()) {
                        if (normalizePhone(member).equals(normalizePhone(sender))) {
                            return c;
                        }
                    }
                }
            }
        }
        return null;
    }

    private String normalizePhone(String phone) {
        if (phone == null) return "";
        return phone.replaceAll("[^0-9]", "");
    }

    private void showNotification(Context context, Chat chat, String body) {
        createChannel(context);

        Intent intent = new Intent(context, ChatActivity.class);
        intent.putExtra("chatId", chat.getId());
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(context, (int) chat.getId(),
                intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String prefix = chat.getType().equals(Chat.TYPE_GROUP) ? "קבוצה: " : "";
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_email)
                .setContentTitle(prefix + chat.getName())
                .setContentText(body)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setContentIntent(pi);

        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.notify((int) chat.getId(), builder.build());
    }

    private void showGenericNotification(Context context, String sender, String body) {
        createChannel(context);
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_email)
                .setContentTitle("SMS מ-" + sender)
                .setContentText(body)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT);

        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.notify(NOTIF_ID, builder.build());
    }

    private void createChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "SMS נכנס", NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("התראות על הודעות SMS נכנסות");
            NotificationManager nm = context.getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(channel);
        }
    }
}