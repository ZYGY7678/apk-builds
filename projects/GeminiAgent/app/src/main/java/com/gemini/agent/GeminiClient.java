package com.gemini.agent;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class GeminiClient {

    public static class StopException extends RuntimeException {
        public StopException() { super("stopped"); }
    }

    private static final Pattern RETRY = Pattern.compile("\"retryDelay\"\\s*:\\s*\"(\\d+(?:\\.\\d+)?)s\"");

    /** Sends one stateless request. Rotates keys on quota errors. Returns the model's text. */
    public static String generate(String model, String system, String user, String jpegB64) throws Exception {
        if (model.startsWith("models/")) model = model.substring(7);
        String body = buildBody(system, user, jpegB64);
        int attempts = 0;

        while (true) {
            if (AgentService.stopRequested) throw new StopException();

            int idx = KeyPool.next();
            if (idx < 0) {
                long w = KeyPool.waitMs();
                if (w < 0) throw new Exception("לא הוזן אף מפתח");
                AgentLog.add("⏳ כל המפתחות במכסה. ממתין כ-" + (w / 1000 + 1) + " שניות...");
                sleepStop(Math.min(w + 500, 10000));
                continue;
            }
            if (++attempts > 60) throw new Exception("יותר מדי ניסיונות כושלים ברצף");

            int code;
            String resp;
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(
                        "https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent").openConnection();
                c.setRequestMethod("POST");
                c.setConnectTimeout(20000);
                c.setReadTimeout(90000);
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                c.setRequestProperty("x-goog-api-key", KeyPool.key(idx));
                OutputStream os = c.getOutputStream();
                os.write(body.getBytes("UTF-8"));
                os.close();
                code = c.getResponseCode();
                InputStream is = (code >= 200 && code < 300) ? c.getInputStream() : c.getErrorStream();
                resp = readAll(is);
                c.disconnect();
            } catch (IOException e) {
                AgentLog.add("⚠ שגיאת רשת: " + e.getMessage());
                sleepStop(3000);
                continue;
            }

            if (code >= 200 && code < 300) {
                String text = extractText(resp);
                if (text.length() == 0) {
                    throw new Exception("תשובה ריקה מהמודל: " + clip(resp, 200));
                }
                return text;
            }

            if (code == 429) {
                long ms = 30000;
                if (resp.contains("PerDay") || resp.contains("per day")) {
                    ms = 3600000L;
                } else {
                    Matcher m = RETRY.matcher(resp);
                    if (m.find()) {
                        try { ms = (long) (Double.parseDouble(m.group(1)) * 1000) + 1000; } catch (Exception ignored) { }
                    }
                }
                KeyPool.cooldown(idx, ms);
                AgentLog.add("🔑 מפתח " + (idx + 1) + " חרג מהמכסה (" + (ms / 1000) + " שנ'), עובר למפתח הבא");
                continue;
            }

            if (code == 400 && (resp.contains("API_KEY_INVALID") || resp.contains("API key not valid"))) {
                KeyPool.cooldown(idx, 24L * 3600000L);
                AgentLog.add("🔑 מפתח " + (idx + 1) + " לא תקין, מדלג עליו");
                continue;
            }
            if (code == 401 || code == 403) {
                KeyPool.cooldown(idx, 24L * 3600000L);
                AgentLog.add("🔑 מפתח " + (idx + 1) + " נדחה (" + code + "), מדלג עליו");
                continue;
            }
            if (code >= 500) {
                AgentLog.add("⚠ שרת גוגל " + code + ", מנסה שוב");
                sleepStop(2000);
                continue;
            }
            throw new Exception("HTTP " + code + ": " + clip(resp, 300));
        }
    }

    private static String buildBody(String system, String user, String jpegB64) throws Exception {
        JSONObject root = new JSONObject();
        root.put("systemInstruction", new JSONObject().put("parts", new JSONArray().put(new JSONObject().put("text", system))));
        JSONArray parts = new JSONArray();
        parts.put(new JSONObject().put("text", user));
        if (jpegB64 != null) {
            parts.put(new JSONObject().put("inline_data",
                    new JSONObject().put("mime_type", "image/jpeg").put("data", jpegB64)));
        }
        root.put("contents", new JSONArray().put(new JSONObject().put("role", "user").put("parts", parts)));
        root.put("generationConfig", new JSONObject()
                .put("responseMimeType", "application/json")
                .put("temperature", 0.2));
        return root.toString();
    }

    private static String extractText(String resp) {
        try {
            JSONObject o = new JSONObject(resp);
            JSONArray cands = o.optJSONArray("candidates");
            if (cands == null || cands.length() == 0) return "";
            JSONObject content = cands.getJSONObject(0).optJSONObject("content");
            if (content == null) return "";
            JSONArray parts = content.optJSONArray("parts");
            if (parts == null) return "";
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < parts.length(); i++) {
                JSONObject p = parts.getJSONObject(i);
                if (p.optBoolean("thought", false)) continue;
                sb.append(p.optString("text", ""));
            }
            return sb.toString().trim();
        } catch (Exception e) {
            return "";
        }
    }

    private static String readAll(InputStream is) throws IOException {
        if (is == null) return "";
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = is.read(buf)) > 0) bo.write(buf, 0, n);
        is.close();
        return bo.toString("UTF-8");
    }

    private static void sleepStop(long ms) {
        long end = System.currentTimeMillis() + ms;
        while (System.currentTimeMillis() < end) {
            if (AgentService.stopRequested) throw new StopException();
            try { Thread.sleep(250); } catch (InterruptedException e) { return; }
        }
    }

    static String clip(String s, int n) {
        return s.length() <= n ? s : s.substring(0, n) + "…";
    }
}