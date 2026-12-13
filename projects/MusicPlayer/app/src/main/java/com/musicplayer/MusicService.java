package com.musicplayer;

import android.app.Service;
import android.content.Intent;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Binder;
import android.os.Build;
import android.os.IBinder;
import android.media.PlaybackParams;

import java.io.IOException;
import java.util.List;
import java.util.ArrayList;

public class MusicService extends Service {

    private final IBinder binder = new MusicBinder();
    private MediaPlayer mediaPlayer;
    private AudioManager audioManager;
    private OnSongChangedListener listener;

    private float currentSpeed = 1.0f;
    private float currentPitch = 1.0f;
    private String currentPath = null;

    // playlist for next/prev
    private List<String> playlist = new ArrayList<>();
    private List<String> playlistNames = new ArrayList<>();
    private int currentIndex = -1;

    public interface OnSongChangedListener {
        void onSongChanged(String songName);
        void onStatusChanged(String status);
        void onIndexChanged(int index);
    }

    public class MusicBinder extends Binder {
        MusicService getService() {
            return MusicService.this;
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        audioManager = (AudioManager) getSystemService(AUDIO_SERVICE);
        mediaPlayer = new MediaPlayer();
        mediaPlayer.setAudioStreamType(AudioManager.STREAM_MUSIC);

        mediaPlayer.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
            @Override
            public void onCompletion(MediaPlayer mp) {
                // auto next
                playNext();
            }
        });
    }

    @Override
    public IBinder onBind(Intent intent) {
        return binder;
    }

    public void setOnSongChangedListener(OnSongChangedListener l) {
        this.listener = l;
    }

    public void setPlaylist(List<String> paths, List<String> names) {
        this.playlist = new ArrayList<>(paths);
        this.playlistNames = new ArrayList<>(names);
    }

    public void playSongAtIndex(int index) {
        if (index < 0 || index >= playlist.size()) return;
        currentIndex = index;
        playSong(playlist.get(index));
        if (listener != null) listener.onIndexChanged(currentIndex);
    }

    public void playNext() {
        if (playlist.isEmpty()) return;
        int next = (currentIndex + 1) % playlist.size();
        playSongAtIndex(next);
    }

    public void playPrev() {
        if (playlist.isEmpty()) return;
        int prev = (currentIndex - 1 + playlist.size()) % playlist.size();
        playSongAtIndex(prev);
    }

    public int getCurrentIndex() { return currentIndex; }

    public void playSong(String path) {
        try {
            // update index if playing from list
            for (int i = 0; i < playlist.size(); i++) {
                if (playlist.get(i).equals(path)) {
                    currentIndex = i;
                    break;
                }
            }
            currentPath = path;
            mediaPlayer.reset();
            mediaPlayer.setDataSource(path);
            mediaPlayer.prepare();
            applyPlaybackParams();
            mediaPlayer.start();
            String name = path.substring(path.lastIndexOf("/") + 1);
            if (currentIndex >= 0 && currentIndex < playlistNames.size()) {
                name = playlistNames.get(currentIndex);
            }
            if (listener != null) {
                listener.onSongChanged(name);
                listener.onStatusChanged("▶ מנגן");
                listener.onIndexChanged(currentIndex);
            }
        } catch (IOException e) {
            if (listener != null) listener.onStatusChanged("שגיאה בטעינה");
        }
    }

    public void togglePlayPause() {
        if (mediaPlayer.isPlaying()) {
            mediaPlayer.pause();
            if (listener != null) listener.onStatusChanged("⏸ מושהה");
        } else {
            mediaPlayer.start();
            if (listener != null) listener.onStatusChanged("▶ מנגן");
        }
    }

    public boolean isPlaying() {
        return mediaPlayer != null && mediaPlayer.isPlaying();
    }

    public void adjustVolume(int direction) {
        int flag = direction > 0 ?
            AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER;
        audioManager.adjustStreamVolume(
            AudioManager.STREAM_MUSIC, flag,
            AudioManager.FLAG_SHOW_UI
        );
    }

    public void adjustSpeed(float delta) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            currentSpeed = Math.max(0.5f, Math.min(2.0f, currentSpeed + delta));
            applyPlaybackParams();
            if (listener != null)
                listener.onStatusChanged("מהירות: " + String.format("%.1f", currentSpeed) + "x");
        } else {
            if (listener != null)
                listener.onStatusChanged("מהירות דורשת Android 6+");
        }
    }

    private void applyPlaybackParams() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                PlaybackParams params = new PlaybackParams();
                params.setSpeed(currentSpeed);
                params.setPitch(currentPitch);
                mediaPlayer.setPlaybackParams(params);
            } catch (Exception e) {
                // ignore
            }
        }
    }

    public void seekBy(int millisDelta) {
        if (mediaPlayer != null && currentPath != null) {
            int current = mediaPlayer.getCurrentPosition();
            int duration = mediaPlayer.getDuration();
            int newPos = Math.max(0, Math.min(duration, current + millisDelta));
            mediaPlayer.seekTo(newPos);
            if (listener != null) {
                int secs = newPos / 1000;
                listener.onStatusChanged("⏱ " + (secs / 60) + ":" + String.format("%02d", secs % 60));
            }
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (mediaPlayer != null) {
            mediaPlayer.release();
            mediaPlayer = null;
        }
    }
}