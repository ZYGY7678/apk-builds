package com.simplelauncher.app;

import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Self-contained Bluetooth screen: toggles the on-device Bluetooth radio
 * directly via BluetoothAdapter and lists already-paired devices.
 * This never launches the system Bluetooth settings app, never starts a
 * device-discovery/pairing flow, and never touches the network — it only
 * reads/controls the local adapter's on/off state and its existing
 * paired-devices list.
 */
public class BluetoothActivity extends Activity {

    private BluetoothAdapter adapter;
    private TextView tvStatus;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_bluetooth);

        tvStatus = (TextView) findViewById(R.id.tv_status);
        adapter = BluetoothAdapter.getDefaultAdapter();

        findViewById(R.id.row_toggle).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggleBluetooth(); }
        });

        refresh();
    }

    private void toggleBluetooth() {
        if (adapter == null) {
            Toast.makeText(this, getString(R.string.no_bluetooth_support), Toast.LENGTH_SHORT).show();
            return;
        }
        if (adapter.isEnabled()) {
            adapter.disable();
        } else {
            adapter.enable();
        }
        findViewById(R.id.row_toggle).postDelayed(new Runnable() {
            @Override public void run() { refresh(); }
        }, 800);
    }

    private void refresh() {
        List<String> names = new ArrayList<>();
        if (adapter == null) {
            tvStatus.setText(getString(R.string.no_bluetooth_support));
        } else if (adapter.isEnabled()) {
            tvStatus.setText(getString(R.string.bluetooth_on));
            Set<BluetoothDevice> paired = adapter.getBondedDevices();
            for (BluetoothDevice d : paired) {
                names.add(d.getName());
            }
            if (names.isEmpty()) {
                names.add(getString(R.string.no_paired_devices));
            }
        } else {
            tvStatus.setText(getString(R.string.bluetooth_off));
        }

        ListView listView = (ListView) findViewById(R.id.devices_list);
        listView.setAdapter(new ArrayAdapter<>(this, R.layout.app_list_item, names));
    }
}
