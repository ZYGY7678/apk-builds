package com.chaim.groupsms.utils;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.telephony.SmsManager;

import com.chaim.groupsms.models.Contact;
import com.chaim.groupsms.models.Group;

import java.util.ArrayList;

public class SmsHelper {

    // Format of outgoing SMS: SYMBOL"USERNAME\n\nMESSAGE
    // Example for group 1 (symbol "), username "חייא", message "שלום":
    // "חייא\n\nשלום
    public static String buildSmsBody(String symbol, String username, String messageText) {
        return symbol + "\"" + username + "\"\n\n" + messageText;
    }

    // Parse incoming SMS - returns parsed parts or null if not a group message
    public static ParsedSms parse(String body) {
        if (body == null || body.length() < 2) return null;

        String[] symbols = {"\"", "*", "#", "@"};
        String detectedSymbol = null;
        for (String s : symbols) {
            if (body.startsWith(s)) {
                detectedSymbol = s;
                break;
            }
        }
        if (detectedSymbol == null) return null;

        // After symbol, expect "NAME"\n\nCONTENT
        String rest = body.substring(detectedSymbol.length());
        // rest should start with "
        if (!rest.startsWith("\"")) return null;

        int closeQuote = rest.indexOf("\"", 1);
        if (closeQuote < 0) return null;

        String name = rest.substring(1, closeQuote);
        String afterName = rest.substring(closeQuote + 1);

        // expect \n\n
        String content;
        if (afterName.startsWith("\n\n")) {
            content = afterName.substring(2);
        } else if (afterName.startsWith("\n")) {
            content = afterName.substring(1);
        } else {
            content = afterName;
        }

        ParsedSms parsed = new ParsedSms();
        parsed.symbol = detectedSymbol;
        parsed.senderName = name;
        parsed.content = content;
        return parsed;
    }

    public static void sendToGroup(Context context, Group group, String username, String messageText) {
        if (group == null || group.getMembers() == null) return;
        String symbol = group.getSymbol();
        String smsBody = buildSmsBody(symbol, username, messageText);

        SmsManager smsManager = SmsManager.getDefault();
        for (Contact member : group.getMembers()) {
            String phone = member.getPhone();
            if (phone == null || phone.isEmpty()) continue;
            try {
                ArrayList<String> parts = smsManager.divideMessage(smsBody);
                if (parts.size() == 1) {
                    smsManager.sendTextMessage(phone, null, smsBody, null, null);
                } else {
                    smsManager.sendMultipartTextMessage(phone, null, parts, null, null);
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    public static class ParsedSms {
        public String symbol;
        public String senderName;
        public String content;
    }
}
