package com.simplelauncher.app;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.util.List;

/**
 * Plays audio strictly from a local file path on the device.
 * MediaPlayer is only ever given a local file path here — never a URL —
 * so nothing in this screen touches the network.
 */
public class PlayerActivity extends Activity {

    private static final int REQ_STORAGE = 101;

    private MediaPlayer player;
    private List<MusicScanner.Track> tracks;
    private int currentIndex = 0;
    private TextView tvTitle;
    private TextView btnPlayPause;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_player);

        tvTitle = (TextView) findViewById(R.id.tv_track_title);
        btnPlayPause = (TextView) findViewById(R.id.btn_play_pause);

        btnPlayPause.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { togglePlayPause(); }
        });
        findViewById(R.id.btn_next).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { skip(1); }
        });
        findViewById(R.id.btn_prev).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { skip(-1); }
        });

        ensurePermissionAndLoad();
    }

    private void ensurePermissionAndLoad() {
        if (Build.VERSION.SDK_INT >= 23) {
            String perm = Build.VERSION.SDK_INT >= 33
                    ? Manifest.permission.READ_MEDIA_AUDIO
                    : Manifest.permission.READ_EXTERNAL_STORAGE;
            if (checkSelfPermission(perm) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{perm}, REQ_STORAGE);
                return;
            }
        }
        startScanAndLoad();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_STORAGE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startScanAndLoad();
            } else {
                tvTitle.setText(getString(R.string.no_files_found));
            }
        }
    }

    private void startScanAndLoad() {
        tracks = MusicScanner.scanLocalTracks(this);
        int startIndex = getIntent().getIntExtra("start_index", 0);
        if (tracks.isEmpty()) {
            tvTitle.setText(getString(R.string.no_files_found));
        } else {
            loadTrack(startIndex);
        }
    }

    private void loadTrack(int index) {
        if (tracks == null || tracks.isEmpty()) return;
        currentIndex = ((index % tracks.size()) + tracks.size()) % tracks.size();
        MusicScanner.Track t = tracks.get(currentIndex);
        tvTitle.setText(t.title);

        releasePlayer();
        player = new MediaPlayer();
        try {
            player.setDataSource(t.path); // local file path only, no URL
            player.prepare();
        } catch (IOException e) {
            Toast.makeText(this, "\u05DC\u05D0 \u05E0\u05D9\u05EA\u05DF \u05DC\u05E0\u05D2\u05DF \u05E7\u05D5\u05D1\u05E5 \u05D6\u05D4", Toast.LENGTH_SHORT).show();
        }
        btnPlayPause.setText("\u25B6");
    }

    private void togglePlayPause() {
        if (player == null) return;
        if (player.isPlaying()) {
            player.pause();
            btnPlayPause.setText("\u25B6");
        } else {
            player.start();
            btnPlayPause.setText("\u23F8");
        }
    }

    private void skip(int direction) {
        loadTrack(currentIndex + direction);
    }

    private void releasePlayer() {
        if (player != null) {
            player.release();
            player = null;
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        releasePlayer();
    }
}