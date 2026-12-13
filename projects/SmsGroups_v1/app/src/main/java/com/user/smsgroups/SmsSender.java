package com.user.smsgroups;

import android.telephony.SmsManager;

import java.util.ArrayList;
import java.util.List;

public class SmsSender {

    /**
     * Sends the given group message as an individual SMS to every member.
     * Handles the SMS 160-char limit by using divideMessage, since the
     * marker+name header eats into the budget for long messages.
     */
    public static void sendToGroup(List<Member> members, String marker, String myName, String body) {
        SmsManager smsManager = SmsManager.getDefault();
        String fullText = GroupMessageFormatter.buildOutgoing(marker, myName, body);

        for (Member m : members) {
            ArrayList<String> parts = smsManager.divideMessage(fullText);
            if (parts.size() == 1) {
                smsManager.sendTextMessage(m.phone, null, fullText, null, null);
            } else {
                smsManager.sendMultipartTextMessage(m.phone, null, parts, null, null);
            }
        }
    }
}
