package com.chayashiomi.groupsms.utils;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.telephony.SmsManager;

import com.chayashiomi.groupsms.models.Contact;
import com.chayashiomi.groupsms.models.Group;

import java.util.ArrayList;

public class SmsHelper {

    /**
     * Build the raw SMS body:
     *   symbol + "username\n\nmessage body
     *
     * Example for group symbol="*", username="חייא", body="מה שלומך":
     *   *"חייא\n\nמה שלומך
     */
    public static String buildSmsBody(String symbol, String username, String body) {
        // symbol + quote + username + newline + newline + content
        return symbol + "\"" + username + "\n\n" + body;
    }

    /**
     * Parse incoming SMS:
     * Returns ParsedMessage or null if not a group message.
     *
     * Format: SYMBOL"NAME\n\nCONTENT
     */
    public static ParsedMessage parseSms(String rawBody) {
        if (rawBody == null || rawBody.length() < 3) return null;

        String[] symbols = {"\"", "*", "#", "@"};
        String detectedSymbol = null;

        for (String sym : symbols) {
            if (rawBody.startsWith(sym)) {
                detectedSymbol = sym;
                break;
            }
        }
        if (detectedSymbol == null) return null;

        // strip the leading symbol
        String rest = rawBody.substring(detectedSymbol.length());

        // rest should start with "NAME\n\nCONTENT
        // the opening quote is part of the format
        if (!rest.startsWith("\"")) return null;
        rest = rest.substring(1); // remove opening quote

        // find the double newline separator
        int sep = rest.indexOf("\n\n");
        if (sep < 0) return null;

        String senderName = rest.substring(0, sep);
        String content    = rest.substring(sep + 2);

        ParsedMessage pm = new ParsedMessage();
        pm.symbol     = detectedSymbol;
        pm.senderName = senderName;
        pm.content    = content;
        return pm;
    }

    /**
     * Send SMS to all members of a group.
     */
    public static void sendToGroup(Context context, Group group, String username, String messageBody) {
        String symbol = group.getSymbol();
        String rawSms = buildSmsBody(symbol, username, messageBody);

        SmsManager smsManager = SmsManager.getDefault();
        for (Contact member : group.getMembers()) {
            String phone = member.getPhoneNumber();
            if (phone == null || phone.isEmpty()) continue;
            try {
                ArrayList<String> parts = smsManager.divideMessage(rawSms);
                smsManager.sendMultipartTextMessage(phone, null, parts, null, null);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    public static class ParsedMessage {
        public String symbol;
        public String senderName;
        public String content;
    }
}
