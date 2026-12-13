package com.simple.contacts;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.Locale;

/** Settings rows for automatic call recording. */
final class CallRecording {
    private static final String[] SOURCES = {"אוטומטי", "מיקרופון", "שיחה (VOICE_CALL)", "תקשורת קולית"};

    private CallRecording() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("settings", 0);
    }

    private static void row(final Activity a, LinearLayout box, String title, final TextView[] out, View.OnClickListener l) {
        LinearLayout row = Ui.settingRow(a, title, out);
        row.setOnClickListener(l);
        box.addView(row, Ui.margins(Ui.lp(-1, -2), 0, Ui.dp(a, 8.0f), 0, 0));
    }

    static void addRows(final Activity a, LinearLayout box) {
        final TextView[] t1 = new TextView[1];
        row(a, box, "הקלטת שיחות אוטומטית", t1, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean on = sp(a).getInt("rec_auto", 0) != 0;
                sp(a).edit().putInt("rec_auto", on ? 0 : 1).apply();
                t1[0].setText(on ? "כבוי" : "פעיל");
                if (!on) {
                    Toast.makeText(a, "השיחות יוקלטו ל-" + CallRecordService.dir(a).getAbsolutePath(), Toast.LENGTH_LONG).show();
                }
            }
        });
        t1[0].setText(sp(a).getInt("rec_auto", 0) != 0 ? "פעיל" : "כבוי");

        final TextView[] t2 = new TextView[1];
        row(a, box, "מקור הקלטה", t2, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new AlertDialog.Builder(a).setTitle("מקור הקלטה")
                    .setSingleChoiceItems(SOURCES, sp(a).getInt("rec_source", 0), new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface d, int which) {
                            sp(a).edit().putInt("rec_source", which).apply();
                            t2[0].setText(SOURCES[which]);
                            d.dismiss();
                        }
                    }).show();
            }
        });
        t2[0].setText(SOURCES[Math.max(0, Math.min(SOURCES.length - 1, sp(a).getInt("rec_source", 0)))]);

        final TextView[] t3 = new TextView[1];
        row(a, box, "הקלטות שמורות", t3, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showList(a, t3[0]);
            }
        });
        t3[0].setText(count(a) + " הקלטות");
    }

    private static File[] files(Context c) {
        File[] fs = CallRecordService.dir(c).listFiles();
        if (fs == null) {
            return new File[0];
        }
        java.util.ArrayList<File> out = new java.util.ArrayList<File>();
        for (int i = 0; i < fs.length; i++) {
            String n = fs[i].getName();
            if (n.endsWith(".m4a") || n.endsWith(".3gp")) {
                out.add(fs[i]);
            }
        }
        File[] arr = out.toArray(new File[out.size()]);
        Arrays.sort(arr, new Comparator<File>() {
            @Override
            public int compare(File x, File y) {
                return x.lastModified() < y.lastModified() ? 1 : (x.lastModified() > y.lastModified() ? -1 : 0);
            }
        });
        return arr;
    }

    private static int count(Context c) {
        return files(c).length;
    }

    private static void showList(final Activity a, final TextView value) {
        final File[] fs = files(a);
        if (fs.length == 0) {
            Toast.makeText(a, "אין הקלטות. תיקייה: " + CallRecordService.dir(a).getAbsolutePath(), Toast.LENGTH_LONG).show();
            return;
        }
        int n = Math.min(fs.length, 60);
        String[] labels = new String[n];
        SimpleDateFormat f = new SimpleDateFormat("dd/MM HH:mm", Locale.getDefault());
        for (int i = 0; i < n; i++) {
            String name = fs[i].getName();
            String who = name.substring(0, name.indexOf('_') > 0 ? name.indexOf('_') : name.length());
            boolean in = name.contains("_in.");
            labels[i] = f.format(new Date(fs[i].lastModified())) + (in ? " ↙ " : " ↗ ") + who;
        }
        final int shown = n;
        new AlertDialog.Builder(a).setTitle("הקלטות שמורות").setItems(labels, new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface d, int which) {
                if (which < shown) {
                    actions(a, fs[which], value);
                }
            }
        }).show();
    }

    private static void actions(final Activity a, final File file, final TextView value) {
        new AlertDialog.Builder(a).setTitle(file.getName())
            .setItems(new String[] {"נגן", "מחק"}, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface d, int which) {
                    if (which == 0) {
                        try {
                            Intent i = new Intent(Intent.ACTION_VIEW);
                            i.setDataAndType(Uri.fromFile(file), "audio/*");
                            a.startActivity(i);
                        } catch (Throwable t) {
                            Toast.makeText(a, "אין אפליקציה לניגון", Toast.LENGTH_SHORT).show();
                        }
                    } else {
                        file.delete();
                        value.setText(count(a) + " הקלטות");
                    }
                }
            }).show();
    }
}