package com.tzintuk.auto;

import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.InputStreamReader;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class RootShell {
    private static Process p;
    private static DataOutputStream os;

    public static synchronized boolean run(String cmd) {
        for (int i = 0; i < 2; i++) {
            try {
                if (p == null) {
                    p = Runtime.getRuntime().exec("su");
                    os = new DataOutputStream(p.getOutputStream());
                }
                os.writeBytes(cmd + "\n");
                os.flush();
                return true;
            } catch (Exception e) {
                try { if (p != null) p.destroy(); } catch (Exception ignored) {}
                p = null;
                os = null;
            }
        }
        return false;
    }

    /** One-shot root command that returns its output. */
    public static String exec(String cmd) {
        try {
            Process q = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
            BufferedReader r = new BufferedReader(new InputStreamReader(q.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line).append("\n");
            q.waitFor();
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    /** Incoming number of the ringing call, read from the telephony registry (works without READ_CALL_LOG). */
    public static String incomingNumber() {
        String out = exec("dumpsys telephony.registry");
        Matcher m = Pattern.compile("mCallIncomingNumber=(\\S*)").matcher(out);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String n = m.group(1);
            if (n.length() > 0 && !n.equals("null")) sb.append(n).append("\n");
        }
        return sb.toString().trim();
    }
}