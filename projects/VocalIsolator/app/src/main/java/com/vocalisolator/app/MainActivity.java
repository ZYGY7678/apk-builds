package com.vocalisolator.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.AsyncTask;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.OpenableColumns;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

public class MainActivity extends Activity {

    private static final int REQUEST_PICK_FILE = 1001;
    private static final int REQUEST_PERMISSIONS = 2001;

    private Button btnPickFile;
    private Button btnProcess;
    private TextView tvSelectedFile;
    private TextView tvStatus;
    private ProgressBar progressBar;

    private File selectedWavFile;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        btnPickFile = (Button) findViewById(R.id.btnPickFile);
        btnProcess = (Button) findViewById(R.id.btnProcess);
        tvSelectedFile = (TextView) findViewById(R.id.tvSelectedFile);
        tvStatus = (TextView) findViewById(R.id.tvStatus);
        progressBar = (ProgressBar) findViewById(R.id.progressBar);

        requestPermissionsIfNeeded();

        btnPickFile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openFilePicker();
            }
        });

        btnProcess.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (selectedWavFile != null) {
                    new ProcessTask().execute(selectedWavFile);
                }
            }
        });
    }

    private void requestPermissionsIfNeeded() {
        if (Build.VERSION.SDK_INT >= 23) {
            // Not expected on 4.4.4 but kept for forward-compat if building on newer devices too
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.READ_EXTERNAL_STORAGE,
                                Manifest.permission.WRITE_EXTERNAL_STORAGE},
                        REQUEST_PERMISSIONS);
            }
        }
    }

    private void openFilePicker() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("audio/x-wav");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(Intent.createChooser(intent, "בחר קובץ WAV"), REQUEST_PICK_FILE);
        } catch (Exception e) {
            Toast.makeText(this, "לא נמצא אפליקציית בחירת קבצים", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_PICK_FILE && resultCode == Activity.RESULT_OK && data != null) {
            Uri uri = data.getData();
            if (uri != null) {
                File local = copyUriToLocalFile(uri);
                if (local != null) {
                    selectedWavFile = local;
                    tvSelectedFile.setText("נבחר: " + local.getName());
                    btnProcess.setEnabled(true);
                    tvStatus.setText("");
                } else {
                    Toast.makeText(this, "שגיאה בקריאת הקובץ", Toast.LENGTH_LONG).show();
                }
            }
        }
    }

    private String getDisplayName(Uri uri) {
        String name = "input.wav";
        Cursor cursor = getContentResolver().query(uri, null, null, null, null);
        if (cursor != null) {
            try {
                int idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx != -1 && cursor.moveToFirst()) {
                    name = cursor.getString(idx);
                }
            } finally {
                cursor.close();
            }
        }
        return name;
    }

    private File copyUriToLocalFile(Uri uri) {
        try {
            String name = getDisplayName(uri);
            File cacheDir = getCacheDir();
            File outFile = new File(cacheDir, "src_" + name);
            InputStream in = getContentResolver().openInputStream(uri);
            FileOutputStream out = new FileOutputStream(outFile);
            byte[] buf = new byte[8192];
            int r;
            while ((r = in.read(buf)) != -1) {
                out.write(buf, 0, r);
            }
            in.close();
            out.close();
            return outFile;
        } catch (IOException e) {
            return null;
        }
    }

    private class ProcessTask extends AsyncTask<File, Integer, File> {

        private String errorMsg;

        @Override
        protected void onPreExecute() {
            progressBar.setVisibility(View.VISIBLE);
            progressBar.setProgress(0);
            tvStatus.setText("מעבד...");
            btnProcess.setEnabled(false);
            btnPickFile.setEnabled(false);
        }

        @Override
        protected File doInBackground(File... files) {
            try {
                File input = files[0];
                WavIO.WavData wd = WavIO.read(input);

                VocalIsolatorProcessor.ProgressListener listener = new VocalIsolatorProcessor.ProgressListener() {
                    @Override
                    public void onProgress(int percent) {
                        publishProgress(percent);
                    }
                };

                short[] vocals = VocalIsolatorProcessor.isolateVocals(wd, listener);

                File outDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC);
                if (!outDir.exists()) outDir.mkdirs();
                File outFile = new File(outDir, "vocals_isolated.wav");
                WavIO.writeMono(outFile, wd.sampleRate, vocals);
                return outFile;
            } catch (Exception e) {
                errorMsg = e.getMessage();
                return null;
            }
        }

        @Override
        protected void onProgressUpdate(Integer... values) {
            progressBar.setProgress(values[0]);
        }

        @Override
        protected void onPostExecute(File result) {
            progressBar.setVisibility(View.INVISIBLE);
            btnProcess.setEnabled(true);
            btnPickFile.setEnabled(true);
            if (result != null) {
                tvStatus.setText("הושלם! נשמר בנתיב:\n" + result.getAbsolutePath());
            } else {
                tvStatus.setText("שגיאה: " + (errorMsg != null ? errorMsg : "לא ידועה"));
            }
        }
    }
}
