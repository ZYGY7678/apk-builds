package com.aiask;

import android.os.Build;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONArray;
import org.json.JSONObject;

public class Gemini {
    public static final String MODEL = "gemini-flash-lite-latest";

    public static String ask(String key, String system, JSONArray contents) throws Exception {
        JSONObject body = new JSONObject();
        body.put("systemInstruction", new JSONObject().put("parts",
                new JSONArray().put(new JSONObject().put("text", system))));
        body.put("contents", contents);

        URL u = new URL("https://generativelanguage.googleapis.com/v1beta/models/" + MODEL + ":generateContent");
        HttpsURLConnection c = (HttpsURLConnection) u.openConnection();
        if (Build.VERSION.SDK_INT < 21) c.setSSLSocketFactory(new Tls12());
        c.setRequestMethod("POST");
        c.setConnectTimeout(20000);
        c.setReadTimeout(120000);
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        c.setRequestProperty("x-goog-api-key", key);
        OutputStream os = c.getOutputStream();
        os.write(body.toString().getBytes("UTF-8"));
        os.close();

        int code = c.getResponseCode();
        InputStream is = code < 400 ? c.getInputStream() : c.getErrorStream();
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while (is != null && (n = is.read(buf)) > 0) bo.write(buf, 0, n);
        String s = bo.toString("UTF-8");

        JSONObject j;
        try { j = new JSONObject(s); } catch (Exception e) { throw new Exception("שגיאה " + code); }
        if (code >= 300) {
            JSONObject er = j.optJSONObject("error");
            throw new Exception(er != null ? er.optString("message", "שגיאה " + code) : "שגיאה " + code);
        }
        StringBuilder out = new StringBuilder();
        try {
            JSONArray parts = j.getJSONArray("candidates").getJSONObject(0)
                    .getJSONObject("content").getJSONArray("parts");
            for (int i = 0; i < parts.length(); i++) out.append(parts.getJSONObject(i).optString("text", ""));
        } catch (Exception e) { /* empty */ }
        if (out.length() == 0) throw new Exception("תשובה ריקה");
        return out.toString();
    }
}