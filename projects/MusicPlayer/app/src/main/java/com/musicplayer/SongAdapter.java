package com.musicplayer;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import java.util.List;

public class SongAdapter extends ArrayAdapter<String> {

    private List<String> names;
    private List<String> paths;
    private MainActivity activity;
    private int selectedIndex = -1;
    private int cachedColor = 0xFFFFFFFF;
    private int cachedFontSize = 14;

    public SongAdapter(MainActivity context, List<String> names, List<String> paths) {
        super(context, R.layout.item_song, names);
        this.activity = context;
        this.names = names;
        this.paths = paths;
        loadPrefs();
    }

    public void loadPrefs() {
        SharedPreferences prefs = activity.getSharedPreferences("settings", Context.MODE_PRIVATE);
        cachedColor    = prefs.getInt("text_color", 0xFFFFFFFF);
        cachedFontSize = prefs.getInt("font_size", 14);
    }

    public void setSelectedIndex(int index) {
        this.selectedIndex = index;
        // לא קוראים notifyDataSetChanged כאן — MainActivity מטפל בגלילה
        notifyDataSetChanged();
    }

    @Override
    public View getView(final int position, View convertView, ViewGroup parent) {
        if (convertView == null) {
            convertView = LayoutInflater.from(getContext()).inflate(R.layout.item_song, parent, false);
        }

        TextView tvName  = (TextView) convertView.findViewById(R.id.tvSongName);
        TextView tvHeart = (TextView) convertView.findViewById(R.id.tvHeart);

        final String path = paths.get(position);
        final String name = names.get(position);

        tvName.setText(name);
        tvName.setTextSize(cachedFontSize);
        tvHeart.setText(activity.isFavorite(path) ? "❤️" : "🤍");

        if (position == selectedIndex) {
            convertView.setBackgroundColor(0xFF1565C0);
            tvName.setTextColor(0xFFFFFFFF);
        } else {
            convertView.setBackgroundColor(position % 2 == 0 ? 0xFF0f3460 : 0xFF16213e);
            tvName.setTextColor(cachedColor);
        }

        final String finalPath = path;
        final String finalName = name;
        tvHeart.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                activity.toggleFavoriteSong(finalPath, finalName);
            }
        });

        return convertView;
    }
}