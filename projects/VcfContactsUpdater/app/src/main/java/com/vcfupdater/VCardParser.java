package com.vcfupdater;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lenient vCard 2.1 / 3.0 / 4.0 parser. Pure Java (no Android classes).
 * Handles: line folding, quoted-printable, base64 photos, grouped properties
 * (item1.TEL + item1.X-ABLabel), per-file charset detection (UTF-8 / UTF-16 / windows-1255 fallback).
 */
public final class VCardParser {

    public interface PhotoFilter {
        /** Return processed bytes (e.g. downscaled) or null to drop the photo. */
        byte[] filter(byte[] raw);
    }

    public static class Item {
        public String value = "";
        public final Set<String> types = new LinkedHashSet<String>();
        public String customType;
        public String label;
        public String group;
        public boolean primary;
        public String proto;
    }

    public static final class Addr extends Item {
        public String pobox = "", ext = "", street = "", city = "", region = "", postcode = "", country = "";
    }

    public static final class Org {
        public String company = "", dept = "", title = "";
    }

    public static final class Card {
        public String family = "", given = "", middle = "", prefix = "", suffix = "", fn = "";
        public String phFamily = "", phGiven = "", phMiddle = "";
        public final List<String> nicknames = new ArrayList<String>();
        public final List<Item> phones = new ArrayList<Item>();
        public final List<Item> emails = new ArrayList<Item>();
        public final List<Item> urls = new ArrayList<Item>();
        public final List<Item> ims = new ArrayList<Item>();
        public final List<Addr> addrs = new ArrayList<Addr>();
        public final List<Org> orgs = new ArrayList<Org>();
        public final List<String[]> custom = new ArrayList<String[]>();
        public String note, birthday, anniversary, title = "";
        public byte[] photo;

        public boolean hasNameParts() {
            return family.length() > 0 || given.length() > 0 || middle.length() > 0
                    || prefix.length() > 0 || suffix.length() > 0;
        }

        public boolean hasContent() {
            return hasNameParts() || fn.length() > 0 || !phones.isEmpty() || !emails.isEmpty()
                    || !orgs.isEmpty() || !nicknames.isEmpty();
        }

        public String displayName() {
            if (fn.length() > 0) return fn;
            StringBuilder sb = new StringBuilder();
            String[] p = {prefix, given, middle, family, suffix};
            for (String s : p) {
                if (s.length() > 0) {
                    if (sb.length() > 0) sb.append(' ');
                    sb.append(s);
                }
            }
            if (sb.length() == 0 && !orgs.isEmpty()) return orgs.get(0).company;
            return sb.toString();
        }
    }

    private static final class Prop {
        String group, name, value = "", customType, charset;
        final Set<String> types = new LinkedHashSet<String>();
        boolean primary, qp, b64;
    }

    private static final Map<String, String> IM_PROPS = new HashMap<String, String>();
    static {
        IM_PROPS.put("X-AIM", "AIM");
        IM_PROPS.put("X-MSN", "MSN");
        IM_PROPS.put("X-YAHOO", "YAHOO");
        IM_PROPS.put("X-ICQ", "ICQ");
        IM_PROPS.put("X-JABBER", "JABBER");
        IM_PROPS.put("X-SKYPE", "SKYPE");
        IM_PROPS.put("X-SKYPE-USERNAME", "SKYPE");
        IM_PROPS.put("X-GOOGLE-TALK", "GOOGLE_TALK");
        IM_PROPS.put("X-QQ", "QQ");
    }

    private static final Pattern B64_LINE = Pattern.compile("^[A-Za-z0-9+/=_\\-\\s]+$");
    private static final Pattern B64_HEADER =
            Pattern.compile("ENCODING=(BASE64|B)([;,]|$)|(^|;)BASE64([;,]|$)");

    private final PhotoFilter photoFilter;

    // parser state
    private final List<Card> result = new ArrayList<Card>();
    private Card card;
    private Map<String, String> groupLabels = new HashMap<String, String>();
    private boolean v21;

    public VCardParser(PhotoFilter photoFilter) {
        this.photoFilter = photoFilter;
    }

