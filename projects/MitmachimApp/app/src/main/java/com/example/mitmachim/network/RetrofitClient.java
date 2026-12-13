package com.example.mitmachim.network;

import android.content.Context;
import android.os.Build;

import java.security.KeyManagementException;
import java.security.NoSuchAlgorithmException;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class RetrofitClient {

    private static final String BASE_URL = "https://mitmachim.top/";
    private static Retrofit retrofit;
    private static PrefsCookieJar cookieJar;

    public static synchronized Retrofit getInstance(Context context) {
        if (retrofit == null) {
            cookieJar = new PrefsCookieJar(context);

            HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
            logging.setLevel(HttpLoggingInterceptor.Level.BASIC);

            OkHttpClient.Builder builder = new OkHttpClient.Builder()
                    .cookieJar(cookieJar)
                    .addInterceptor(logging)
                    .connectTimeout(15, TimeUnit.SECONDS)
                    .readTimeout(15, TimeUnit.SECONDS);

            // KitKat (API 19) needs TLSv1.1/1.2 force-enabled per socket.
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.KITKAT) {
                try {
                    builder.sslSocketFactory(new TlsSocketFactory());
                } catch (NoSuchAlgorithmException | KeyManagementException e) {
                    // Falls back to the default factory (TLSv1.0 only) if this fails.
                }
            }

            retrofit = new Retrofit.Builder()
                    .baseUrl(BASE_URL)
                    .client(builder.build())
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();
        }
        return retrofit;
    }

    public static PrefsCookieJar getCookieJar() {
        return cookieJar;
    }
}
