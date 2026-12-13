package com.expert.tagger;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.webkit.CookieManager;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONObject;
import org.json.JSONTokener;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/** מריץ את הסקריפט (assets/tagger.js) ב-WebView נסתר, ושומר את המטמון שהוא יוצר. */
final class Fetcher {
    interface Cb { void done(boolean ok, String msg); }

    private static boolean running;
    private static final String PROBE =
        "(function(){try{return JSON.stringify({l:!!(window.app&&app.user&&app.user.uid>0),"
        + "s:localStorage.getItem('met_cache_v2')});}catch(e){return null;}})()";

    private Fetcher() {}

    static String asset(Context c, String name) {
        try (InputStream in = c.getAssets().open(name)) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            int n;
            while ((n = in.read(b)) > 0) bo.write(b, 0, n);
            return bo.toString("UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    static void run(Context ctx, final boolean force, final Cb cb) {
        if (running) { if (cb != null) cb.done(false, "רענון כבר רץ"); return; }
        running = true;
        final Context app = ctx.getApplicationContext();
        final Handler h = new Handler(Looper.getMainLooper());
        final WebView wv = new WebView(app);
        WebSettings s = wv.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        CookieManager.getInstance().setAcceptCookie(true);
        final long start = System.currentTimeMillis();
        final boolean[] done = {false};
        final Runnable[] tick = new Runnable[1];

        final java.util.function.Consumer<String> finish = new java.util.function.Consumer<String>() {
            @Override public void accept(String msg) {
                if (done[0]) return;
                done[0] = true;
                running = false;
                h.removeCallbacksAndMessages(null);
                try { wv.stopLoading(); wv.destroy(); } catch (Exception ignored) {}
                if (cb != null) cb.done(msg == null, msg == null ? "עודכן" : msg);
            }
        };

        tick[0] = new Runnable() {
            @Override public void run() {
                if (done[0]) return;
                final long el = System.currentTimeMillis() - start;
                wv.evaluateJavascript(PROBE, v -> {
                    if (done[0]) return;
                    try {
                        Object o = new JSONTokener(v).nextValue();
                        if (o instanceof String) {
                            JSONObject p = new JSONObject((String) o);
                            String sv = p.isNull("s") ? null : p.optString("s");
                            if (sv != null) {
                                long t = new JSONObject(sv).optLong("t");
                                if (t >= start - 1000 || (!force && System.currentTimeMillis() - t < Store.TTL)) {
                                    Store.put(app, sv);
                                    finish.accept(null);
                                    return;
                                }
                            }
                            if (!p.optBoolean("l") && el > 15000) {
                                finish.accept("לא מחובר לפורום – התחבר באפליקציה");
                                return;
                            }
                        }
                    } catch (Exception ignored) {}
                    if (el > 90000) finish.accept("הרענון לקח יותר מדי זמן");
                    else h.postDelayed(tick[0], 2000);
                });
            }
        };

        wv.setWebViewClient(new WebViewClient() {
            boolean injected;
            @Override public void onPageFinished(WebView view, String url) {
                if (injected) return;
                injected = true;
                String pre = force ? "try{localStorage.removeItem('met_cache_v2')}catch(e){};" : "";
                view.evaluateJavascript(pre + asset(app, "tagger.js"), null);
                h.postDelayed(tick[0], 3000);
            }
        });
        wv.loadUrl(Store.BASE + "/");
    }
}