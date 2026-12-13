package com.smsgroups.app.sms;

import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Wire format for turning a group message into plain SMS and back.
 *
 * Outgoing to each member:
 *     "Sender: the text\n[SG#abc123]"
 * The trailing "[SG#code]" tag lets a receiving copy of the app file the message
 * into the matching group. People without the app just see a small tag at the end.
 */
public final class SmsProtocol {
    private SmsProtocol() {}

    private static final Pattern TAG =
            Pattern.compile("\\s*\\[SG#([A-Za-z0-9]{4,16})\\]\\s*$");

    private static final char[] CODE_CHARS =
            "abcdefghijklmnopqrstuvwxyz0123456789".toCharArray();
    private static final Random RND = new Random();

    /** Random short group code, e.g. "k3f9az". */
    public static String generateCode() {
        long seed = System.currentTimeMillis() ^ RND.nextLong();
        StringBuilder sb = new StringBuilder(6);
        for (int i = 0; i < 6; i++) {
            int idx = (int) (Math.abs(seed) % CODE_CHARS.length);
            sb.append(CODE_CHARS[idx]);
            seed /= CODE_CHARS.length;
            if (seed == 0) seed = RND.nextInt(Integer.MAX_VALUE);
        }
        return sb.toString();
    }

    public static String buildOutgoing(String senderName, String text, String code, boolean includeTag) {
        String base;
        if (senderName != null && senderName.trim().length() > 0) {
            base = senderName.trim() + ": " + text;
        } else {
            base = text;
        }
        if (includeTag && code != null && code.length() > 0) {
            return base + "\n[SG#" + code + "]";
        }
        return base;
    }

    /** Result of decoding a received SMS body. */
    public static final class Incoming {
        public boolean hadTag;
        public String code;
        public String senderName; // parsed "Name:" prefix, may be null
        public String text;       // the message without the tag or the name prefix
    }

    public static Incoming parse(String fullBody) {
        Incoming in = new Incoming();
        if (fullBody == null) { in.text = ""; return in; }
        String body = fullBody;

        Matcher m = TAG.matcher(body);
        if (m.find()) {
            in.hadTag = true;
            in.code = m.group(1);
            body = body.substring(0, m.start());
        }
        body = body.trim();

        int sep = body.indexOf(": ");
        if (sep > 0 && sep <= 40) {           // treat a short leading "Name: " as the sender
            in.senderName = body.substring(0, sep).trim();
            in.text = body.substring(sep + 2);
        } else {
            in.text = body;
        }
        return in;
    }
}
