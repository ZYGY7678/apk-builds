package com.simple.contacts;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

final class DiagRows {
    private DiagRows() {
    }

    static void addRows(final Activity a, LinearLayout box) {
        try {
            final TextView[] v = new TextView[1];
            LinearLayout row = Ui.settingRow(a, "יומן שגיאות", v);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View x) {
                    show(a, v[0]);
                }
            });
            box.addView(row, Ui.margins(Ui.lp(-1, -2), 0, Ui.dp(a, 8.0f), 0, 0));
            v[0].setText(ErrLog.file().exists() ? "יש שגיאות" : "ריק");
        } catch (Throwable t) {
        }
    }

    private static void show(final Activity a, final TextView v) {
        try {
            String s = ErrLog.tail(3500);
            if (s.length() == 0) {
                Toast.makeText(a, "אין שגיאות. קובץ: " + ErrLog.file().getAbsolutePath(), 1).show();
                return;
            }
            new AlertDialog.Builder(a).setTitle("שגיאות אחרונות").setMessage(s)
                .setPositiveButton("סגור", null)
                .setNegativeButton("נקה", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        try {
                            ErrLog.file().delete();
                            v.setText("ריק");
                        } catch (Throwable t) {
                        }
                    }
                }).show();
        } catch (Throwable t) {
        }
    }
}