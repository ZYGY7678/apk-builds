package com.user.smsgroups;

/**
 * Builds and parses the hidden envelope format used to simulate group chat
 * over plain SMS:
 *
 *   <marker><senderName>\n\n<body>
 *
 * The marker is a single (invisible-to-the-user) character unique per group,
 * used only to recognize which group an incoming SMS belongs to. It, and the
 * sender-name line, are stripped before anything is shown in the UI.
 */
public class GroupMessageFormatter {

    public static String buildOutgoing(String marker, String myName, String body) {
        return marker + myName + "\n\n" + body;
    }

    public static class Parsed {
        public String senderName;
        public String body;
    }

    /** Returns null if the text does not start with this marker or has no blank-line separator. */
    public static Parsed parse(String marker, String rawText) {
        if (rawText == null || marker == null || marker.isEmpty()) return null;
        if (!rawText.startsWith(marker)) return null;

        String rest = rawText.substring(marker.length());
        int sep = rest.indexOf("\n\n");
        if (sep < 0) return null;

        Parsed p = new Parsed();
        p.senderName = rest.substring(0, sep).trim();
        p.body = rest.substring(sep + 2);
        return p;
    }
}