    public List<Card> parse(byte[] data) throws IOException {
        result.clear();
        card = null;
        v21 = false;
        BufferedReader br = new BufferedReader(openReader(data), 1 << 16);
        try {
            StringBuilder cur = null;
            boolean curQp = false, curB64 = false;
            String line;
            while ((line = br.readLine()) != null) {
                if (cur == null) {
                    if (line.length() == 0) continue;
                    cur = new StringBuilder(line);
                    curQp = isQp(line);
                    curB64 = isB64(line);
                    continue;
                }
                if (line.length() > 0 && (line.charAt(0) == ' ' || line.charAt(0) == '\t')) {
                    cur.append(v21 ? line : line.substring(1));
                    continue;
                }
                if (curQp && cur.length() > 0 && cur.charAt(cur.length() - 1) == '='
                        && line.length() > 0 && !line.regionMatches(true, 0, "END:VCARD", 0, 9)) {
                    cur.setLength(cur.length() - 1);
                    cur.append(line);
                    continue;
                }
                if (curB64 && line.trim().length() > 0 && line.indexOf(':') < 0
                        && line.indexOf(';') < 0 && B64_LINE.matcher(line).matches()) {
                    cur.append(line.trim());
                    continue;
                }
                emit(cur.toString());
                if (line.length() == 0) {
                    cur = null;
                } else {
                    cur = new StringBuilder(line);
                    curQp = isQp(line);
                    curB64 = isB64(line);
                }
            }
            if (cur != null) emit(cur.toString());
            if (card != null) finish();
        } finally {
            br.close();
        }
        return new ArrayList<Card>(result);
    }

    // ---------------------------------------------------------------- charset

    private static InputStreamReader openReader(byte[] b) {
        int off = 0;
        Charset cs;
        if (b.length >= 3 && (b[0] & 0xFF) == 0xEF && (b[1] & 0xFF) == 0xBB && (b[2] & 0xFF) == 0xBF) {
            off = 3;
            cs = Charset.forName("UTF-8");
        } else if (b.length >= 2 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xFE) {
            off = 2;
            cs = Charset.forName("UTF-16LE");
        } else if (b.length >= 2 && (b[0] & 0xFF) == 0xFE && (b[1] & 0xFF) == 0xFF) {
            off = 2;
            cs = Charset.forName("UTF-16BE");
        } else if (validUtf8(b)) {
            cs = Charset.forName("UTF-8");
        } else {
            cs = declaredCharset(b);
            if (cs == null) cs = fallbackCharset();
        }
        return new InputStreamReader(new ByteArrayInputStream(b, off, b.length - off), cs);
    }

    static Charset fallbackCharset() {
        try {
            return Charset.forName("windows-1255");
        } catch (Exception e) {
            return Charset.forName("ISO-8859-1");
        }
    }

