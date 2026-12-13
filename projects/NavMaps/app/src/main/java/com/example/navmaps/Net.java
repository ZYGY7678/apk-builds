package com.example.navmaps;

import android.content.Context;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.Socket;
import java.net.URL;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManagerFactory;

/**
 * HTTP/HTTPS ל-Android 4.4: מפעיל TLS 1.2 (כבוי כברירת מחדל ב-API 19)
 * ומשתמש בחבילת תעודות עדכנית (cacert.pem) כי מאגר התעודות של המכשיר ישן.
 */
public final class Net {
    private static SSLSocketFactory factory;

    private Net() {}

    private static synchronized SSLSocketFactory factory(Context ctx) throws Exception {
        if (factory != null) return factory;
        InputStream in = ctx.getResources().openRawResource(R.raw.cacert);
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();
        String pem = bo.toString("US-ASCII");

        KeyStore ks = KeyStore.getInstance(KeyStore.getDefaultType());
        ks.load(null, null);
        CertificateFactory cf = CertificateFactory.getInstance("X.509");
        final String B = "-----BEGIN CERTIFICATE-----", E = "-----END CERTIFICATE-----";
        int idx = 0, i = 0;
        while (true) {
            int s = pem.indexOf(B, idx);
            if (s < 0) break;
            int e = pem.indexOf(E, s);
            if (e < 0) break;
            e += E.length();
            try {
                X509Certificate c = (X509Certificate) cf.generateCertificate(
                        new ByteArrayInputStream(pem.substring(s, e).getBytes("US-ASCII")));
                ks.setCertificateEntry("c" + (i++), c);
            } catch (Exception ignored) {}
            idx = e;
        }
        TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tmf.init(ks);
        SSLContext sc = SSLContext.getInstance("TLSv1.2");
        sc.init(null, tmf.getTrustManagers(), null);
        factory = new Tls12Factory(sc.getSocketFactory());
        return factory;
    }

    public static String get(Context ctx, String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        if (c instanceof HttpsURLConnection) {
            ((HttpsURLConnection) c).setSSLSocketFactory(factory(ctx.getApplicationContext()));
        }
        c.setConnectTimeout(15000);
        c.setReadTimeout(25000);
        c.setRequestProperty("User-Agent", "NavMaps/1.0 (personal Android navigation app)");
        c.setRequestProperty("Accept-Language", "he,en");
        int code = c.getResponseCode();
        InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        if (in != null) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
        }
        if (code >= 400) throw new IOException("HTTP " + code);
        return bo.toString("UTF-8");
    }

    private static final class Tls12Factory extends SSLSocketFactory {
        private final SSLSocketFactory d;
        Tls12Factory(SSLSocketFactory d) { this.d = d; }
        private Socket p(Socket s) {
            if (s instanceof SSLSocket) ((SSLSocket) s).setEnabledProtocols(new String[]{"TLSv1.1", "TLSv1.2"});
            return s;
        }
        public String[] getDefaultCipherSuites() { return d.getDefaultCipherSuites(); }
        public String[] getSupportedCipherSuites() { return d.getSupportedCipherSuites(); }
        public Socket createSocket(Socket s, String h, int port, boolean a) throws IOException { return p(d.createSocket(s, h, port, a)); }
        public Socket createSocket(String h, int port) throws IOException { return p(d.createSocket(h, port)); }
        public Socket createSocket(String h, int port, InetAddress la, int lp) throws IOException { return p(d.createSocket(h, port, la, lp)); }
        public Socket createSocket(InetAddress h, int port) throws IOException { return p(d.createSocket(h, port)); }
        public Socket createSocket(InetAddress h, int port, InetAddress la, int lp) throws IOException { return p(d.createSocket(h, port, la, lp)); }
    }
}
