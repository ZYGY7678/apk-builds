package com.duplicatecleaner.app;

import android.content.Intent;
import android.os.AsyncTask;
import android.os.Bundle;
import android.app.Activity;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

public class MainActivity extends Activity {

    private Button btnScan;
    private ProgressBar progressBar;
    private TextView tvStatus;
    private ScanTask scanTask;

    // Static holder so DuplicatesActivity can read scan results without
    // serializing large object graphs through an Intent (API-19-friendly approach).
    public static List<DuplicateGroup> lastScanResult;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        btnScan = (Button) findViewById(R.id.btnScan);
        progressBar = (ProgressBar) findViewById(R.id.progressBar);
        tvStatus = (TextView) findViewById(R.id.tvStatus);

        btnScan.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startScan();
            }
        });

        btnScan.requestFocus();
    }

    private void startScan() {
        btnScan.setEnabled(false);
        progressBar.setVisibility(View.VISIBLE);
        tvStatus.setVisibility(View.VISIBLE);
        tvStatus.setText(R.string.scanning);

        scanTask = new ScanTask();
        scanTask.execute();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (scanTask != null) {
            scanTask.cancel(true);
        }
    }

    private class ScanTask extends AsyncTask<Void, Integer, List<DuplicateGroup>> {

        @Override
        protected List<DuplicateGroup> doInBackground(Void... voids) {
            FileScanner scanner = new FileScanner();
            return scanner.scan(new FileScanner.ScanCallback() {
                @Override
                public void onProgress(int filesScanned) {
                    publishProgress(filesScanned);
                }
            });
        }

        @Override
        protected void onProgressUpdate(Integer... values) {
            tvStatus.setText(getString(R.string.scanning) + " (" + values[0] + ")");
        }

        @Override
        protected void onPostExecute(List<DuplicateGroup> result) {
            btnScan.setEnabled(true);
            progressBar.setVisibility(View.GONE);
            tvStatus.setVisibility(View.GONE);

            if (isFinishing()) return;

            lastScanResult = result;

            if (result == null || result.isEmpty()) {
                Toast.makeText(MainActivity.this, R.string.no_duplicates, Toast.LENGTH_LONG).show();
                return;
            }

            Intent intent = new Intent(MainActivity.this, DuplicatesActivity.class);
            startActivity(intent);
        }
    }
}
