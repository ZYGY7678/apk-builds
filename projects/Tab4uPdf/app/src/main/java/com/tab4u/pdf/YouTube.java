package com.tab4u.pdf;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * שני שלבים נפרדים:
 *  1. findLink  - מוצא את הקישור המדויק לשיר ביוטיוב (חיפוש + דירוג התוצאות לפי שם השיר והזמר).
 *  2. resolve + download - "כלי ההורדה": מקבל קישור, משיג זרם שמע שעובד ומוריד אותו.
 *
 * למה היה 403: יוטיוב דורש היום PO token בקישורי ההורדה הישירים של הלקוחות ANDROID_VR ו-IOS.
 * בלי הטוקן שרת הווידאו מחזיר 403. לכן הלקוחות כאן הם אלה שלא דורשים טוקן (VISIONOS, IOS_PRODUCER),
 * ובנוסף גיבוי דרך HLS (שגם הוא לא דורש טוקן). כל זרם נבדק בבקשה קצרה לפני ההורדה,
 * ואם הוא נחסם עוברים ללקוח הבא.
 *
 * יוטיוב משנים דברים מדי פעם — אם זה מפסיק לעבוד, מעדכנים את הגרסאות בטבלה CLIENTS.
 */
final class YouTube {

    interface Cancel { boolean isCancelled(); }

    static final class Stream {
        String url, mime, ext, ua, client;
        long size;
        int clientIndex;
        boolean hls;
        String hlsInit;
        List<String> hlsSegs;
    }

    static final class Candidate {
        String id, title = "", channel = "";
        int secs;
    }

    private static final class Client {
        final String name, version, ua, extra;
        final int id;
        final boolean hlsOnly; // הקישורים הישירים שלו דורשים PO token
        Client(String name, int id, String version, String ua, String extra, boolean hlsOnly) {
            this.name = name; this.id = id; this.version = version; this.ua = ua;
            this.extra = extra; this.hlsOnly = hlsOnly;
        }
    }

    // לפי הסדר: מנסה את הראשון, אם נכשל (או נחסם) עובר לבא.
    private static final Client[] CLIENTS = new Client[]{
            new Client("VISIONOS", 101, "1.02",
                    "Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7_3) AppleWebKit/605.1.15 (KHTML, like Gecko) "
                            + "Version/26.0 Safari/605.1.15",
                    "{\"deviceMake\":\"Apple\",\"deviceModel\":\"RealityDevice17,1\",\"osName\":\"visionOS\","
                            + "\"osVersion\":\"26.5.23O471\"}", false),
            new Client("IOS_PRODUCER", 92, "0.147.945",
                    "com.google.ios.youtubeproducer/0.147.945 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)",
                    "{\"deviceMake\":\"Apple\",\"deviceModel\":\"iPhone16,2\",\"osName\":\"iPhone\","
                            + "\"osVersion\":\"18.3.2.22D82\"}", false),
            new Client("ANDROID_VR", 28, "1.65.10",
                    "com.google.android.apps.youtube.vr.oculus/1.65.10 "
                            + "(Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
                    "{\"deviceMake\":\"Oculus\",\"deviceModel\":\"Quest 3\",\"osName\":\"Android\","
                            + "\"osVersion\":\"12L\",\"androidSdkVersion\":32}", true)
    };

