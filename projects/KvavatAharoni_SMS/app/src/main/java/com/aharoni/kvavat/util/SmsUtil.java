package com.aharoni.kvavat.util;

import android.content.Context;
import android.telephony.SmsManager;

import com.aharoni.kvavat.model.Contact;
import com.aharoni.kvavat.model.Group;

import java.util.ArrayList;
import java.util.List;

public class SmsUtil {

    /**
     * Build the SMS body to be sent:
     * Format: SYMBOL + "NAME\n\nCONTENT"
     * e.g.: *"חייא\n\nשלום
     */
    public static String buildSmsBody(Group group, String userName, String messageContent) {
        // symbol + quote + name + newline + newline + content
        return group.getSymbol() + "\"" + userName + "\n\n" + messageContent;
    }

    /**
     * Parse an incoming SMS:
     * Returns parsed data [symbol, senderName, content] or null if not group SMS
     */
    public static String[] parseSms(String body) {
        if (body == null || body.length() < 2) return null;
        String[] knownSymbols = {"\"", "*", "#", "@"};
        for (String sym : knownSymbols) {
            if (body.startsWith(sym + "\"")) {
                // Format: SYMBOL + " + NAME + \n\n + CONTENT
                String rest = body.substring(2); // skip symbol and opening quote
                int newlineIdx = rest.indexOf("\n\n");
                if (newlineIdx > 0) {
                    String name = rest.substring(0, newlineIdx);
                    String content = rest.substring(newlineIdx + 2);
                    return new String[]{sym, name, content};
                }
            }
        }
        return null;
    }

    /**
     * Send SMS to all group members
     */
    public static void sendToGroup(Context context, Group group, String userName, String messageContent) {
        String body = buildSmsBody(group, userName, messageContent);
        SmsManager smsManager = SmsManager.getDefault();
        for (Contact member : group.getMembers()) {
            try {
                ArrayList<String> parts = smsManager.divideMessage(body);
                if (parts.size() == 1) {
                    smsManager.sendTextMessage(member.getPhone(), null, body, null, null);
                } else {
                    smsManager.sendMultipartTextMessage(member.getPhone(), null, parts, null, null);
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }
}
