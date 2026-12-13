package com.simplelauncher.app;

import android.app.Activity;
import android.os.Bundle;
import android.view.WindowManager;
import android.widget.SeekBar;
import android.widget.TextView;

/**
 * A fully self-contained "display" screen. The slider here only changes
 * this app's own window brightness (WindowManager.LayoutParams.screenBrightness),
 * which is a local, in-process setting. It never opens system Display
 * settings and never writes to any system-wide setting.
 */
public class DisplayActivity extends Activity {

    private TextView tvValue;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_display);

        tvValue = (TextView) findViewById(R.id.tv_brightness_value);
        SeekBar seek = (SeekBar) findViewById(R.id.seek_brightness);

        float current = getWindow().getAttributes().screenBrightness;
        int startPercent = current < 0 ? 50 : (int) (current * 100);
        seek.setProgress(startPercent);
        updateLabel(startPercent);

        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (progress < 5) progress = 5;
                applyBrightness(progress);
                updateLabel(progress);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) { }
            @Override public void onStopTrackingTouch(SeekBar seekBar) { }
        });
    }

    private void applyBrightness(int percent) {
        WindowManager.LayoutParams params = getWindow().getAttributes();
        params.screenBrightness = percent / 100f;
        getWindow().setAttributes(params);
    }

    private void updateLabel(int percent) {
        tvValue.setText(percent + "%");
    }
}