    private static final String WEB_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) "
                    + "Chrome/124.0.0.0 Safari/537.36";
    private static final String WEB_VERSION = "2.20260708.00.00";
    private static final String WEB_COOKIE = "SOCS=CAI; CONSENT=YES+1";
    private static final String SEARCH_FILTER = "EgIQAQ%3D%3D"; // סינון: סרטונים בלבד

    private static final int CHUNK = 4 * 1024 * 1024;

    private static volatile String visitorData;

    private YouTube() { }

    static int clientCount() { return CLIENTS.length; }

    static String watchUrl(String id) { return "https://www.youtube.com/watch?v=" + id; }

    // =====================================================================
    // שלב 1: מציאת הקישור המדויק לשיר
    // =====================================================================

    /** מחזיר קישור מלא לסרטון המתאים ביותר לשיר, או null אם לא נמצא כלום. */
    static String findLink(String song, String artist) throws Exception {
        String q = song;
        if (artist != null && !artist.isEmpty() && !song.contains(artist)) q += " " + artist;

        List<Candidate> list = null;
        Exception err = null;
        try {
            list = searchPage(q);
        } catch (Exception e) {
            err = e;
        }
        if (list == null || list.isEmpty()) {
            try {
                list = searchApi(q);
                err = null;
            } catch (Exception e) {
                if (err == null) err = e;
            }
        }
        if (list == null || list.isEmpty()) {
            if (err != null) throw err;
            return null;
        }
        Candidate best = pick(list, song, artist);
        return best == null ? null : watchUrl(best.id);
    }

    private static List<Candidate> searchPage(String query) throws Exception {
        String url = "https://www.youtube.com/results?search_query="
                + URLEncoder.encode(query, "UTF-8") + "&sp=" + SEARCH_FILTER;
        HttpURLConnection c = open(url);
        c.setRequestProperty("User-Agent", WEB_UA);
        c.setRequestProperty("Accept-Language", "he-IL,he;q=0.9,en;q=0.8");
        c.setRequestProperty("Cookie", WEB_COOKIE);
        int code = c.getResponseCode();
        if (code != 200) throw new IOException("חיפוש ביוטיוב נכשל (HTTP " + code + ")");
        String html = readAll(c.getInputStream());
        rememberVisitor(html);

        int i = html.indexOf("var ytInitialData = ");
        if (i < 0) return new ArrayList<Candidate>();
        Object v = new JSONTokener(html.substring(i + "var ytInitialData = ".length())).nextValue();
        return parseCandidates((JSONObject) v);
    }

    /** גיבוי: חיפוש דרך ה-API הפנימי של יוטיוב (אם דף התוצאות לא הכיל נתונים). */
    private static List<Candidate> searchApi(String query) throws Exception {
        JSONObject cl = new JSONObject();
        cl.put("clientName", "WEB");
        cl.put("clientVersion", WEB_VERSION);
        cl.put("hl", "he");
        cl.put("gl", "IL");
        JSONObject body = new JSONObject();
        body.put("context", new JSONObject().put("client", cl));
        body.put("query", query);
        body.put("params", java.net.URLDecoder.decode(SEARCH_FILTER, "UTF-8"));
        String text = post("https://www.youtube.com/youtubei/v1/search?prettyPrint=false",
                body.toString(), WEB_UA, "1", WEB_VERSION, WEB_COOKIE);
        rememberVisitor(text);
        return parseCandidates(new JSONObject(text));
    }

    static List<Candidate> parseCandidates(JSONObject root) {
        List<Candidate> out = new ArrayList<Candidate>();
        JSONObject n = root.optJSONObject("contents");
        if (n != null) n = n.optJSONObject("twoColumnSearchResultsRenderer");
        if (n != null) n = n.optJSONObject("primaryContents");
        if (n != null) n = n.optJSONObject("sectionListRenderer");
        JSONArray sections = n == null ? null : n.optJSONArray("contents");
        if (sections == null) return out;
        for (int s = 0; s < sections.length(); s++) {
            JSONObject isr = sections.optJSONObject(s);
            if (isr == null) continue;
            isr = isr.optJSONObject("itemSectionRenderer");
            if (isr == null) continue;
            JSONArray items = isr.optJSONArray("contents");
            if (items == null) continue;
            for (int k = 0; k < items.length(); k++) {
                JSONObject it = items.optJSONObject(k);
                JSONObject vr = it == null ? null : it.optJSONObject("videoRenderer");
                if (vr == null) continue;
                String id = vr.optString("videoId", "");
                if (id.length() != 11) continue;
                int secs = parseDuration(runsText(vr.optJSONObject("lengthText")));
                if (secs == 0) continue; // שידור חי
                Candidate c = new Candidate();
                c.id = id;
                c.secs = secs;
                c.title = runsText(vr.optJSONObject("title"));
                String ch = runsText(vr.optJSONObject("ownerText"));
                if (ch.isEmpty()) ch = runsText(vr.optJSONObject("longBylineText"));
                c.channel = ch;
                out.add(c);
            }
        }
        return out;
    }

    private static final String[] BAD = {
            "live", "הופעה", "הופעה חיה", "cover", "קאבר", "karaoke", "קריוקי", "instrumental", "אינסטרומנטל",
            "reaction", "remix", "רימיקס", "8d", "slowed", "nightcore", "tutorial", "lesson", "שיעור",
            "chords", "אקורדים", "playback", "פלייבק", "ringtone", "רינגטון"
    };
    private static final String[] GOOD = {"official", "רשמי", "audio", "אודיו", "lyrics", "מילים"};

    /** בוחר את התוצאה המתאימה ביותר: שם השיר, הזמר, בלי הופעות/קאברים/קריוקי, אורך סביר לשיר. */
    static Candidate pick(List<Candidate> list, String song, String artist) {
        String qn = norm(song + " " + (artist == null ? "" : artist));
        String[] songTok = tokens(song);
        String[] artTok = tokens(artist);
        Candidate best = null;
        long bestScore = Long.MIN_VALUE;
        for (int i = 0; i < list.size(); i++) {
            Candidate c = list.get(i);
            long sc = score(c, songTok, artTok, qn) * 10L - i; // שוויון: התוצאה הראשונה של יוטיוב
            if (sc > bestScore) { bestScore = sc; best = c; }
        }
        return best;
    }

    private static int score(Candidate c, String[] songTok, String[] artTok, String qn) {
        String t = norm(c.title), ch = norm(c.channel);
        int s = 0;
        for (String tk : songTok) if (t.contains(tk)) s += 4;
        for (String tk : artTok) {
            if (t.contains(tk)) s += 2;
            else if (ch.contains(tk)) s += 3;
        }
        for (String w : BAD) if (!hasWord(qn, w) && hasWord(t, w)) s -= 8;
        for (String w : GOOD) if (hasWord(t, w)) s += 1;
        if (ch.endsWith(" topic")) s += 2;
        if (c.secs < 60 || c.secs > 15 * 60) s -= 10;
        else if (c.secs > 8 * 60) s -= 2;
        return s;
    }

    private static boolean hasWord(String text, String w) {
        return (" " + text + " ").contains(" " + norm(w) + " ");
    }

    private static String[] tokens(String s) {
        List<String> out = new ArrayList<String>();
        for (String p : norm(s == null ? "" : s).split(" ")) if (p.length() >= 2) out.add(p);
        return out.toArray(new String[0]);
    }

    private static String norm(String s) {
        if (s == null) return "";
        s = s.toLowerCase(Locale.ROOT);
        s = s.replaceAll("[\\u0591-\\u05C7]", "");        // ניקוד וטעמים
        s = s.replaceAll("[^\\p{L}\\p{N}]+", " ");
        return s.trim();
    }

    private static String runsText(JSONObject o) {
        if (o == null) return "";
        String st = o.optString("simpleText", "");
        if (!st.isEmpty()) return st;
        JSONArray runs = o.optJSONArray("runs");
        if (runs == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < runs.length(); i++) {
            JSONObject r = runs.optJSONObject(i);
            if (r != null) sb.append(r.optString("text", ""));
        }
        return sb.toString();
    }

    private static int parseDuration(String s) {
        if (s == null || s.isEmpty()) return 0;
        String[] p = s.split(":");
        int total = 0;
        try {
            for (String x : p) total = total * 60 + Integer.parseInt(x.trim());
        } catch (Exception e) {
            return 0;
        }
        return total;
    }

    private static void rememberVisitor(String text) {
        Matcher m = Pattern.compile("\"visitorData\":\"([^\"]+)\"").matcher(text);
        if (m.find()) visitorData = m.group(1);
    }

    // =====================================================================
    // שלב 2: כלי ההורדה - מקבל קישור, משיג זרם שמע שעובד
    // =====================================================================

    static String videoId(String link) {
        if (link == null) return null;
        link = link.trim();
        if (link.matches("[A-Za-z0-9_-]{11}")) return link;
        Matcher m = Pattern.compile("(?:[?&]v=|youtu\\.be/|/shorts/|/embed/)([A-Za-z0-9_-]{11})").matcher(link);
        return m.find() ? m.group(1) : null;
    }

    /**
     * מחזיר זרם שמע שנבדק ועובד, החל מהלקוח fromClient.
     * אם ההורדה עצמה נכשלה, קוראים שוב עם clientIndex+1 כדי לנסות לקוח אחר.
     */
    static Stream resolve(String link, int fromClient) throws IOException {
        String id = videoId(link);
        if (id == null) throw new IOException("קישור לא תקין: " + link);
        StringBuilder err = new StringBuilder();
        for (int i = fromClient; i < CLIENTS.length; i++) {
            Client c = CLIENTS[i];
            try {
                Stream s = tryClient(c, i, id);
                if (s != null) return s;
                err.append(err.length() > 0 ? "; " : "").append(c.name).append(": אין זרם שמע");
            } catch (Exception e) {
                err.append(err.length() > 0 ? "; " : "").append(c.name).append(": ").append(e.getMessage());
            }
        }
        throw new IOException(err.length() == 0 ? "אין לקוח זמין" : err.toString());
    }

    private static Stream tryClient(Client c, int index, String videoId) throws Exception {
        JSONObject cl = new JSONObject();
        cl.put("clientName", c.name);
        cl.put("clientVersion", c.version);
        cl.put("userAgent", c.ua);
        cl.put("hl", "en");
        cl.put("timeZone", "UTC");
        cl.put("utcOffsetMinutes", 0);
        String vd = visitorData;
        if (vd != null) cl.put("visitorData", vd);
        JSONObject extra = new JSONObject(c.extra);
        for (Iterator<String> it = extra.keys(); it.hasNext(); ) {
            String k = it.next();
            cl.put(k, extra.get(k));
        }
        JSONObject body = new JSONObject();
        body.put("context", new JSONObject().put("client", cl));
        body.put("videoId", videoId);
        body.put("playbackContext", new JSONObject().put("contentPlaybackContext",
                new JSONObject().put("html5Preference", "HTML5_PREF_WANTS")));
        body.put("contentCheckOk", true);
        body.put("racyCheckOk", true);

        String text = post("https://www.youtube.com/youtubei/v1/player?prettyPrint=false",
                body.toString(), c.ua, String.valueOf(c.id), c.version, null);

        JSONObject root = new JSONObject(text);
        JSONObject ps = root.optJSONObject("playabilityStatus");
        if (ps != null && !"OK".equals(ps.optString("status"))) {
            throw new IOException(ps.optString("status") + " " + ps.optString("reason"));
        }
        JSONObject sd = root.optJSONObject("streamingData");
        if (sd == null) return null;

        String why = "";
        if (!c.hlsOnly) {
            Stream s = directStream(c, sd);
            if (s != null) {
                s.client = c.name;
                s.clientIndex = index;
                int code = probe(s);
                if (code == 200 || code == 206) return s;
                why = "קישור ישיר נחסם (HTTP " + code + ")";
            }
        }
        String hls = sd.optString("hlsManifestUrl", "");
        if (!hls.isEmpty()) {
            try {
                Stream s = hlsStream(c, hls);
                s.client = c.name;
                s.clientIndex = index;
                return s;
            } catch (Exception e) {
                why += (why.isEmpty() ? "" : ", ") + "HLS: " + e.getMessage();
            }
        }
        if (!why.isEmpty()) throw new IOException(why);
        return null;
    }

    private static Stream directStream(Client c, JSONObject sd) throws Exception {
        JSONArray fm = sd.optJSONArray("adaptiveFormats");
        if (fm == null) return null;
        JSONObject best = null;
        long bestScore = -1;
        for (int i = 0; i < fm.length(); i++) {
            JSONObject f = fm.getJSONObject(i);
            String mime = f.optString("mimeType", "");
            if (!mime.startsWith("audio/") || !f.has("url")) continue;
            if (f.optBoolean("isDrc", false)) continue;
            JSONObject at = f.optJSONObject("audioTrack");
            if (at != null && !at.optBoolean("audioIsDefault", true)) continue; // דיבוב בשפה אחרת
            boolean mp4 = mime.startsWith("audio/mp4");
            long score = (mp4 ? 10000000L : 0L)
                    + (f.optInt("itag") == 140 ? 5000000L : f.optLong("bitrate", 0));
            if (score > bestScore) { bestScore = score; best = f; }
        }
        if (best == null) return null;

        Stream s = new Stream();
        s.url = best.getString("url");
        s.ua = c.ua;
        String mime = best.optString("mimeType", "");
        if (mime.startsWith("audio/mp4")) { s.mime = "audio/mp4"; s.ext = "m4a"; }
        else { s.mime = "audio/webm"; s.ext = "webm"; }
        try { s.size = Long.parseLong(best.optString("contentLength", "0")); } catch (Exception e) { s.size = 0; }
        return s;
    }

    /** בקשה קצרה (2 בתים) כדי לוודא שהקישור לא נחסם, לפני שיוצרים קובץ. */
    private static int probe(Stream s) throws IOException {
        HttpURLConnection h = open(s.url);
        h.setRequestProperty("User-Agent", s.ua);
        h.setRequestProperty("Range", "bytes=0-1");
        int code = h.getResponseCode();
        try {
            InputStream is = code >= 400 ? h.getErrorStream() : h.getInputStream();
            if (is != null) is.close();
        } catch (IOException ignored) { }
        h.disconnect();
        return code;
    }

    // ---------- HLS (גיבוי, לא דורש PO token) ----------

    private static Stream hlsStream(Client c, String masterUrl) throws IOException {
        String master = httpText(masterUrl, c.ua);
        boolean[] audioOnly = new boolean[1];
        String mediaUrl = hlsPickPlaylist(master, masterUrl, audioOnly);
        if (mediaUrl == null) throw new IOException("אין רשימת נגינה");
        String media = httpText(mediaUrl, c.ua);
        Stream s = new Stream();
        s.ua = c.ua;
        s.url = mediaUrl;
        s.hls = true;
        hlsParseMedia(media, mediaUrl, audioOnly[0], s);
        if (s.hlsSegs.isEmpty()) throw new IOException("רשימת נגינה ריקה");
        return s;
    }

    /** מחזיר כתובת מלאה של רשימת הנגינה של השמע (או הווידאו הנמוך ביותר אם אין שמע נפרד). */
    static String hlsPickPlaylist(String master, String base, boolean[] audioOnly) throws IOException {
        String audioDefault = null, audioAny = null, low = null;
        long lowBw = Long.MAX_VALUE;
        String[] lines = master.split("\r?\n");
        for (int i = 0; i < lines.length; i++) {
            String l = lines[i].trim();
            if (l.startsWith("#EXT-X-MEDIA:") && l.contains("TYPE=AUDIO")) {
                String u = attr(l, "URI");
                if (u == null) continue;
                audioAny = u;
                if ("YES".equalsIgnoreCase(attr(l, "DEFAULT"))) audioDefault = u; // האחרון = איכות גבוהה
            } else if (l.startsWith("#EXT-X-STREAM-INF:")) {
                long bw = Long.MAX_VALUE;
                try { bw = Long.parseLong(attr(l, "BANDWIDTH")); } catch (Exception ignored) { }
                for (int j = i + 1; j < lines.length; j++) {
                    String n = lines[j].trim();
                    if (n.isEmpty() || n.startsWith("#")) continue;
                    if (low == null || bw < lowBw) { low = n; lowBw = bw; }
                    break;
                }
            }
        }
        String pick = audioDefault != null ? audioDefault : audioAny;
        audioOnly[0] = pick != null;
        if (pick == null) pick = low;
        return pick == null ? null : new URL(new URL(base), pick).toString();
    }

    static void hlsParseMedia(String text, String base, boolean audioOnly, Stream s) throws IOException {
        s.hlsSegs = new ArrayList<String>();
        s.hlsInit = null;
        for (String raw : text.split("\r?\n")) {
            String l = raw.trim();
            if (l.isEmpty()) continue;
            if (l.startsWith("#EXT-X-MAP:")) {
                String u = attr(l, "URI");
                if (u != null) s.hlsInit = new URL(new URL(base), u).toString();
            } else if (!l.startsWith("#")) {
                s.hlsSegs.add(new URL(new URL(base), l).toString());
            }
        }
        if (s.hlsInit != null) {
            s.ext = audioOnly ? "m4a" : "mp4";
            s.mime = audioOnly ? "audio/mp4" : "video/mp4";
        } else {
            s.ext = "ts";
            s.mime = "video/mp2t";
        }
    }

    private static String attr(String line, String key) {
        Matcher m = Pattern.compile("[:,]" + key + "=(\"([^\"]*)\"|[^,]*)").matcher(line);
        if (!m.find()) return null;
        return m.group(2) != null ? m.group(2) : m.group(1);
    }

    // ---------- הורדה ----------

    /** מוריד את הזרם אל out. מחזיר מספר בתים שנכתבו. */
    static long download(Stream s, OutputStream out, Cancel cancel) throws IOException {
        long written = 0;
        byte[] buf = new byte[32 * 1024];

        if (s.hls) {
            if (s.hlsInit != null) written += fetchWhole(s.hlsInit, s.ua, out, buf, cancel);
            for (String seg : s.hlsSegs) {
                if (cancel.isCancelled()) throw new IOException("בוטל");
                written += fetchWhole(seg, s.ua, out, buf, cancel);
            }
            return written;
        }

        if (s.size <= 0) { // גודל לא ידוע — בקשה אחת
            HttpURLConnection h = open(s.url);
            h.setRequestProperty("User-Agent", s.ua);
            int code = h.getResponseCode();
            if (code != 200) throw new IOException("הורדה נכשלה (HTTP " + code + ")");
            return copy(h.getInputStream(), out, buf, cancel);
        }

        long pos = 0;
        while (pos < s.size) {
            if (cancel.isCancelled()) throw new IOException("בוטל");
            long end = Math.min(pos + CHUNK, s.size) - 1;
            int tries = 0;
            while (true) {
                try {
                    HttpURLConnection h = open(s.url);
                    h.setRequestProperty("User-Agent", s.ua);
                    h.setRequestProperty("Range", "bytes=" + pos + "-" + end);
                    int code = h.getResponseCode();
                    if (code == 200 && pos == 0) { // השרת התעלם מ-Range ושלח הכול
                        return written + copy(h.getInputStream(), out, buf, cancel);
                    }
                    if (code != 206) throw new IOException("הורדה נכשלה (HTTP " + code + ")");
                    ByteArrayOutputStream chunk = new ByteArrayOutputStream((int) (end - pos + 1));
                    copy(h.getInputStream(), chunk, buf, cancel);
                    if (chunk.size() != end - pos + 1) throw new IOException("חתיכה חלקית");
                    chunk.writeTo(out);
                    written += chunk.size();
                    break;
                } catch (IOException e) {
                    if (cancel.isCancelled() || ++tries >= 3) throw e;
                }
            }
            pos = end + 1;
        }
        return written;
    }

    /** מוריד קובץ קטן (מקטע HLS) לזיכרון ואז כותב, כדי שניסיון חוזר לא ישכפל נתונים. */
    private static long fetchWhole(String url, String ua, OutputStream out, byte[] buf, Cancel cancel)
            throws IOException {
        int tries = 0;
        while (true) {
            try {
                HttpURLConnection h = open(url);
                h.setRequestProperty("User-Agent", ua);
                int code = h.getResponseCode();
                if (code != 200) throw new IOException("הורדה נכשלה (HTTP " + code + ")");
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                copy(h.getInputStream(), bo, buf, cancel);
                bo.writeTo(out);
                return bo.size();
            } catch (IOException e) {
                if (cancel.isCancelled() || ++tries >= 3) throw e;
            }
        }
    }

    private static long copy(InputStream in, OutputStream out, byte[] buf, Cancel cancel) throws IOException {
        long n = 0;
        try {
            int r;
            while ((r = in.read(buf)) != -1) {
                if (cancel.isCancelled()) throw new IOException("בוטל");
                out.write(buf, 0, r);
                n += r;
            }
        } finally {
            try { in.close(); } catch (IOException ignored) { }
        }
        return n;
    }

    // ---------- עזרים ----------

    private static String post(String url, String body, String ua, String clientId, String clientVer,
                               String cookie) throws IOException {
        HttpURLConnection h = open(url);
        h.setRequestMethod("POST");
        h.setDoOutput(true);
        h.setRequestProperty("Content-Type", "application/json");
        h.setRequestProperty("User-Agent", ua);
        h.setRequestProperty("X-YouTube-Client-Name", clientId);
        h.setRequestProperty("X-YouTube-Client-Version", clientVer);
        h.setRequestProperty("Origin", "https://www.youtube.com");
        String vd = visitorData;
        if (vd != null) h.setRequestProperty("X-Goog-Visitor-Id", vd);
        if (cookie != null) h.setRequestProperty("Cookie", cookie);
        OutputStream os = h.getOutputStream();
        os.write(body.getBytes("UTF-8"));
        os.close();

        int code = h.getResponseCode();
        InputStream is = code >= 400 ? h.getErrorStream() : h.getInputStream();
        String text = is == null ? "" : readAll(is);
        if (code != 200) {
            String msg = "";
            try {
                msg = new JSONObject(text).getJSONObject("error").optString("message", "");
            } catch (Exception ignored) { }
            if (msg.length() > 100) msg = msg.substring(0, 100);
            throw new IOException("HTTP " + code + (msg.isEmpty() ? "" : " " + msg));
        }
        return text;
    }

    private static String httpText(String url, String ua) throws IOException {
        HttpURLConnection h = open(url);
        h.setRequestProperty("User-Agent", ua);
        int code = h.getResponseCode();
        if (code != 200) throw new IOException("HTTP " + code);
        return readAll(h.getInputStream());
    }

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setInstanceFollowRedirects(true);
        return c;
    }

    private static String readAll(InputStream in) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] b = new byte[16 * 1024];
        int r;
        try {
            while ((r = in.read(b)) != -1) bo.write(b, 0, r);
        } finally {
            try { in.close(); } catch (IOException ignored) { }
        }
        return bo.toString("UTF-8");
    }
}