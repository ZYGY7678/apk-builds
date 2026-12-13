package com.aiask;

import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/** מפעיל TLS 1.2 באנדרואיד 4.x */
public class Tls12 extends SSLSocketFactory {
    private final SSLSocketFactory d;

    public Tls12() throws Exception {
        SSLContext c = SSLContext.getInstance("TLSv1.2");
        c.init(null, null, null);
        d = c.getSocketFactory();
    }

    private Socket p(Socket s) {
        if (s instanceof SSLSocket) ((SSLSocket) s).setEnabledProtocols(new String[]{"TLSv1.2"});
        return s;
    }

    @Override public String[] getDefaultCipherSuites() { return d.getDefaultCipherSuites(); }
    @Override public String[] getSupportedCipherSuites() { return d.getSupportedCipherSuites(); }
    @Override public Socket createSocket(Socket s, String h, int port, boolean a) throws IOException { return p(d.createSocket(s, h, port, a)); }
    @Override public Socket createSocket(String h, int port) throws IOException { return p(d.createSocket(h, port)); }
    @Override public Socket createSocket(String h, int port, InetAddress la, int lp) throws IOException { return p(d.createSocket(h, port, la, lp)); }
    @Override public Socket createSocket(InetAddress h, int port) throws IOException { return p(d.createSocket(h, port)); }
    @Override public Socket createSocket(InetAddress h, int port, InetAddress la, int lp) throws IOException { return p(d.createSocket(h, port, la, lp)); }
}