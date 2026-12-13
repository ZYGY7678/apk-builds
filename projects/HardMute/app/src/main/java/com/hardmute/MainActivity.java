package com.hardmute;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {

    private TextView statusView;
    private Button toggle;

    private final BroadcastReceiver statusReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { refresh(); }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);

        float d = getResources().getDisplayMetrics().density;
        int pad = (int) (24 * d);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText("השתקה מוחלטת");
        title.setTextSize(26);
        title.setGravity(Gravity.CENTER);

        statusView = new TextView(this);
        statusView.setTextSize(16);
        statusView.setGravity(Gravity.CENTER);
        statusView.setPadding(0, pad, 0, pad);

        toggle = new Button(this);
        toggle.setTextSize(22);
        toggle.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { onToggle(); }
        });

        root.addView(title);
        root.addView(statusView);
        root.addView(toggle, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, (int) (80 * d)));
        setContentView(root);
    }

    @Override protected void onResume() {
        super.onResume();
        registerReceiver(statusReceiver, new IntentFilter(MuteService.ACTION_STATUS));
        refresh();
    }

    @Override protected void onPause() {
        unregisterReceiver(statusReceiver);
        super.onPause();
    }

    private boolean isOn() {
        return MuteEngine.prefs(this).getBoolean(MuteEngine.K_ENABLED, false);
    }

    private void refresh() {
        boolean on = isOn();
        toggle.setText(on ? "כבה השתקה והחזר קול" : "הפעל השתקה מוחלטת");
        String st = MuteEngine.prefs(this).getString(MuteEngine.K_STATUS, "");
        statusView.setText(on || st.length() > 0 ? st : "הקול פועל כרגיל.");
    }

    private void onToggle() {
        if (isOn()) {
            send(MuteService.ACTION_OFF);
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("השתקה מוחלטת")
                .setMessage("אחרי ההפעלה שום אפליקציה לא תוכל להשמיע צליל: "
                        + "לא מוזיקה, לא התראות, לא שעון מעורר ולא צלצול. להמשיך?")
                .setPositiveButton("הפעל", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        send(MuteService.ACTION_ON);
                    }
                })
                .setNegativeButton("ביטול", null)
                .show();
    }

    private void send(String action) {
        Intent i = new Intent(this, MuteService.class);
        i.setAction(action);
        startService(i);
    }
}