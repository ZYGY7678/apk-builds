package com.simplelauncher.app;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.IOException;

/**
 * Fully local voice-recording screen. Recordings are written only to this
 * app's own private storage directory (getFilesDir()) and are only ever
 * played back locally with MediaPlayer. Nothing here is sent anywhere —
 * no network, no sharing, no external apps.
 */
public class RecordActivity extends Activity {

    private static final int REQ_MIC = 201;

    private MediaRecorder recorder;
    private MediaPlayer player;
    private boolean isRecording = false;
    private TextView tvStatus;
    private TextView btnToggle;
    private File outputFile;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_record);

        tvStatus = (TextView) findViewById(R.id.tv_record_status);
        btnToggle = (TextView) findViewById(R.id.btn_record_toggle);
        tvStatus.setText(getString(R.string.record_status_idle));

        outputFile = new File(getFilesDir(), "last_recording.3gp");

        btnToggle.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggleRecording(); }
        });

        findViewById(R.id.btn_record_play).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { playLastRecording(); }
        });
    }

    private void toggleRecording() {
        if (isRecording) {
            stopRecording();
        } else {
            if (Build.VERSION.SDK_INT >= 23 &&
                    checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
                return;
            }
            startRecording();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_MIC && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startRecording();
        }
    }

    private void startRecording() {
        recorder = new MediaRecorder();
        recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
        recorder.setOutputFormat(MediaRecorder.OutputFormat.THREE_GPP);
        recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB);
        recorder.setOutputFile(outputFile.getAbsolutePath()); // local file only

        try {
            recorder.prepare();
            recorder.start();
            isRecording = true;
            tvStatus.setText(getString(R.string.record_status_recording));
            btnToggle.setText("\u25A0");
        } catch (IOException e) {
            Toast.makeText(this, "\u05D4\u05D4\u05E7\u05DC\u05D8\u05D4 \u05E0\u05DB\u05E9\u05DC\u05D4", Toast.LENGTH_SHORT).show();
            recorder = null;
        }
    }

    private void stopRecording() {
        if (recorder != null) {
            try {
                recorder.stop();
            } catch (Exception ignored) { }
            recorder.release();
            recorder = null;
        }
        isRecording = false;
        tvStatus.setText(getString(R.string.record_status_idle));
        btnToggle.setText("\u25CF");
    }

    private void playLastRecording() {
        if (!outputFile.exists()) {
            Toast.makeText(this, getString(R.string.no_files_found), Toast.LENGTH_SHORT).show();
            return;
        }
        if (player != null) {
            player.release();
        }
        player = new MediaPlayer();
        try {
            player.setDataSource(outputFile.getAbsolutePath()); // local file only
            player.prepare();
            player.start();
        } catch (IOException e) {
            Toast.makeText(this, "\u05DC\u05D0 \u05E0\u05D9\u05EA\u05DF \u05DC\u05E0\u05D2\u05DF", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (recorder != null) {
            try { recorder.stop(); } catch (Exception ignored) { }
            recorder.release();
            recorder = null;
        }
        if (player != null) {
            player.release();
            player = null;
        }
    }
}