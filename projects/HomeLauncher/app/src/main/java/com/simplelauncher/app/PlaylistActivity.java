package com.simplelauncher.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ListView;

import java.util.ArrayList;
import java.util.List;

public class PlaylistActivity extends Activity {

    private static final int REQ_STORAGE = 102;
    private List<MusicScanner.Track> tracks;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_playlist);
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
        loadList();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_STORAGE && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            loadList();
        }
    }

    private void loadList() {
        tracks = MusicScanner.scanLocalTracks(this);
        List<String> titles = new ArrayList<>();
        for (MusicScanner.Track t : tracks) {
            titles.add(t.title);
        }

        ListView listView = (ListView) findViewById(R.id.playlist_list);
        listView.setAdapter(new ArrayAdapter<>(this, R.layout.app_list_item, titles));
        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                Intent intent = new Intent(PlaylistActivity.this, PlayerActivity.class);
                intent.putExtra("start_index", position);
                startActivity(intent);
            }
        });
    }
}