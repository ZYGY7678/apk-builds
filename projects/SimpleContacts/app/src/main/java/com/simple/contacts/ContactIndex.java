package com.simple.contacts;

import android.content.Context;
import android.database.Cursor;
import android.provider.ContactsContract.CommonDataKinds.Phone;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Locale;

/** אינדקס אנשי קשר לחיפוש חכם מהחייגן: לפי ספרות המספר או לפי ספרות המקשים של השם (עברית ולועזית). */
final class ContactIndex {

    static final class Row {
        String name = "", number = "", numNorm = "", nameDigits = "";
        String[] words = new String[0];
        long contactId;
    }

    private static final int MAX_RESULTS = 60;
    final ArrayList<Row> rows = new ArrayList<Row>();

    // ---- מיפוי מקשים (לפי המקלדת של נוקיה 215 בעברית) ----
    private static char digitOf(char c) {
        switch (c) {
            // עברית
            case '\u05D3': case '\u05D4': case '\u05D5': return '2';                       // ד ה ו
            case '\u05D0': case '\u05D1': case '\u05D2': return '3';                       // א ב ג
            case '\u05DE': case '\u05E0': case '\u05DD': case '\u05DF': return '4';        // מ נ ם ן
            case '\u05D9': case '\u05DB': case '\u05DC': case '\u05DA': return '5';        // י כ ל ך
            case '\u05D6': case '\u05D7': case '\u05D8': return '6';                       // ז ח ט
            case '\u05E8': case '\u05E9': case '\u05EA': return '7';                       // ר ש ת
            case '\u05E6': case '\u05E7': case '\u05E5': return '8';                       // צ ק ץ
            case '\u05E1': case '\u05E2': case '\u05E4': case '\u05E3': return '9';        // ס ע פ ף
            default: break;
        }
        if (c >= '0' && c <= '9') return c;
        char l = Character.toLowerCase(c);
        if (l >= 'a' && l <= 'c') return '2';
        if (l >= 'd' && l <= 'f') return '3';
        if (l >= 'g' && l <= 'i') return '4';
        if (l >= 'j' && l <= 'l') return '5';
        if (l >= 'm' && l <= 'o') return '6';
        if (l >= 'p' && l <= 's') return '7';
        if (l >= 't' && l <= 'v') return '8';
        if (l >= 'w' && l <= 'z') return '9';
        return 0;
    }

    static String t9(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char d = digitOf(s.charAt(i));
            if (d != 0) b.append(d);
        }
        return b.toString();
    }

    static String norm(String number) {
        String d = number.replaceAll("[^0-9]", "");
        if (d.startsWith("00972")) d = "0" + d.substring(5);
        else if (d.startsWith("972")) d = "0" + d.substring(3);
        return d;
    }

    static ContactIndex load(Context c) {
        ContactIndex idx = new ContactIndex();
        Cursor cur = null;
        try {
            cur = c.getContentResolver().query(Phone.CONTENT_URI,
                    new String[] { Phone.CONTACT_ID, Phone.DISPLAY_NAME, Phone.NUMBER },
                    null, null, Phone.DISPLAY_NAME + " COLLATE LOCALIZED ASC");
            HashSet<String> seen = new HashSet<String>();
            while (cur != null && cur.moveToNext()) {
                String number = cur.getString(2);
                if (number == null || number.length() == 0) continue;
                long id = cur.getLong(0);
                String nn = norm(number);
                if (!seen.add(id + "|" + nn)) continue;
                Row r = new Row();
                r.contactId = id;
                r.name = cur.getString(1) == null ? "" : cur.getString(1);
                r.number = number;
                r.numNorm = nn;
                r.nameDigits = t9(r.name);
                String[] w = r.name.trim().split("\\s+");
                ArrayList<String> ws = new ArrayList<String>();
                for (String x : w) { String t = t9(x); if (t.length() > 0) ws.add(t); }
                r.words = ws.toArray(new String[ws.size()]);
                idx.rows.add(r);
            }
        } catch (Exception ignored) {
        } finally {
            if (cur != null) cur.close();
        }
        return idx;
    }

    /** typed = מה שהוקלד בהצג. מחזיר עד 60 תוצאות, ממוינות לפי רלוונטיות. */
    ArrayList<Row> search(String typed) {
        ArrayList<Row> out = new ArrayList<Row>();
        String d = typed.replaceAll("[^0-9]", "");
        if (d.length() == 0) return out;
        boolean nameOk = typed.indexOf('+') < 0;
        String phoneKey = norm(typed.startsWith("+") ? typed : d);
        if (phoneKey.length() == 0) phoneKey = d;

        ArrayList<Row>[] buckets = new ArrayList[4];
        for (int i = 0; i < 4; i++) buckets[i] = new ArrayList<Row>();
        for (Row r : rows) {
            int rank = -1;
            if (nameOk) {
                for (String w : r.words) if (w.startsWith(d)) { rank = 0; break; }
                if (rank < 0 && r.nameDigits.startsWith(d)) rank = 0;
            }
            if (rank < 0 && r.numNorm.startsWith(phoneKey)) rank = 1;
            if (rank < 0 && d.length() >= 2) {
                if (nameOk && r.nameDigits.contains(d)) rank = 2;
                else if (r.numNorm.contains(phoneKey)) rank = 3;
            }
            if (rank >= 0) buckets[rank].add(r);
        }
        for (int i = 0; i < 4 && out.size() < MAX_RESULTS; i++) {
            for (Row r : buckets[i]) {
                out.add(r);
                if (out.size() >= MAX_RESULTS) break;
            }
        }
        return out;
    }
}