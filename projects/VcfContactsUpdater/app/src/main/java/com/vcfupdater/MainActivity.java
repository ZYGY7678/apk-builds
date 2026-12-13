package com.vcfupdater;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.List;

public class MainActivity extends Activity {

    private static final int REQ_PICK = 42;

    private TextView tvInfo, tvLog;
    private Button btnPick, btnRun;
    private CheckBox cbMirror;
    private ProgressBar bar;
    private ScrollView scroll;

    private List<VCardParser.Card> cards;
    private volatile boolean busy;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        int pad = dp(16);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        TextView title = new TextView(this);
        title.setText("עדכון אנשי קשר מקובץ VCF");
        title.setTextSize(20);
        root.addView(title);

        btnPick = new Button(this);
        btnPick.setText("בחירת קובץ VCF");
        btnPick.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pick();
            }
        });
        root.addView(btnPick);

        tvInfo = new TextView(this);
        tvInfo.setText("לא נבחר קובץ");
        tvInfo.setPadding(0, dp(8), 0, dp(8));
        root.addView(tvInfo);

        cbMirror = new CheckBox(this);
        cbMirror.setText("שיקוף מלא: אחרי העדכון, להציע למחוק אנשי קשר שאינם בקובץ");
        root.addView(cbMirror);

        btnRun = new Button(this);
        btnRun.setText("התחל עדכון");
        btnRun.setEnabled(false);
        btnRun.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startUpdate();
            }
        });
        root.addView(btnRun);

        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setVisibility(View.GONE);
        root.addView(bar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        tvLog = new TextView(this);
        tvLog.setTextSize(13);
        scroll = new ScrollView(this);
        scroll.addView(tvLog);
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
        handleIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void handleIntent(Intent i) {
        if (i == null) return;
        Uri u = null;
        if (Intent.ACTION_VIEW.equals(i.getAction())) u = i.getData();
        else if (Intent.ACTION_SEND.equals(i.getAction())) u = (Uri) i.getParcelableExtra(Intent.EXTRA_STREAM);
        if (u != null) load(u);
    }

    private void pick() {
        if (busy) return;
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("*/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(Intent.createChooser(i, "בחירת קובץ VCF"), REQ_PICK);
        } catch (Exception e) {
            tvInfo.setText("לא נמצאה אפליקציית קבצים במכשיר");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_PICK && res == RESULT_OK && data != null && data.getData() != null) {
            load(data.getData());
        }
    }

    // ------------------------------------------------------------------ loading

    private String fileName(Uri u) {
        Cursor c = null;
        try {
            c = getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null);
            if (c != null && c.moveToFirst()) return c.getString(0);
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        String p = u.getLastPathSegment();
        return p != null ? p : "";
    }

    private void load(final Uri uri) {
        if (busy) return;
        setBusy(true);
        cards = null;
        btnRun.setEnabled(false);
        tvInfo.setText("טוען וקורא את הקובץ...");
        tvLog.setText("");
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    InputStream in = getContentResolver().openInputStream(uri);
                    if (in == null) throw new Exception("לא ניתן לפתוח את הקובץ");
                    ByteArrayOutputStream bos = new ByteArrayOutputStream(1 << 16);
                    byte[] buf = new byte[1 << 16];
                    int n;
                    try {
                        while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
                    } finally {
                        in.close();
                    }
                    final List<VCardParser.Card> parsed = new VCardParser(new PhotoShrinker()).parse(bos.toByteArray());
                    final String name = fileName(uri);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            setBusy(false);
                            if (parsed.isEmpty()) {
                                tvInfo.setText(name + "\nלא נמצאו אנשי קשר תקינים בקובץ");
                                return;
                            }
                            cards = parsed;
                            tvInfo.setText(name + "\nנמצאו " + parsed.size() + " אנשי קשר בקובץ");
                            btnRun.setEnabled(true);
                        }
                    });
                } catch (final Throwable t) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            setBusy(false);
                            tvInfo.setText("שגיאה בקריאת הקובץ: " + t);
                        }
                    });
                }
            }
        }).start();
    }

    // ------------------------------------------------------------------ updating

    private void setBusy(boolean b) {
        busy = b;
        btnPick.setEnabled(!b);
        btnRun.setEnabled(!b && cards != null);
        cbMirror.setEnabled(!b);
        if (b) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    private void log(final String s) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                tvLog.append(s + "\n");
                scroll.fullScroll(View.FOCUS_DOWN);
            }
        });
    }

    private void startUpdate() {
        if (busy || cards == null) return;
        final List<VCardParser.Card> list = cards;
        final boolean mirror = cbMirror.isChecked();
        setBusy(true);
        tvLog.setText("");
        bar.setMax(list.size());
        bar.setProgress(0);
        bar.setVisibility(View.VISIBLE);
        log("מתחיל לעדכן " + list.size() + " אנשי קשר...");
        new Thread(new Runnable() {
            @Override
            public void run() {
                final ContactWriter w = new ContactWriter(getContentResolver());
                final ContactWriter.Stats st = new ContactWriter.Stats();
                try {
                    w.loadIndex();
                    for (int i = 0; i < list.size(); i++) {
                        VCardParser.Card c = list.get(i);
                        try {
                            w.apply(c, st);
                        } catch (SecurityException se) {
                            throw se;
                        } catch (Exception e) {
                            st.failed++;
                            if (st.errors.size() < 20) st.errors.add(c.displayName() + ": " + e);
                        }
                        if (i % 5 == 0 || i == list.size() - 1) {
                            final int done = i + 1;
                            runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    bar.setProgress(done);
                                }
                            });
                        }
                    }
                } catch (final Throwable t) {
                    log("שגיאה חמורה: " + t + "\nבדוק שהאפליקציה קיבלה הרשאת אנשי קשר.");
                }
                final List<Long> extra = (mirror && st.added + st.updated > 0)
                        ? w.mirrorCandidates() : new java.util.ArrayList<Long>();
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        finishUpdate(w, st, extra);
                    }
                });
            }
        }).start();
    }

    private void finishUpdate(final ContactWriter w, final ContactWriter.Stats st, final List<Long> extra) {
        setBusy(false);
        bar.setVisibility(View.GONE);
        log("הסתיים.\nעודכנו: " + st.updated + "\nנוספו חדשים: " + st.added
                + "\nדולגו: " + st.skipped + "\nנכשלו: " + st.failed);
        for (String e : st.errors) log("• " + e);
        if (extra.isEmpty()) return;
        new AlertDialog.Builder(this)
                .setTitle("מחיקת אנשי קשר שאינם בקובץ")
                .setMessage("נמצאו " + extra.size() + " אנשי קשר במכשיר שאינם בקובץ.\nלמחוק אותם? אי אפשר לבטל.")
                .setNegativeButton("לא למחוק", null)
                .setPositiveButton("מחק", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        deleteExtra(w, st, extra);
                    }
                })
                .show();
    }

    private void deleteExtra(final ContactWriter w, final ContactWriter.Stats st, final List<Long> extra) {
        setBusy(true);
        log("מוחק " + extra.size() + " אנשי קשר...");
        new Thread(new Runnable() {
            @Override
            public void run() {
                final int n = w.deleteRaws(extra, st);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        setBusy(false);
                        log("נמחקו: " + n);
                    }
                });
            }
        }).start();
    }

    // ------------------------------------------------------------------ photos

    /** Keeps photos small enough for a single ContentProvider batch. */
    private static final class PhotoShrinker implements VCardParser.PhotoFilter {
        @Override
        public byte[] filter(byte[] raw) {
            try {
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                BitmapFactory.decodeByteArray(raw, 0, raw.length, o);
                if (o.outWidth <= 0 || o.outHeight <= 0) return null;
                int max = Math.max(o.outWidth, o.outHeight);
                if (raw.length <= 200 * 1024 && max <= 1024) return raw;
                int sample = 1;
                while (max / sample > 1440) sample *= 2;
                o.inJustDecodeBounds = false;
                o.inSampleSize = sample;
                Bitmap b = BitmapFactory.decodeByteArray(raw, 0, raw.length, o);
                if (b == null) return null;
                int m = Math.max(b.getWidth(), b.getHeight());
                if (m > 720) {
                    float f = 720f / m;
                    Bitmap s = Bitmap.createScaledBitmap(b, Math.max(1, Math.round(b.getWidth() * f)),
                            Math.max(1, Math.round(b.getHeight() * f)), true);
                    if (s != b) b.recycle();
                    b = s;
                }
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                b.compress(Bitmap.CompressFormat.JPEG, 88, out);
                b.recycle();
                return out.toByteArray();
            } catch (Throwable t) {
                return null;
            }
        }
    }
}
