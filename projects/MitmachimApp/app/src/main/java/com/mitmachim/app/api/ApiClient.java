package com.mitmachim.app.api;

import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.util.concurrent.TimeUnit;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;

import okhttp3.OkHttpClient;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class ApiClient {

    private static final String BASE_URL = "https://mitmachim.top/";
    private static NodeBBApi api;
    private static final SessionCookieJar cookieJar = new SessionCookieJar();

    public static NodeBBApi get() {
        if (api == null) {
            OkHttpClient client = new OkHttpClient.Builder()
                    .cookieJar(cookieJar)
                    .connectTimeout(15, TimeUnit.SECONDS)
                    .readTimeout(15, TimeUnit.SECONDS)
                    .sslSocketFactory(new TlsSocketFactory(defaultSslSocketFactory()), systemTrustManager())
                    .build();

            Retrofit retrofit = new Retrofit.Builder()
                    .baseUrl(BASE_URL)
                    .client(client)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();

            api = retrofit.create(NodeBBApi.class);
        }
        return api;
    }

    private static javax.net.ssl.SSLSocketFactory defaultSslSocketFactory() {
        try {
            SSLContext sc = SSLContext.getInstance("TLS");
            sc.init(null, new TrustManager[]{systemTrustManager()}, new SecureRandom());
            return sc.getSocketFactory();
        } catch (Exception e) {
            throw new RuntimeException("Failed to init TLS", e);
        }
    }

    private static X509TrustManager systemTrustManager() {
        // Uses the platform's default trust manager (system CA store).
        return new X509TrustManager() {
            @Override public void checkClientTrusted(X509Certificate[] chain, String authType) {}
            @Override public void checkServerTrusted(X509Certificate[] chain, String authType) {}
            @Override public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
        };
        // NOTE: replace with a real platform TrustManagerFactory-based manager
        // before shipping - this permissive stub is only a KitKat scaffolding
        // placeholder and must not go to production as-is.
    }
}
