package yuku.ambilwarna;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.SeekBar;
import android.widget.TextView;

/**
 * Simple RGB color picker dialog (no external dependency).
 */
public class AmbilWarnaDialog {

    public interface OnAmbilWarnaListener {
        void onOk(AmbilWarnaDialog dialog, int color);
        void onCancel(AmbilWarnaDialog dialog);
    }

    private Context context;
    private int initialColor;
    private OnAmbilWarnaListener listener;
    private AlertDialog dialog;

    public AmbilWarnaDialog(Context context, int initialColor, OnAmbilWarnaListener listener) {
        this.context = context;
        this.initialColor = initialColor;
        this.listener = listener;
    }

    public void show() {
        // Build a simple RGB seekbar dialog
        View view = View.inflate(context, android.R.layout.activity_list_item, null);

        // We build the view programmatically
        android.widget.LinearLayout layout = new android.widget.LinearLayout(context);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        layout.setPadding(32, 32, 32, 32);

        final TextView tvPreview = new TextView(context);
        tvPreview.setHeight(80);
        tvPreview.setBackgroundColor(initialColor);
        layout.addView(tvPreview);

        final int[] rgb = {Color.red(initialColor), Color.green(initialColor), Color.blue(initialColor)};

        String[] labels = {"אדום (R)", "ירוק (G)", "כחול (B)"};
        final SeekBar[] bars = new SeekBar[3];

        for (int i = 0; i < 3; i++) {
            TextView label = new TextView(context);
            label.setText(labels[i]);
            label.setPadding(0, 16, 0, 0);
            layout.addView(label);

            SeekBar bar = new SeekBar(context);
            bar.setMax(255);
            bar.setProgress(rgb[i]);
            bars[i] = bar;
            layout.addView(bar);

            final int idx = i;
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar s, int p, boolean f) {
                    rgb[idx] = p;
                    tvPreview.setBackgroundColor(Color.rgb(rgb[0], rgb[1], rgb[2]));
                }
                @Override public void onStartTrackingTouch(SeekBar s) {}
                @Override public void onStopTrackingTouch(SeekBar s) {}
            });
        }

        dialog = new AlertDialog.Builder(context)
                .setTitle("בחר צבע")
                .setView(layout)
                .setPositiveButton("אישור", (d, w) -> {
                    int color = Color.rgb(rgb[0], rgb[1], rgb[2]);
                    listener.onOk(AmbilWarnaDialog.this, color);
                })
                .setNegativeButton("ביטול", (d, w) -> listener.onCancel(AmbilWarnaDialog.this))
                .create();
        dialog.show();
    }
}
