package com.musicplayer;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.IBinder;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class FavoritesActivity extends Activity {

    private MusicService musicService;
    private boolean bound = false;
    private List<String> favPaths = new ArrayList<>();
    private List<String> favNames = new ArrayList<>();
    private FavAdapter adapter;
    private ListView lv;
    private int selectedIndex = 0;

    private ServiceConnection connection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            MusicService.MusicBinder binder = (MusicService.MusicBinder) service;
            musicService = binder.getService();
            bound = true;
        }
        @Override
        public void onServiceDisconnected(ComponentName name) {
            bound = false;
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setBackgroundColor(0xFF1a1a2e);

        TextView title = new TextView(this);
        title.setText("⭐ מועדפים");
        title.setTextSize(20);
        title.setTextColor(0xFFe94560);
        title.setPadding(16, 24, 16, 16);
        layout.addView(title);

        TextView hint = new TextView(this);
        hint.setText("חצים לניווט | Enter להפעלה | 1 להסרה");
        hint.setTextSize(11);
        hint.setTextColor(0xFF888888);
        hint.setPadding(16, 0, 16, 8);
        layout.addView(hint);

        lv = new ListView(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        lv.setLayoutParams(params);
        layout.addView(lv);
        setContentView(layout);

        loadFavorites();
        adapter = new FavAdapter();
        lv.setAdapter(adapter);

        lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                playAt(position);
            }
        });

        Intent intent = new Intent(this, MusicService.class);
        bindService(intent, connection, Context.BIND_AUTO_CREATE);
    }

    private void playAt(int position) {
        if (!bound || position < 0 || position >= favPaths.size()) return;
        selectedIndex = position;
        musicService.setPlaylist(favPaths, favNames);
        musicService.playSong(favPaths.get(position));
        Toast.makeText(this, "מנגן: " + favNames.get(position), Toast.LENGTH_SHORT).show();
        adapter.notifyDataSetChanged();
    }

    private void loadFavorites() {
        favPaths.clear();
        favNames.clear();
        SharedPreferences prefs = getSharedPreferences("favorites", MODE_PRIVATE);
        Map<String, ?> all = prefs.getAll();
        for (Map.Entry<String, ?> entry : all.entrySet()) {
            favPaths.add(entry.getKey());
            favNames.add(entry.getValue().toString());
        }
    }

    private void removeFav(int position) {
        String path = favPaths.get(position);
        getSharedPreferences("favorites", MODE_PRIVATE).edit().remove(path).apply();
        favPaths.remove(position);
        favNames.remove(position);
        if (selectedIndex >= favPaths.size()) selectedIndex = favPaths.size() - 1;
        adapter.notifyDataSetChanged();
        Toast.makeText(this, "הוסר מהמועדפים", Toast.LENGTH_SHORT).show();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            switch (event.getKeyCode()) {
                case KeyEvent.KEYCODE_3:
                    finish();
                    return true;
                case KeyEvent.KEYCODE_5:
                    if (bound) musicService.togglePlayPause();
                    return true;
                case KeyEvent.KEYCODE_1:
                    if (!favPaths.isEmpty()) removeFav(selectedIndex);
                    return true;
                case KeyEvent.KEYCODE_9:
                    if (bound) musicService.playNext();
                    return true;
                case KeyEvent.KEYCODE_7:
                    if (bound) musicService.playPrev();
                    return true;
                case KeyEvent.KEYCODE_DPAD_DOWN:
                    if (!favPaths.isEmpty()) {
                        selectedIndex = (selectedIndex + 1) % favPaths.size();
                        adapter.notifyDataSetChanged();
                        lv.smoothScrollToPosition(selectedIndex);
                    }
                    return true;
                case KeyEvent.KEYCODE_DPAD_UP:
                    if (!favPaths.isEmpty()) {
                        selectedIndex = (selectedIndex - 1 + favPaths.size()) % favPaths.size();
                        adapter.notifyDataSetChanged();
                        lv.smoothScrollToPosition(selectedIndex);
                    }
                    return true;
                case KeyEvent.KEYCODE_DPAD_CENTER:
                case KeyEvent.KEYCODE_ENTER:
                    playAt(selectedIndex);
                    return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (bound) { unbindService(connection); bound = false; }
    }

    private class FavAdapter extends ArrayAdapter<String> {
        FavAdapter() {
            super(FavoritesActivity.this, 0, favNames);
        }

        @Override
        public View getView(final int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                LinearLayout row = new LinearLayout(getContext());
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setPadding(16, 12, 16, 12);

                TextView tvName = new TextView(getContext());
                tvName.setId(android.R.id.text1);
                tvName.setTextColor(0xFFffffff);
                tvName.setTextSize(13);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                tvName.setLayoutParams(lp);
                row.addView(tvName);

                TextView tvHeart = new TextView(getContext());
                tvHeart.setId(android.R.id.text2);
                tvHeart.setText("❤️");
                tvHeart.setTextSize(20);
                tvHeart.setPadding(8, 0, 0, 0);
                row.addView(tvHeart);

                convertView = row;
            }

            // הדגשה כחולה
            if (position == selectedIndex) {
                convertView.setBackgroundColor(0xFF1565C0);
            } else {
                convertView.setBackgroundColor(position % 2 == 0 ? 0xFF0f3460 : 0xFF16213e);
            }

            TextView tvName  = (TextView) convertView.findViewById(android.R.id.text1);
            TextView tvHeart = (TextView) convertView.findViewById(android.R.id.text2);

            tvName.setText(favNames.get(position));
            final int pos = position;
            tvHeart.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    removeFav(pos);
                }
            });

            return convertView;
        }
    }
}