package com.expert.tagger;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

final class Net {
    private Net() {}

    /** מוריד טקסט (חוסם – להריץ מחוץ ל-thread הראשי). רק https. */
    static String get(String url) throws Exception {
        if (!url.startsWith("https://")) throw new Exception("נתמכים רק קישורי https");
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", "ExpertTagger");
        if (c.getResponseCode() != 200) throw new Exception("HTTP " + c.getResponseCode());
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            int n, total = 0;
            while ((n = in.read(b)) > 0) {
                total += n;
                if (total > 2_000_000) throw new Exception("הקובץ גדול מדי");
                bo.write(b, 0, n);
            }
            return bo.toString("UTF-8");
        }
    }
}