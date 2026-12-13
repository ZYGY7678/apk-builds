package com.tab4u.pdf;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.print.PdfWriter;
import android.print.PrintDocumentAdapter;
import android.provider.MediaStore;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.ValueCallback;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONTokener;

import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class MainActivity extends Activity {

    private static final String BASE = "https://www.tab4u.com";
    private static final String JS_LINKS =
            "(function(){var r=[];var a=document.querySelectorAll('a[href]');"
                    + "for(var i=0;i<a.length;i++){r.push([a[i].href,(a[i].textContent||'').trim()]);}"
                    + "return JSON.stringify(r);})()";

    private enum Phase { IDLE, SEARCH, ARTIST, SONG }

    private interface LinksCallback { void onLinks(List<String[]> links); }

    private final Handler h = new Handler(Looper.getMainLooper());
    private WebView web;
    private EditText etName, etUrl;
    private Button btnStart, btnStop;
    private TextView tvStatus;
    private ProgressBar bar;

    private Phase phase = Phase.IDLE;
    private boolean running = false;
    private boolean awaiting = false;
    private String artistName = "";
    private final List<String[]> songs = new ArrayList<>();
    private int idx, ok, fail;

    private final Runnable timeout = new Runnable() {
        @Override public void run() { onLoaded(); }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setPadding(24, 24, 24, 24);

        etName = new EditText(this);
        etName.setHint("שם הזמר");
        etName.setSingleLine(true);
        root.addView(etName);

        etUrl = new EditText(this);
        etUrl.setHint("קישור לדף הזמר (אופציונלי)");
        etUrl.setSingleLine(true);
        root.addView(etUrl);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        btnStart = new Button(this);
        btnStart.setText("התחל");
        btnStop = new Button(this);
        btnStop.setText("עצור");
        row.addView(btnStart, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        row.addView(btnStop, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        root.addView(row);

        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        root.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 24));

        tvStatus = new TextView(this);
        tvStatus.setText("מוכן");
        root.addView(tvStatus);

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        root.addView(web, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        setContentView(root);

        web.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView v, String url) {
                if (awaiting) onLoaded();
            }
        });

        btnStart.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { start(); }
        });
        btnStop.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                running = false;
                status("נעצר");
            }
        });
    }

    // ---------- זרימה ----------

    private void start() {
        if (running) return;
        String name = etName.getText().toString().trim();
        String url = etUrl.getText().toString().trim();
        if (name.isEmpty() && url.isEmpty()) {
            Toast.makeText(this, "כתוב שם זמר", Toast.LENGTH_SHORT).show();
            return;
        }
        artistName = name;
        songs.clear();
        idx = ok = fail = 0;
        bar.setProgress(0);
        running = true;
        if (url.isEmpty()) {
            status("מחפש את הזמר...");
            phase = Phase.SEARCH;
            try {
                load(BASE + "/resultsSimple?tab=artists&q=" + URLEncoder.encode(name, "UTF-8"));
            } catch (Exception e) {
                finish("שגיאה: " + e.getMessage());
            }
        } else {
            status("טוען את דף הזמר...");
            phase = Phase.ARTIST;
            load(url);
        }
    }

    private void load(String url) {
        awaiting = true;
        h.removeCallbacks(timeout);
        h.postDelayed(timeout, 45000);
        web.loadUrl(url);
    }

    private void onLoaded() {
        awaiting = false;
        h.removeCallbacks(timeout);
        if (!running) return;
        switch (phase) {
            case SEARCH:
                h.postDelayed(new Runnable() { @Override public void run() { findArtist(); } }, 1500);
                break;
            case ARTIST:
                h.postDelayed(new Runnable() { @Override public void run() { scrollLoop(0, -1, 0); } }, 1500);
                break;
            case SONG:
                h.postDelayed(new Runnable() { @Override public void run() { printSong(); } }, 1800);
                break;
            default:
                break;
        }
    }

    private void findArtist() {
        if (!running) return;
        getLinks("/tabs/artists/", new LinksCallback() {
            @Override public void onLinks(List<String[]> links) {
                if (links.isEmpty()) {
                    finish("לא נמצא זמר. אפשר להדביק קישור לדף הזמר בשדה השני.");
                    return;
                }
                status("נמצא: " + links.get(0)[1]);
                phase = Phase.ARTIST;
                load(links.get(0)[0]);
            }
        });
    }

    private void scrollLoop(final int n, final int last, final int stable) {
        if (!running) return;
        web.evaluateJavascript(
                "(function(){window.scrollTo(0,document.body.scrollHeight);"
                        + "return document.querySelectorAll('a[href]').length;})()",
                new ValueCallback<String>() {
                    @Override public void onReceiveValue(String v) {
                        int c = -1;
                        try { c = Integer.parseInt(v.trim()); } catch (Exception ignored) { }
                        final int st = (c == last) ? stable + 1 : 0;
                        final int cc = c;
                        if (st >= 2 || n >= 30) {
                            collectSongs();
                        } else {
                            h.postDelayed(new Runnable() {
                                @Override public void run() { scrollLoop(n + 1, cc, st); }
                            }, 600);
                        }
                    }
                });
    }

    private void collectSongs() {
        if (!running) return;
        if (artistName.isEmpty()) {
            String t = web.getTitle();
            artistName = clean(t == null ? "זמר" : t);
        }
        getLinks("/tabs/songs/", new LinksCallback() {
            @Override public void onLinks(List<String[]> links) {
                if (links.isEmpty()) {
                    finish("לא נמצאו שירים בדף הזמר.");
                    return;
                }
                songs.clear();
                songs.addAll(links);
                bar.setMax(songs.size());
                phase = Phase.SONG;
                idx = 0;
                nextSong();
            }
        });
    }

    private void nextSong() {
        if (!running) { finish("נעצר"); return; }
        if (idx >= songs.size()) { finish("סיום"); return; }
        updateProgress();
        load(songs.get(idx)[0]);
    }

    private void printSong() {
        if (!running) return;
        String t = web.getTitle();
        String title = clean(t == null ? "" : t);
        if (title.isEmpty()) title = clean(songs.get(idx)[1]);
        if (title.isEmpty()) title = "song" + (idx + 1);

        final ContentResolver cr = getContentResolver();
        Uri uri = null;
        try {
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Downloads.DISPLAY_NAME, title + ".pdf");
            cv.put(MediaStore.Downloads.MIME_TYPE, "application/pdf");
            cv.put(MediaStore.Downloads.RELATIVE_PATH, "Download/Tab4U/" + clean(artistName));
            uri = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
            ParcelFileDescriptor pfd = cr.openFileDescriptor(uri, "w");
            PrintDocumentAdapter adapter = web.createPrintDocumentAdapter(title);
            final Uri fUri = uri;
            PdfWriter.write(adapter, pfd, new PdfWriter.Done() {
                @Override public void onDone(boolean success) {
                    if (success) {
                        ok++;
                    } else {
                        fail++;
                        try { cr.delete(fUri, null, null); } catch (Exception ignored) { }
                    }
                    afterSong();
                }
            });
        } catch (Exception e) {
            fail++;
            if (uri != null) {
                try { cr.delete(uri, null, null); } catch (Exception ignored) { }
            }
            afterSong();
        }
    }

    private void afterSong() {
        idx++;
        updateProgress();
        h.postDelayed(new Runnable() { @Override public void run() { nextSong(); } }, 1000);
    }

    // ---------- עזרים ----------

    private void getLinks(final String needle, final LinksCallback cb) {
        web.evaluateJavascript(JS_LINKS, new ValueCallback<String>() {
            @Override public void onReceiveValue(String value) {
                List<String[]> res = new ArrayList<>();
                try {
                    String json = (String) new JSONTokener(value).nextValue();
                    JSONArray arr = new JSONArray(json);
                    Map<String, String[]> seen = new LinkedHashMap<>();
                    for (int i = 0; i < arr.length(); i++) {
                        JSONArray it = arr.getJSONArray(i);
                        String href = it.getString(0);
                        int hash = href.indexOf('#');
                        if (hash >= 0) href = href.substring(0, hash);
                        if (href.contains(needle) && !seen.containsKey(href)) {
                            seen.put(href, new String[]{href, it.getString(1)});
                        }
                    }
                    res.addAll(seen.values());
                } catch (Exception ignored) { }
                cb.onLinks(res);
            }
        });
    }

    private static String clean(String s) {
        if (s == null) return "";
        s = s.replaceAll("(?i)\\s*[-|–]\\s*Tab4U.*$", "");
        s = s.replaceAll("[\\\\/:*?\"<>|\\r\\n\\t]+", " ").trim();
        while (s.endsWith(".")) s = s.substring(0, s.length() - 1).trim();
        if (s.length() > 100) s = s.substring(0, 100).trim();
        return s;
    }

    private void updateProgress() {
        bar.setProgress(Math.min(idx, songs.size()));
        status("שיר " + Math.min(idx + 1, songs.size()) + " מתוך " + songs.size()
                + " | נשמרו " + ok + (fail > 0 ? " | נכשלו " + fail : ""));
    }

    private void status(String s) {
        tvStatus.setText(s);
    }

    private void finish(String msg) {
        running = false;
        phase = Phase.IDLE;
        status(msg + (ok > 0 ? "\nנשמרו " + ok + " קבצים ב: Download/Tab4U/" + clean(artistName) : ""));
    }

    @Override
    protected void onDestroy() {
        running = false;
        h.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}