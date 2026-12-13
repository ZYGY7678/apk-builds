package com.musicplayer;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.os.Bundle;
import android.os.IBinder;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.View;
import android.widget.AdapterView;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {

    private MusicService musicService;
    private boolean bound = false;
    private TextView tvCurrentSong;
    private TextView tvStatus;
    private ListView lvSongs;
    private EditText etSearch;

    private List<String> allPaths = new ArrayList<>();
    private List<String> allNames = new ArrayList<>();
    private List<String> filteredPaths = new ArrayList<>();
    private List<String> filteredNames = new ArrayList<>();

    private String currentPlayingPath = null;
    private int selectedListIndex = 0;   // highlighted row
    private SongAdapter adapter;

    private ServiceConnection connection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            MusicService.MusicBinder binder = (MusicService.MusicBinder) service;
            musicService = binder.getService();
            bound = true;
            musicService.setOnSongChangedListener(new MusicService.OnSongChangedListener() {
                @Override
                public void onSongChanged(final String songName) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            tvCurrentSong.setText(songName);
                        }
                    });
                }
                @Override
                public void onStatusChanged(final String status) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            tvStatus.setText(status);
                        }
                    });
                }
                @Override
                public void onIndexChanged(final int index) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            // sync highlight with playing song
                            if (index >= 0 && index < filteredPaths.size()) {
                                selectedListIndex = index;
                                adapter.setSelectedIndex(selectedListIndex);
                                lvSongs.smoothScrollToPosition(selectedListIndex);
                            }
                        }
                    });
                }
            });
        }
        @Override
        public void onServiceDisconnected(ComponentName name) {
            bound = false;
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvCurrentSong = (TextView) findViewById(R.id.tvCurrentSong);
        tvStatus      = (TextView) findViewById(R.id.tvStatus);
        lvSongs       = (ListView) findViewById(R.id.lvSongs);
        etSearch      = (EditText) findViewById(R.id.etSearch);

        adapter = new SongAdapter(this, filteredNames, filteredPaths);
        lvSongs.setAdapter(adapter);

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterSongs(s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        lvSongs.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                playSongAt(position);
            }
        });

        Intent intent = new Intent(this, MusicService.class);
        startService(intent);
        bindService(intent, connection, Context.BIND_AUTO_CREATE);

        loadAllSongs();
    }

    private void playSongAt(int position) {
        if (!bound || position < 0 || position >= filteredPaths.size()) return;
        selectedListIndex = position;
        currentPlayingPath = filteredPaths.get(position);
        musicService.setPlaylist(filteredPaths, filteredNames);
        musicService.playSong(currentPlayingPath);
        tvCurrentSong.setText(filteredNames.get(position));
        adapter.setSelectedIndex(selectedListIndex);
        lvSongs.smoothScrollToPosition(selectedListIndex);
    }

    public void openSettings(View v) {
        startActivity(new Intent(this, SettingsActivity.class));
    }

    public void openFavorites(View v) {
        startActivity(new Intent(this, FavoritesActivity.class));
    }

    @Override
    protected void onResume() {
        super.onResume();
        adapter.notifyDataSetChanged();
        // re-sync highlight from service
        if (bound && musicService != null) {
            int idx = musicService.getCurrentIndex();
            if (idx >= 0) {
                selectedListIndex = idx;
                adapter.setSelectedIndex(selectedListIndex);
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (bound) { unbindService(connection); bound = false; }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            switch (event.getKeyCode()) {

                // 5 = עצור/הפעל
                case KeyEvent.KEYCODE_5:
                    if (bound) musicService.togglePlayPause();
                    return true;

                // 8 = הגבר שמע
                case KeyEvent.KEYCODE_8:
                    if (bound) musicService.adjustVolume(1);
                    showToast("עוצמה +");
                    return true;

                // 2 = הנמך שמע
                case KeyEvent.KEYCODE_2:
                    if (bound) musicService.adjustVolume(-1);
                    showToast("עוצמה -");
                    return true;

                // 1 = הוסף/הסר מועדפים
                case KeyEvent.KEYCODE_1:
                    toggleFavoriteCurrentSong();
                    return true;

                // 3 = פתח מועדפים
                case KeyEvent.KEYCODE_3:
                    startActivity(new Intent(this, FavoritesActivity.class));
                    return true;

                // 0 = פתח חיפוש (מיקוד ל-EditText)
                case KeyEvent.KEYCODE_0:
                    etSearch.requestFocus();
                    showToast("חיפוש");
                    return true;

                // * = חיפוש
                case KeyEvent.KEYCODE_STAR:
                    etSearch.requestFocus();
                    showToast("חיפוש");
                    return true;

                // 6 = קפיצה קדימה
                case KeyEvent.KEYCODE_6:
                    if (bound) {
                        int secs = getSharedPreferences("settings", MODE_PRIVATE).getInt("jump_seconds", 10);
                        musicService.seekBy(secs * 1000);
                        showToast("קדימה " + secs + " שניות");
                    }
                    return true;

                // 4 = קפיצה אחורה
                case KeyEvent.KEYCODE_4:
                    if (bound) {
                        int secs = getSharedPreferences("settings", MODE_PRIVATE).getInt("jump_seconds", 10);
                        musicService.seekBy(-secs * 1000);
                        showToast("אחורה " + secs + " שניות");
                    }
                    return true;

                // 9 = שיר הבא
                case KeyEvent.KEYCODE_9:
                    if (bound) {
                        musicService.setPlaylist(filteredPaths, filteredNames);
                        musicService.playNext();
                        showToast("שיר הבא ⏭");
                    }
                    return true;

                // 7 = שיר קודם
                case KeyEvent.KEYCODE_7:
                    if (bound) {
                        musicService.setPlaylist(filteredPaths, filteredNames);
                        musicService.playPrev();
                        showToast("שיר קודם ⏮");
                    }
                    return true;

                // חצים — ניווט ברשימה
                case KeyEvent.KEYCODE_DPAD_DOWN:
                    moveSelection(1);
                    return true;
                case KeyEvent.KEYCODE_DPAD_UP:
                    moveSelection(-1);
                    return true;
                case KeyEvent.KEYCODE_DPAD_CENTER:
                case KeyEvent.KEYCODE_ENTER:
                    playSongAt(selectedListIndex);
                    return true;

                // עוצמה פיזית
                case KeyEvent.KEYCODE_VOLUME_UP:
                    if (bound) musicService.adjustVolume(1);
                    return true;
                case KeyEvent.KEYCODE_VOLUME_DOWN:
                    if (bound) musicService.adjustVolume(-1);
                    return true;

                case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                case KeyEvent.KEYCODE_HEADSETHOOK:
                    if (bound) musicService.togglePlayPause();
                    return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    private void moveSelection(int delta) {
        if (filteredNames.isEmpty()) return;
        selectedListIndex = (selectedListIndex + delta + filteredNames.size()) % filteredNames.size();
        adapter.setSelectedIndex(selectedListIndex);
        lvSongs.smoothScrollToPosition(selectedListIndex);
    }

    private void toggleFavoriteCurrentSong() {
        if (currentPlayingPath == null) {
            showToast("אין שיר מנגן");
            return;
        }
        SharedPreferences prefs = getSharedPreferences("favorites", MODE_PRIVATE);
        String name = tvCurrentSong.getText().toString();
        if (prefs.contains(currentPlayingPath)) {
            prefs.edit().remove(currentPlayingPath).apply();
            showToast("הוסר מהמועדפים");
        } else {
            prefs.edit().putString(currentPlayingPath, name).apply();
            showToast("נוסף למועדפים ❤️");
        }
        adapter.notifyDataSetChanged();
    }

    public void toggleFavoriteSong(String path, String name) {
        SharedPreferences prefs = getSharedPreferences("favorites", MODE_PRIVATE);
        if (prefs.contains(path)) {
            prefs.edit().remove(path).apply();
            showToast("הוסר מהמועדפים");
        } else {
            prefs.edit().putString(path, name).apply();
            showToast("נוסף למועדפים ❤️");
        }
        adapter.notifyDataSetChanged();
    }

    public boolean isFavorite(String path) {
        return getSharedPreferences("favorites", MODE_PRIVATE).contains(path);
    }

    void loadAllSongs() {
        allPaths.clear();
        allNames.clear();
        String[] projection = {
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST
        };
        Cursor cursor = getContentResolver().query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            MediaStore.Audio.Media.IS_MUSIC + " != 0",
            null,
            MediaStore.Audio.Media.TITLE + " ASC"
        );
        if (cursor != null) {
            while (cursor.moveToNext()) {
                allPaths.add(cursor.getString(0));
                String title  = cursor.getString(1);
                String artist = cursor.getString(2);
                allNames.add(title + (artist != null ? " - " + artist : ""));
            }
            cursor.close();
        }
        filterSongs(etSearch != null ? etSearch.getText().toString() : "");
        tvStatus.setText("נמצאו " + allNames.size() + " שירים");
    }

    private void filterSongs(String query) {
        filteredPaths.clear();
        filteredNames.clear();
        String q = query.toLowerCase().trim();
        for (int i = 0; i < allNames.size(); i++) {
            if (q.isEmpty() || allNames.get(i).toLowerCase().contains(q)) {
                filteredPaths.add(allPaths.get(i));
                filteredNames.add(allNames.get(i));
            }
        }
        if (bound) musicService.setPlaylist(filteredPaths, filteredNames);
        adapter.notifyDataSetChanged();
    }

    private void showToast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }
}