package com.zigi.acremote;

import android.app.Activity;
import android.hardware.ConsumerIrManager;
import android.os.Bundle;
import android.os.Handler;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

public class ScanActivity extends Activity {

    private ConsumerIrManager irManager;
    private List<IrCodeLibrary.Candidate> candidates;
    private int index = 0;
    private boolean scanning = false;

    private TextView statusText;
    private TextView counterText;
    private Button startStopBtn;
    private Button saveBtn;
    private EditText nameInput;

    private final Handler handler = new Handler();
    private static final long INTERVAL_MS = 100; // 10 codes/second

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!scanning) return;
            if (index >= candidates.size()) {
                scanning = false;
                statusText.setText("סיימנו לעבור על כל הקודים. אפשר להתחיל סבב נוסף.");
                startStopBtn.setText(R.string.start_scan);
                index = 0;
                return;
            }

            IrCodeLibrary.Candidate c = candidates.get(index);
            try {
                irManager.transmit(clampToSupportedFreq(c.freq), c.pattern);
            } catch (Exception e) {
                // Skip a malformed candidate instead of crashing the whole scan.
            }
            counterText.setText((index + 1) + " / " + candidates.size() + "  —  " + c.label);
            index++;

            handler.postDelayed(this, INTERVAL_MS);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_scan);

        irManager = (ConsumerIrManager) getSystemService(CONSUMER_IR_SERVICE);
        candidates = IrCodeLibrary.buildCandidates();

        statusText = (TextView) findViewById(R.id.statusText);
        counterText = (TextView) findViewById(R.id.counterText);
        startStopBtn = (Button) findViewById(R.id.startStopBtn);
        saveBtn = (Button) findViewById(R.id.saveBtn);
        nameInput = (EditText) findViewById(R.id.nameInput);

        if (irManager == null || !irManager.hasIrEmitter()) {
            Toast.makeText(this, R.string.no_ir, Toast.LENGTH_LONG).show();
            startStopBtn.setEnabled(false);
        }

        long totalSeconds = (candidates.size() * INTERVAL_MS) / 1000;
        String timeLabel = totalSeconds < 60
                ? totalSeconds + " שניות"
                : (totalSeconds / 60) + " דקות ו-" + (totalSeconds % 60) + " שניות";
        statusText.setText(getString(R.string.scan_intro) + "\n\n(" + candidates.size()
                + " קודים, סבב מלא כ-" + timeLabel + ")");

        startStopBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!scanning) {
                    startScan();
                } else {
                    stopScan();
                }
            }
        });

        saveBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String name = nameInput.getText().toString().trim();
                if (TextUtils.isEmpty(name)) {
                    name = "מזגן " + System.currentTimeMillis() % 1000;
                }
                int lastIndex = index - 1;
                if (lastIndex < 0) lastIndex = 0;
                if (lastIndex >= candidates.size()) lastIndex = candidates.size() - 1;

                IrCodeLibrary.Candidate c = candidates.get(lastIndex);
                SavedAcStore.save(ScanActivity.this, name, c.freq, c.pattern);
                Toast.makeText(ScanActivity.this, R.string.saved_toast, Toast.LENGTH_SHORT).show();
                finish();
            }
        });
    }

    private void startScan() {
        scanning = true;
        index = 0;
        startStopBtn.setText(R.string.stop_scan);
        saveBtn.setVisibility(View.GONE);
        nameInput.setVisibility(View.GONE);
        statusText.setText(R.string.scan_intro);
        handler.post(tick);
    }

    private void stopScan() {
        scanning = false;
        handler.removeCallbacks(tick);
        startStopBtn.setText(R.string.start_scan);
        statusText.setText("נעצר. אם המזגן הגיב לקוד האחרון - שמור אותו למטה.");
        saveBtn.setVisibility(View.VISIBLE);
        nameInput.setVisibility(View.VISIBLE);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(tick);
    }

    /** Same frequency-snapping logic as MainActivity - see there for details. */
    private int clampToSupportedFreq(int requested) {
        if (irManager == null) return requested;
        ConsumerIrManager.CarrierFrequencyRange[] ranges = irManager.getCarrierFrequencies();
        if (ranges == null || ranges.length == 0) return requested;

        for (ConsumerIrManager.CarrierFrequencyRange r : ranges) {
            if (requested >= r.getMinFrequency() && requested <= r.getMaxFrequency()) {
                return requested;
            }
        }

        int best = requested;
        int bestDist = Integer.MAX_VALUE;
        for (ConsumerIrManager.CarrierFrequencyRange r : ranges) {
            int distMin = Math.abs(requested - r.getMinFrequency());
            int distMax = Math.abs(requested - r.getMaxFrequency());
            if (distMin < bestDist) { bestDist = distMin; best = r.getMinFrequency(); }
            if (distMax < bestDist) { bestDist = distMax; best = r.getMaxFrequency(); }
        }
        return best;
    }
}
