package com.smsgroups.app.ai;

import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.KeyManagementException;
import java.security.NoSuchAlgorithmException;
import java.util.List;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocketFactory;

import com.smsgroups.app.model.AiMessage;

/**
 * Minimal client for the Gemini "generateContent" REST endpoint.
 * No external dependencies (only org.json, bundled with Android) so it
 * works on API 19 without adding any library to the project.
 */
public final class GeminiClient {

    /** Simple callback delivered on a background thread; caller must post to UI thread. */
    public interface Callback {
        void onSuccess(String replyText);
        void onError(String message);
    }

    private GeminiClient() { }

    /**
     * Sends the whole conversation so far (for context) and returns the model's reply.
     * Runs on the calling thread — invoke from a background thread only.
     */
    public static void send(String apiKey, String model, List<AiMessage> history, Callback cb) {
        try {
            String url = "https://generativelanguage.googleapis.com/v1beta/models/"
                    + model + ":generateContent?key=" + apiKey;

            JSONArray contents = new JSONArray();
            for (AiMessage m : history) {
                JSONObject turn = new JSONObject();
                turn.put("role", m.out ? "user" : "model");
                JSONArray parts = new JSONArray();
                JSONObject part = new JSONObject();
                part.put("text", m.text);
                parts.put(part);
                turn.put("parts", parts);
                contents.put(turn);
            }
            JSONObject body = new JSONObject();
            body.put("contents", contents);

            HttpURLConnection conn = open(url);
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(30000);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");

            OutputStream os = conn.getOutputStream();
            os.write(body.toString().getBytes(StandardCharsets.UTF_8));
            os.flush();
            os.close();

            int code = conn.getResponseCode();
            InputStream is = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
            String raw = readAll(is);
            conn.disconnect();

            if (code < 200 || code >= 300) {
                cb.onError(extractErrorMessage(raw, code));
                return;
            }

            String reply = extractReplyText(raw);
            if (reply == null) {
                cb.onError("תשובה לא צפויה מהשרת");
            } else {
                cb.onSuccess(reply);
            }
        } catch (Exception e) {
            cb.onError(e.getMessage() != null ? e.getMessage() : e.toString());
        }
    }

    private static HttpURLConnection open(String urlStr) throws IOException {
        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        // API 19 devices sometimes default to TLS 1.0 only; force TLS 1.2 when possible
        // so the handshake with Google's servers succeeds.
        if (conn instanceof HttpsURLConnection && Build.VERSION.SDK_INT < 21) {
            try {
                SSLContext ctx = SSLContext.getInstance("TLSv1.2");
                ctx.init(null, null, null);
                ((HttpsURLConnection) conn).setSSLSocketFactory(new Tls12SocketFactory(ctx.getSocketFactory()));
            } catch (NoSuchAlgorithmException | KeyManagementException ignored) {
                // fall back to the platform default factory
            }
        }
        return conn;
    }

    private static String readAll(InputStream is) throws IOException {
        if (is == null) return "";
        BufferedReader r = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = r.readLine()) != null) sb.append(line);
        r.close();
        return sb.toString();
    }

    private static String extractReplyText(String raw) {
        try {
            JSONObject root = new JSONObject(raw);
            JSONArray candidates = root.optJSONArray("candidates");
            if (candidates == null || candidates.length() == 0) return null;
            JSONObject content = candidates.getJSONObject(0).optJSONObject("content");
            if (content == null) return null;
            JSONArray parts = content.optJSONArray("parts");
            if (parts == null || parts.length() == 0) return null;
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < parts.length(); i++) {
                String t = parts.getJSONObject(i).optString("text", "");
                sb.append(t);
            }
            return sb.length() > 0 ? sb.toString() : null;
        } catch (Exception e) {
            return null;
        }
    }

    private static String extractErrorMessage(String raw, int code) {
        try {
            JSONObject root = new JSONObject(raw);
            JSONObject err = root.optJSONObject("error");
            if (err != null) {
                String msg = err.optString("message", "");
                if (msg.length() > 0) return msg;
            }
        } catch (Exception ignored) { }
        return "שגיאת שרת (" + code + ")";
    }

    /** Wraps a socket factory and forces TLSv1.2 on the created sockets (needed pre API-21). */
    private static final class Tls12SocketFactory extends SSLSocketFactory {
        private final SSLSocketFactory delegate;
        Tls12SocketFactory(SSLSocketFactory delegate) { this.delegate = delegate; }

        @Override public String[] getDefaultCipherSuites() { return delegate.getDefaultCipherSuites(); }
        @Override public String[] getSupportedCipherSuites() { return delegate.getSupportedCipherSuites(); }

        @Override public java.net.Socket createSocket(java.net.Socket s, String host, int port, boolean autoClose) throws IOException {
            return tls(delegate.createSocket(s, host, port, autoClose));
        }
        @Override public java.net.Socket createSocket(String host, int port) throws IOException {
            return tls(delegate.createSocket(host, port));
        }
        @Override public java.net.Socket createSocket(String host, int port, java.net.InetAddress localHost, int localPort) throws IOException {
            return tls(delegate.createSocket(host, port, localHost, localPort));
        }
        @Override public java.net.Socket createSocket(java.net.InetAddress host, int port) throws IOException {
            return tls(delegate.createSocket(host, port));
        }
        @Override public java.net.Socket createSocket(java.net.InetAddress address, int port, java.net.InetAddress localAddress, int localPort) throws IOException {
            return tls(delegate.createSocket(address, port, localAddress, localPort));
        }

        private java.net.Socket tls(java.net.Socket s) {
            if (s instanceof javax.net.ssl.SSLSocket) {
                ((javax.net.ssl.SSLSocket) s).setEnabledProtocols(new String[]{"TLSv1.2"});
            }
            return s;
        }
    }
}
