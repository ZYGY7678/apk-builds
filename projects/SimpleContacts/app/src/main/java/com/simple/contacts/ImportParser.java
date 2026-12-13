package com.simple.contacts;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.Charset;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.util.ArrayList;
import java.util.Locale;

/** פענוח קובצי VCF / CSV לרשימת רשומות. בלי תלות באנדרואיד. */
final class ImportParser {

    static final class Entry {
        String name = "";
        String company = "", title = "", note = "";
        final ArrayList<String> phones = new ArrayList<String>();
        final ArrayList<String> emails = new ArrayList<String>();
    }

    private ImportParser() {}

    // ---------- פענוח תווים ----------
    static String decode(byte[] b) throws Exception {
        int off = 0;
        if (b.length >= 3 && (b[0] & 0xFF) == 0xEF && (b[1] & 0xFF) == 0xBB && (b[2] & 0xFF) == 0xBF) off = 3;
        if (b.length >= 2 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xFE) return new String(b, 2, b.length - 2, "UTF-16LE");
        if (b.length >= 2 && (b[0] & 0xFF) == 0xFE && (b[1] & 0xFF) == 0xFF) return new String(b, 2, b.length - 2, "UTF-16BE");
        try {
            CharsetDecoder dec = Charset.forName("UTF-8").newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT);
            return dec.decode(ByteBuffer.wrap(b, off, b.length - off)).toString();
        } catch (Exception e) {
            try { return new String(b, off, b.length - off, "windows-1255"); }
            catch (Exception e2) { return new String(b, off, b.length - off, "ISO-8859-1"); }
        }
    }

    static ArrayList<Entry> parse(String text) {
        if (text.toUpperCase(Locale.US).contains("BEGIN:VCARD")) return parseVcf(text);
        return parseCsv(text);
    }

    // ---------- VCF ----------
    private static boolean qpOpen(StringBuilder cur) {
        int n = cur.length();
        if (n == 0 || cur.charAt(n - 1) != '=') return false;
        int colon = cur.indexOf(":");
        String head = colon >= 0 ? cur.substring(0, colon) : cur.toString();
        return head.toUpperCase(Locale.US).contains("QUOTED-PRINTABLE");
    }

    static ArrayList<Entry> parseVcf(String text) {
        text = text.replace("\r\n", "\n").replace('\r', '\n');
        String[] raw = text.split("\n");
        ArrayList<String> lines = new ArrayList<String>();
        StringBuilder cur = null;
        for (int i = 0; i < raw.length; i++) {
            String l = raw[i];
            if (cur != null) {
                // קיפול שורות: המשך מתחיל ברווח/טאב
                if (l.length() > 0 && (l.charAt(0) == ' ' || l.charAt(0) == '\t')) {
                    cur.append(l, 1, l.length());
                    continue;
                }
                // quoted-printable שמסתיים ב-"="
                if (qpOpen(cur)) {
                    cur.setLength(cur.length() - 1);
                    cur.append(l);
                    continue;
                }
                lines.add(cur.toString());
            }
            cur = new StringBuilder(l);
        }
        if (cur != null) lines.add(cur.toString());

        ArrayList<Entry> res = new ArrayList<Entry>();
        Entry e = null;
        String fn = "", n = "";
        for (String line : lines) {
            String u = line.trim().toUpperCase(Locale.US);
            if (u.equals("BEGIN:VCARD")) { e = new Entry(); fn = ""; n = ""; continue; }
            if (u.equals("END:VCARD")) {
                if (e != null) {
                    e.name = fn.length() > 0 ? fn : (n.length() > 0 ? n : e.company);
                    res.add(e);
                }
                e = null;
                continue;
            }
            if (e == null) continue;
            int colon = line.indexOf(':');
            if (colon < 0) continue;
            String head = line.substring(0, colon);
            String val = line.substring(colon + 1);
            String[] parts = head.split(";");
            String prop = parts[0].trim().toUpperCase(Locale.US);
            int dot = prop.lastIndexOf('.');
            if (dot >= 0) prop = prop.substring(dot + 1);
            boolean qp = false;
            String cs = "UTF-8";
            for (int i = 1; i < parts.length; i++) {
                String p = parts[i].trim().toUpperCase(Locale.US);
                if (p.contains("QUOTED-PRINTABLE")) qp = true;
                if (p.startsWith("CHARSET=")) cs = parts[i].trim().substring(8);
            }
            if (qp) val = decodeQp(val, cs);
            if (prop.equals("FN")) fn = unesc(val).trim();
            else if (prop.equals("N")) {
                String[] f = val.split(";", -1);
                String last = f.length > 0 ? unesc(f[0]) : "";
                String first = f.length > 1 ? unesc(f[1]) : "";
                String mid = f.length > 2 ? unesc(f[2]) : "";
                n = (first + " " + mid + " " + last).replaceAll("\\s+", " ").trim();
            }
            else if (prop.equals("TEL")) addPhone(e, val);
            else if (prop.equals("EMAIL")) { String t = val.trim(); if (t.length() > 0) e.emails.add(t); }
            else if (prop.equals("ORG")) e.company = unesc(val.replace(";", " ")).trim();
            else if (prop.equals("TITLE")) e.title = unesc(val).trim();
            else if (prop.equals("NOTE")) e.note = unesc(val).trim();
        }
        return res;
    }

    private static void addPhone(Entry e, String v) {
        String t = v.trim();
        if (t.toLowerCase(Locale.US).startsWith("tel:")) t = t.substring(4).trim();
        boolean digit = false;
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (c >= '0' && c <= '9') { digit = true; break; }
        }
        if (digit) e.phones.add(t);
    }

    private static String unesc(String s) {
        if (s.indexOf('\\') < 0) return s;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char d = s.charAt(i + 1);
                if (d == 'n' || d == 'N') { sb.append('\n'); i++; continue; }
                if (d == ',' || d == ';' || d == '\\' || d == ':') { sb.append(d); i++; continue; }
            }
            sb.append(c);
        }
        return sb.toString();
    }

    private static String decodeQp(String s, String cs) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '=' && i + 2 < s.length() && isHex(s.charAt(i + 1)) && isHex(s.charAt(i + 2))) {
                o.write(Integer.parseInt(s.substring(i + 1, i + 3), 16));
                i += 2;
            } else if (c < 128) {
                o.write(c);
            } else {
                byte[] bb = String.valueOf(c).getBytes(Charset.forName("UTF-8"));
                o.write(bb, 0, bb.length);
            }
        }
        try { return new String(o.toByteArray(), cs); }
        catch (Exception e) { return new String(o.toByteArray(), Charset.forName("UTF-8")); }
    }

    private static boolean isHex(char c) {
        return (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
    }

    // ---------- CSV ----------
    static ArrayList<Entry> parseCsv(String text) {
        text = text.replace("\r\n", "\n").replace('\r', '\n');
        if (text.length() > 0 && text.charAt(0) == '\uFEFF') text = text.substring(1);
        int nl = text.indexOf('\n');
        String first = nl < 0 ? text : text.substring(0, nl);
        char delim = ',';
        int bestCount = count(first, ',');
        if (count(first, ';') > bestCount) { delim = ';'; bestCount = count(first, ';'); }
        if (count(first, '\t') > bestCount) { delim = '\t'; }

        ArrayList<ArrayList<String>> rows = splitCsv(text, delim);
        ArrayList<Entry> res = new ArrayList<Entry>();
        if (rows.size() == 0) return res;

        ArrayList<String> head = rows.get(0);
        int cName = -1, cFirst = -1, cLast = -1, cCompany = -1, cTitle = -1, cNote = -1;
        ArrayList<Integer> cPhone = new ArrayList<Integer>();
        ArrayList<Integer> cEmail = new ArrayList<Integer>();
        boolean hasHeader = false;
        for (int i = 0; i < head.size(); i++) {
            String h = head.get(i).trim().toLowerCase(Locale.US);
            if (h.length() == 0) continue;
            // עמודות "סוג" / "תווית" (למשל Phone 1 - Type) אינן ערכים
            if (h.endsWith("type") || h.endsWith("label") || h.contains("- type") || h.contains("- label")
                    || h.equals("סוג") || h.endsWith(" סוג") || h.equals("תווית")) {
                if (h.contains("phone") || h.contains("mail") || h.contains("name") || h.contains("title")
                        || h.contains("organization") || h.contains("company") || h.contains("note")) {
                    hasHeader = true;
                    continue;
                }
            }
            if (h.equals("name") || h.equals("display name") || h.equals("full name") || h.equals("שם") || h.equals("שם מלא")) { cName = i; hasHeader = true; }
            else if (h.equals("first name") || h.equals("given name") || h.equals("firstname") || h.equals("שם פרטי")) { cFirst = i; hasHeader = true; }
            else if (h.equals("last name") || h.equals("family name") || h.equals("surname") || h.equals("lastname") || h.equals("שם משפחה")) { cLast = i; hasHeader = true; }
            else if (h.contains("phone") || h.contains("mobile") || h.contains("tel") || h.contains("טלפון") || h.contains("נייד") || h.contains("פלאפון") || h.contains("מספר")) { cPhone.add(i); hasHeader = true; }
            else if (h.contains("mail") || h.contains("מייל") || h.contains("דוא")) { cEmail.add(i); hasHeader = true; }
            else if (h.contains("title") || h.contains("תפקיד")) { if (cTitle < 0) cTitle = i; hasHeader = true; }
            else if (h.contains("company") || h.contains("organization") || h.contains("חברה") || h.contains("ארגון")) { if (cCompany < 0) cCompany = i; hasHeader = true; }
            else if (h.contains("note") || h.contains("הערות") || h.contains("הערה")) { cNote = i; hasHeader = true; }
        }
        int start = 1;
        if (!hasHeader) {
            // בלי כותרת: עמודה 1 = שם, 2 = טלפון, 3 = אימייל
            start = 0; cName = 0; cPhone.add(1); cEmail.add(2);
        }
        for (int r = start; r < rows.size(); r++) {
            ArrayList<String> row = rows.get(r);
            Entry e = new Entry();
            String nm = cName >= 0 ? get(row, cName) : "";
            if (nm.length() == 0) nm = (get(row, cFirst) + " " + get(row, cLast)).trim();
            e.name = nm;
            for (int c : cPhone) {
                String v = get(row, c);
                // גוגל מפרידה כמה ערכים בתא אחד באמצעות ":::"
                String[] many = v.split(":::");
                for (String m : many) addPhone(e, m);
            }
            for (int c : cEmail) {
                String v = get(row, c);
                String[] many = v.split(":::");
                for (String m : many) { String t = m.trim(); if (t.indexOf('@') > 0) e.emails.add(t); }
            }
            e.company = get(row, cCompany);
            e.title = get(row, cTitle);
            e.note = get(row, cNote);
            if (e.name.length() == 0) e.name = e.company;
            res.add(e);
        }
        return res;
    }

    private static String get(ArrayList<String> row, int i) {
        return (i >= 0 && i < row.size()) ? row.get(i).trim() : "";
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    private static ArrayList<ArrayList<String>> splitCsv(String text, char d) {
        ArrayList<ArrayList<String>> rows = new ArrayList<ArrayList<String>>();
        ArrayList<String> row = new ArrayList<String>();
        StringBuilder cur = new StringBuilder();
        boolean q = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (q) {
                if (c == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') { cur.append('"'); i++; }
                    else q = false;
                } else cur.append(c);
            } else if (c == '"') q = true;
            else if (c == d) { row.add(cur.toString()); cur.setLength(0); }
            else if (c == '\n') {
                row.add(cur.toString()); cur.setLength(0);
                if (!(row.size() == 1 && row.get(0).trim().length() == 0)) rows.add(row);
                row = new ArrayList<String>();
            } else cur.append(c);
        }
        if (cur.length() > 0 || row.size() > 0) {
            row.add(cur.toString());
            if (!(row.size() == 1 && row.get(0).trim().length() == 0)) rows.add(row);
        }
        return rows;
    }
}
