package app.offlinetts;

import java.util.ArrayList;
import java.util.List;

/** Splits text into sentences. Long sentences are split further so that memory use per chunk stays small. */
public final class SentenceSplitter {

    private static final int MAX_LEN = 180;

    private SentenceSplitter() {}

    public static List<String> split(String text) {
        List<String> out = new ArrayList<String>();
        if (text == null) return out;
        StringBuilder cur = new StringBuilder();
        int n = text.length();
        for (int i = 0; i < n; i++) {
            char c = text.charAt(i);
            if (c == '\r') continue;
            if (c == '\n') {
                flush(cur, out);
                continue;
            }
            cur.append(c);
            if (c == '.' || c == '!' || c == '?' || c == '\u2026') {
                boolean decimal = c == '.' && i > 0 && i + 1 < n
                        && Character.isDigit(text.charAt(i - 1))
                        && Character.isDigit(text.charAt(i + 1));
                if (!decimal) flush(cur, out);
            } else if (cur.length() >= MAX_LEN && (c == ' ' || c == ',')) {
                flush(cur, out);
            }
        }
        flush(cur, out);
        return out;
    }

    private static void flush(StringBuilder cur, List<String> out) {
        String s = cur.toString().trim();
        cur.setLength(0);
        if (s.length() > 0 && hasLetterOrDigit(s)) out.add(s);
    }

    private static boolean hasLetterOrDigit(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (Character.isLetterOrDigit(s.charAt(i))) return true;
        }
        return false;
    }
}