    private static Charset declaredCharset(byte[] b) {
        String head = new String(b, 0, Math.min(b.length, 262144), Charset.forName("ISO-8859-1"));
        Matcher m = Pattern.compile("(?i)CHARSET=\"?([A-Za-z0-9_\\-]+)").matcher(head);
        while (m.find()) {
            String n = m.group(1);
            if (n.equalsIgnoreCase("UTF-8") || n.equalsIgnoreCase("UTF8")) continue;
            try {
                return Charset.forName(n);
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    static boolean validUtf8(byte[] b) {
        int i = 0, n = b.length;
        while (i < n) {
            int c = b[i] & 0xFF;
            int extra;
            if (c < 0x80) {
                i++;
                continue;
            } else if (c >= 0xC2 && c <= 0xDF) extra = 1;
            else if (c >= 0xE0 && c <= 0xEF) extra = 2;
            else if (c >= 0xF0 && c <= 0xF4) extra = 3;
            else return false;
            if (i + extra > n - 1) return false;
            for (int k = 1; k <= extra; k++) {
                if ((b[i + k] & 0xC0) != 0x80) return false;
            }
            i += extra + 1;
        }
        return true;
    }

    // ---------------------------------------------------------------- lines

    private static String header(String line) {
        int c = line.indexOf(':');
        return (c >= 0 ? line.substring(0, c) : line).toUpperCase();
    }

    private static boolean isQp(String line) {
        return header(line).contains("QUOTED-PRINTABLE");
    }

    private static boolean isB64(String line) {
        return B64_HEADER.matcher(header(line)).find();
    }

    private static Prop parseProp(String line) {
        int colon = -1;
        boolean q = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') q = !q;
            else if (ch == ':' && !q) {
                colon = i;
                break;
            }
        }
        if (colon <= 0) return null;
        List<String> parts = splitQuoted(line.substring(0, colon), ';');
        String full = parts.get(0).trim();
        Prop p = new Prop();
        p.value = line.substring(colon + 1);
        int dot = full.indexOf('.');
        if (dot >= 0) {
            p.group = full.substring(0, dot).toLowerCase();
            p.name = full.substring(dot + 1).toUpperCase();
        } else {
            p.name = full.toUpperCase();
        }
        for (int i = 1; i < parts.size(); i++) {
            String s = parts.get(i).trim();
            if (s.length() == 0) continue;
            int eq = s.indexOf('=');
            if (eq < 0) {
                addToken(p, s);
                continue;
            }
            String key = s.substring(0, eq).trim().toUpperCase();
            String val = stripQuotes(s.substring(eq + 1).trim());
            if (key.equals("TYPE")) {
                for (String t : val.split(",")) addToken(p, stripQuotes(t.trim()));
            } else if (key.equals("ENCODING")) {
                String u = val.toUpperCase();
                if (u.equals("QUOTED-PRINTABLE")) p.qp = true;
                else if (u.equals("BASE64") || u.equals("B")) p.b64 = true;
            } else if (key.equals("CHARSET")) {
                p.charset = val;
            } else if (key.equals("PREF")) {
                if (val.length() == 0 || val.equals("1")) p.primary = true;
            }
        }
        return p;
    }

    private static void addToken(Prop p, String raw) {
        if (raw.length() == 0) return;
        String u = raw.toUpperCase();
        if (u.equals("QUOTED-PRINTABLE")) p.qp = true;
        else if (u.equals("BASE64")) p.b64 = true;
        else if (u.equals("PREF")) p.primary = true;
        else {
            p.types.add(u);
            if (u.startsWith("X-") && p.customType == null && raw.length() > 2) {
                p.customType = raw.substring(2);
            }
        }
    }

    private static String stripQuotes(String s) {
        if (s.length() >= 2 && s.charAt(0) == '"' && s.charAt(s.length() - 1) == '"') {
            return s.substring(1, s.length() - 1);
        }
        return s;
    }

    private static List<String> splitQuoted(String s, char sep) {
        List<String> out = new ArrayList<String>();
        StringBuilder sb = new StringBuilder();
        boolean q = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"') q = !q;
            if (c == sep && !q) {
                out.add(sb.toString());
                sb.setLength(0);
            } else {
                sb.append(c);
            }
        }
        out.add(sb.toString());
        return out;
    }

    // ---------------------------------------------------------------- value decoding

    private static List<String> splitUnescaped(String s, char sep) {
        List<String> out = new ArrayList<String>();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                sb.append(c).append(s.charAt(++i));
            } else if (c == sep) {
                out.add(sb.toString());
                sb.setLength(0);
            } else {
                sb.append(c);
            }
        }
        out.add(sb.toString());
        return out;
    }

    static String unescape(String s) {
        if (s.indexOf('\\') < 0) return s;
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char n = s.charAt(++i);
                switch (n) {
                    case 'n':
                    case 'N':
                        sb.append('\n');
                        break;
                    case '\\':
                    case ';':
                    case ',':
                    case ':':
                        sb.append(n);
                        break;
                    default:
                        sb.append('\\').append(n);
                }
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    static String qpDecode(String s, String charset) {
        Charset cs = null;
        if (charset != null) {
            try {
                cs = Charset.forName(charset);
            } catch (Exception ignored) {
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '=' && i + 2 < s.length() + 0 + 0 && i + 2 <= s.length() - 1) {
                int h1 = Character.digit(s.charAt(i + 1), 16);
                int h2 = Character.digit(s.charAt(i + 2), 16);
                if (h1 >= 0 && h2 >= 0) {
                    out.write(h1 * 16 + h2);
                    i += 2;
                    continue;
                }
            }
            if (c < 128) {
                out.write(c);
            } else {
                byte[] b = String.valueOf(c).getBytes(cs != null ? cs : Charset.forName("UTF-8"));
                out.write(b, 0, b.length);
            }
        }
        byte[] bytes = out.toByteArray();
        if (cs != null) return new String(bytes, cs);
        if (validUtf8(bytes)) return new String(bytes, Charset.forName("UTF-8"));
        return new String(bytes, fallbackCharset());
    }

    private static String text(Prop p, String raw) {
        return p.qp ? qpDecode(raw, p.charset) : unescape(raw);
    }

    private static List<String> split(Prop p, char sep) {
        List<String> out = new ArrayList<String>();
        for (String s : splitUnescaped(p.value, sep)) out.add(text(p, s));
        return out;
    }

    private static String g(List<String> l, int i) {
        return i < l.size() ? l.get(i).trim() : "";
    }

    static byte[] base64(String s) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(s.length() * 3 / 4);
        int buf = 0, bits = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            int v;
            if (c >= 'A' && c <= 'Z') v = c - 'A';
            else if (c >= 'a' && c <= 'z') v = c - 'a' + 26;
            else if (c >= '0' && c <= '9') v = c - '0' + 52;
            else if (c == '+' || c == '-') v = 62;
            else if (c == '/' || c == '_') v = 63;
            else if (c == '=') break;
            else continue;
            buf = (buf << 6) | v;
            bits += 6;
            if (bits >= 8) {
                bits -= 8;
                out.write((buf >> bits) & 0xFF);
                buf &= (1 << bits) - 1;
            }
        }
        return out.toByteArray();
    }

    static String normDate(String s) {
        if (s == null) return null;
        s = s.trim();
        int t = s.indexOf('T');
        if (t >= 0) s = s.substring(0, t);
        String d = s.replaceAll("[^0-9]", "");
        if (s.startsWith("--") && d.length() == 4) {
            return "--" + d.substring(0, 2) + "-" + d.substring(2);
        }
        if (d.length() == 8) {
            String y = d.substring(0, 4), m = d.substring(4, 6), day = d.substring(6);
            if (y.equals("0000") || y.equals("1604")) return "--" + m + "-" + day;
            return y + "-" + m + "-" + day;
        }
        return null;
    }

    // ---------------------------------------------------------------- card building

    private void emit(String line) {
        Prop p = parseProp(line);
        if (p == null) return;
        if (p.name.equals("BEGIN")) {
            if (p.value.trim().equalsIgnoreCase("VCARD")) {
                if (card != null) finish();
                card = new Card();
                groupLabels = new HashMap<String, String>();
            }
            return;
        }
        if (p.name.equals("END")) {
            if (p.value.trim().equalsIgnoreCase("VCARD") && card != null) finish();
            return;
        }
        if (p.name.equals("VERSION")) {
            v21 = p.value.trim().startsWith("2.1");
            return;
        }
        if (card == null) return;
        handle(card, p);
    }

    private void finish() {
        Card c = card;
        card = null;
        if (c.title.length() > 0) {
            if (c.orgs.isEmpty()) {
                Org o = new Org();
                o.title = c.title;
                c.orgs.add(o);
            } else if (c.orgs.get(0).title.length() == 0) {
                c.orgs.get(0).title = c.title;
            }
        }
        for (Item it : c.phones) resolve(it);
        for (Item it : c.emails) resolve(it);
        for (Item it : c.urls) resolve(it);
        for (Addr it : c.addrs) resolve(it);
        if (c.hasContent()) result.add(c);
    }

    private void resolve(Item it) {
        if (it.group != null) it.label = groupLabels.get(it.group);
    }

    private Item item(Prop p, String v) {
        Item it = new Item();
        it.value = v;
        it.types.addAll(p.types);
        it.customType = p.customType;
        it.group = p.group;
        it.primary = p.primary;
        return it;
    }

    private void handle(Card c, Prop p) {
        String n = p.name;
        if (n.equals("N")) {
            List<String> v = split(p, ';');
            c.family = g(v, 0);
            c.given = g(v, 1);
            c.middle = g(v, 2);
            c.prefix = g(v, 3);
            c.suffix = g(v, 4);
        } else if (n.equals("FN")) {
            c.fn = text(p, p.value).trim();
        } else if (n.equals("NICKNAME") || n.equals("X-NICKNAME")) {
            for (String s : split(p, ',')) {
                s = s.trim();
                if (s.length() > 0 && !c.nicknames.contains(s)) c.nicknames.add(s);
            }
        } else if (n.equals("X-PHONETIC-FIRST-NAME")) {
            c.phGiven = text(p, p.value).trim();
        } else if (n.equals("X-PHONETIC-MIDDLE-NAME")) {
            c.phMiddle = text(p, p.value).trim();
        } else if (n.equals("X-PHONETIC-LAST-NAME")) {
            c.phFamily = text(p, p.value).trim();
        } else if (n.equals("TEL")) {
            String v = text(p, p.value).trim();
            if (v.regionMatches(true, 0, "tel:", 0, 4)) v = v.substring(4).trim();
            if (v.length() > 0) c.phones.add(item(p, v));
        } else if (n.equals("EMAIL")) {
            String v = text(p, p.value).trim();
            if (v.regionMatches(true, 0, "mailto:", 0, 7)) v = v.substring(7).trim();
            if (v.length() > 0) c.emails.add(item(p, v));
        } else if (n.equals("URL")) {
            String v = text(p, p.value).trim();
            if (v.length() > 0) c.urls.add(item(p, v));
        } else if (n.equals("ADR")) {
            List<String> v = split(p, ';');
            Addr a = new Addr();
            a.pobox = g(v, 0);
            a.ext = g(v, 1);
            a.street = g(v, 2);
            a.city = g(v, 3);
            a.region = g(v, 4);
            a.postcode = g(v, 5);
            a.country = g(v, 6);
            a.types.addAll(p.types);
            a.customType = p.customType;
            a.group = p.group;
            a.primary = p.primary;
            if (a.pobox.length() + a.ext.length() + a.street.length() + a.city.length()
                    + a.region.length() + a.postcode.length() + a.country.length() > 0) {
                c.addrs.add(a);
            }
        } else if (n.equals("ORG")) {
            List<String> v = split(p, ';');
            Org o = new Org();
            o.company = g(v, 0);
            StringBuilder d = new StringBuilder();
            for (int i = 1; i < v.size(); i++) {
                String s = v.get(i).trim();
                if (s.length() > 0) {
                    if (d.length() > 0) d.append(' ');
                    d.append(s);
                }
            }
            o.dept = d.toString();
            if (o.company.length() > 0 || o.dept.length() > 0) c.orgs.add(o);
        } else if (n.equals("TITLE")) {
            if (c.title.length() == 0) c.title = text(p, p.value).trim();
        } else if (n.equals("NOTE")) {
            String t = text(p, p.value);
            if (t.trim().length() > 0) c.note = (c.note == null) ? t : c.note + "\n" + t;
        } else if (n.equals("BDAY")) {
            String d = normDate(text(p, p.value));
            if (d != null) c.birthday = d;
        } else if (n.equals("ANNIVERSARY") || n.equals("X-ANNIVERSARY")) {
            String d = normDate(text(p, p.value));
            if (d != null) c.anniversary = d;
        } else if (n.equals("PHOTO")) {
            if (c.photo != null) return;
            byte[] b = null;
            String v = p.value.trim();
            if (v.regionMatches(true, 0, "data:", 0, 5)) {
                int comma = v.indexOf(',');
                if (comma > 0 && v.substring(0, comma).toLowerCase().contains("base64")) {
                    b = base64(v.substring(comma + 1));
                }
            } else if (p.b64) {
                b = base64(v);
            }
            if (b != null && b.length > 0 && photoFilter != null) b = photoFilter.filter(b);
            if (b != null && b.length > 0) c.photo = b;
        } else if (IM_PROPS.containsKey(n)) {
            String v = text(p, p.value).trim();
            if (v.length() > 0) {
                Item it = item(p, v);
                it.proto = IM_PROPS.get(n);
                c.ims.add(it);
            }
        } else if (n.equals("IMPP")) {
            String v = text(p, p.value).trim();
            int col = v.indexOf(':');
            if (col > 0 && col < v.length() - 1) {
                Item it = item(p, v.substring(col + 1));
                String proto = v.substring(0, col).toUpperCase();
                it.proto = proto.equals("XMPP") ? "JABBER" : proto;
                c.ims.add(it);
            }
        } else if (n.equals("X-ANDROID-CUSTOM")) {
            List<String> v = split(p, ';');
            if (v.size() >= 2) c.custom.add(v.toArray(new String[0]));
        } else if (n.equals("X-ABLABEL")) {
            if (p.group != null) {
                String l = text(p, p.value).trim();
                if (l.startsWith("_$!<") && l.endsWith(">!$_")) l = l.substring(4, l.length() - 4);
                if (l.length() > 0) groupLabels.put(p.group, l);
            }
        }
    }
}
