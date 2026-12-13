package com.zigi.acremote;

import android.app.Activity;
import android.content.Intent;
import android.hardware.ConsumerIrManager;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {

    private ConsumerIrManager irManager;
    private Spinner brandSpinner;
    private Spinner savedSpinner;
    private TextView tempText;
    private String selectedSavedAc = null; // null == not using a saved/scanned AC

    private final IrProtocol.Options opts = new IrProtocol.Options();

    private Button modeBtn;
    private Button fanBtn;
    private Button swingBtn;
    private Button sleepBtn;
    private Button turboBtn;
    private Button ionizerBtn;
    private Button timerBtn;
    private Button ecoBtn;
    private Button displayBtn;

    private static final int[] TIMER_STEPS = { 0, 1, 2, 4, 8, 12 };
    private int timerIndex = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        irManager = (ConsumerIrManager) getSystemService(CONSUMER_IR_SERVICE);

        brandSpinner = (Spinner) findViewById(R.id.brandSpinner);
        savedSpinner = (Spinner) findViewById(R.id.savedSpinner);
        tempText = (TextView) findViewById(R.id.tempText);

        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, IrProtocol.BRANDS);
        brandSpinner.setAdapter(adapter);

        if (irManager == null || !irManager.hasIrEmitter()) {
            Toast.makeText(this, R.string.no_ir, Toast.LENGTH_LONG).show();
        }

        updateTempText();
        refreshSavedSpinner();

        savedSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                String item = (String) parent.getItemAtPosition(position);
                selectedSavedAc = position == 0 ? null : item;
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                selectedSavedAc = null;
            }
        });

        Button scanBtn = (Button) findViewById(R.id.scanBtn);
        scanBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, ScanActivity.class));
            }
        });

        Button powerBtn = (Button) findViewById(R.id.powerBtn);
        Button tempUpBtn = (Button) findViewById(R.id.tempUpBtn);
        Button tempDownBtn = (Button) findViewById(R.id.tempDownBtn);
        modeBtn = (Button) findViewById(R.id.modeBtn);
        fanBtn = (Button) findViewById(R.id.fanBtn);
        swingBtn = (Button) findViewById(R.id.swingBtn);
        sleepBtn = (Button) findViewById(R.id.sleepBtn);
        turboBtn = (Button) findViewById(R.id.turboBtn);
        ionizerBtn = (Button) findViewById(R.id.ionizerBtn);
        timerBtn = (Button) findViewById(R.id.timerBtn);
        ecoBtn = (Button) findViewById(R.id.ecoBtn);
        displayBtn = (Button) findViewById(R.id.displayBtn);

        updateToggleLabels();

        powerBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                opts.power = !opts.power;
                send();
            }
        });

        tempUpBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (opts.tempC < 30) opts.tempC++;
                updateTempText();
                send();
            }
        });

        tempDownBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (opts.tempC > 16) opts.tempC--;
                updateTempText();
                send();
            }
        });

        modeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                opts.mode = (opts.mode + 1) % IrProtocol.MODE_NAMES.length;
                updateToggleLabels();
                send();
            }
        });

        fanBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                opts.fanSpeed = (opts.fanSpeed + 1) % IrProtocol.FAN_NAMES.length;
                updateToggleLabels();
                send();
            }
        });

        swingBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                opts.swing = !opts.swing;
                updateToggleLabels();
                send();
            }
        });

        sleepBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                opts.sleep = !opts.sleep;
                updateToggleLabels();
                send();
            }
        });

        turboBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                opts.turbo = !opts.turbo;
                updateToggleLabels();
                send();
            }
        });

        ionizerBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                opts.ionizer = !opts.ionizer;
                updateToggleLabels();
                send();
            }
        });

        timerBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                timerIndex = (timerIndex + 1) % TIMER_STEPS.length;
                opts.timerHours = TIMER_STEPS[timerIndex];
                updateToggleLabels();
                send();
            }
        });

        ecoBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                opts.eco = !opts.eco;
                updateToggleLabels();
                send();
            }
        });

        displayBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                opts.display = !opts.display;
                updateToggleLabels();
                send();
            }
        });
    }

    private void updateTempText() {
        tempText.setText(opts.tempC + "°");
    }

    private void updateToggleLabels() {
        modeBtn.setText(getString(R.string.mode_label) + ": " + IrProtocol.MODE_NAMES[opts.mode]);
        fanBtn.setText(getString(R.string.fan_speed) + ": " + IrProtocol.FAN_NAMES[opts.fanSpeed]);
        swingBtn.setText(getString(R.string.swing) + (opts.swing ? " ✓" : ""));
        sleepBtn.setText(getString(R.string.sleep_mode) + (opts.sleep ? " ✓" : ""));
        turboBtn.setText(getString(R.string.turbo) + (opts.turbo ? " ✓" : ""));
        ionizerBtn.setText(getString(R.string.ionizer) + (opts.ionizer ? " ✓" : ""));
        timerBtn.setText(getString(R.string.timer) + ": " + (opts.timerHours == 0 ? getString(R.string.timer_off) : opts.timerHours + " שעות"));
        ecoBtn.setText(getString(R.string.eco_mode) + (opts.eco ? " ✓" : ""));
        displayBtn.setText(getString(R.string.display_light) + (opts.display ? " ✓" : ""));
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshSavedSpinner();
    }

    private void refreshSavedSpinner() {
        List<String> names = SavedAcStore.getNames(this);
        List<String> items = new ArrayList<>();
        items.add("— בחר מזגן שנסרק —");
        items.addAll(names);

        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, items);
        savedSpinner.setAdapter(adapter);
    }

    private void send() {
        if (irManager == null || !irManager.hasIrEmitter()) {
            Toast.makeText(this, R.string.no_ir, Toast.LENGTH_SHORT).show();
            return;
        }

        try {
            if (selectedSavedAc != null) {
                // A scanned/saved AC only has a single "power toggle" code -
                // temp/mode/fan/etc buttons don't apply to it, only the power button does.
                SavedAcStore.SavedAc ac = SavedAcStore.load(this, selectedSavedAc);
                if (ac == null) {
                    Toast.makeText(this, "לא נמצא קוד שמור עבור המזגן הזה", Toast.LENGTH_SHORT).show();
                    return;
                }
                transmitChecked(clampToSupportedFreq(ac.freq), ac.pattern);
                return;
            }

            String brand = (String) brandSpinner.getSelectedItem();
            int freq = clampToSupportedFreq(IrProtocol.freqFor(brand));
            int[] pattern = IrProtocol.buildFamily(brand, opts);

            transmitChecked(freq, pattern);
        } catch (Throwable t) {
            // Never let a bad IR pattern crash the app - just tell the user,
            // with the actual exception type since getMessage() is often null
            // for ConsumerIrManager failures.
            String detail = t.getMessage();
            String label = (detail == null || detail.length() == 0)
                    ? t.getClass().getSimpleName()
                    : t.getClass().getSimpleName() + ": " + detail;
            Toast.makeText(this, "שגיאה בשליחת הפקודה (" + label + ")", Toast.LENGTH_LONG).show();
        }
    }

    /**
     * Validates the pattern/frequency before calling ConsumerIrManager.transmit(),
     * since the platform throws unhelpful exceptions (often with a null message)
     * for things like an empty/odd-length pattern, a non-positive frequency, or
     * a pattern containing a zero/negative duration - catching these ourselves
     * lets us surface a clear reason instead of a blank error.
     */
    private void transmitChecked(int freq, int[] pattern) {
        if (freq <= 0) {
            throw new IllegalArgumentException("תדר לא תקין (" + freq + "Hz)");
        }
        if (pattern == null || pattern.length == 0) {
            throw new IllegalArgumentException("לא נוצר תבנית שידור (מערך ריק)");
        }
        if (pattern.length % 2 != 0) {
            throw new IllegalArgumentException("אורך תבנית לא זוגי (" + pattern.length + ")");
        }
        for (int i = 0; i < pattern.length; i++) {
            if (pattern[i] <= 0) {
                throw new IllegalArgumentException("ערך לא חוקי במיקום " + i + " בתבנית (" + pattern[i] + ")");
            }
        }
        irManager.transmit(freq, pattern);
    }

    /**
     * Not every device supports every carrier frequency. If the requested
     * frequency isn't in one of the device's supported ranges, snap to the
     * nearest edge of the closest supported range instead of letting
     * transmit() throw.
     */
    private int clampToSupportedFreq(int requested) {
        if (irManager == null) return requested;
        ConsumerIrManager.CarrierFrequencyRange[] ranges = irManager.getCarrierFrequencies();
        if (ranges == null || ranges.length == 0) return requested; // device doesn't report ranges - try as-is

        for (ConsumerIrManager.CarrierFrequencyRange r : ranges) {
            if (requested >= r.getMinFrequency() && requested <= r.getMaxFrequency()) {
                return requested; // already supported
            }
        }

        // Not supported - find the closest range and snap to its nearest edge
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
