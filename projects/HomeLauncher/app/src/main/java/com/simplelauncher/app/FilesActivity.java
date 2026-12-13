package com.simplelauncher.app;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * A plain local file/folder browser rooted at the device's own external
 * storage directory (Environment.getExternalStorageDirectory()).
 * This never touches the network — it only lists and opens files that
 * already exist locally on the device.
 */
public class FilesActivity extends Activity {

    private static final int REQ_STORAGE = 103;

    private File currentDir;
    private List<File> entries = new ArrayList<>();
    private TextView tvPath;
    private MediaPlayer player;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_files);

        tvPath = (TextView) findViewById(R.id.tv_current_path);
        currentDir = Environment.getExternalStorageDirectory();

        ensurePermissionAndList();
    }

    private void ensurePermissionAndList() {
        if (Build.VERSION.SDK_INT >= 23 &&
                checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, REQ_STORAGE);
            return;
        }
        listDir(currentDir);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_STORAGE && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            listDir(currentDir);
        }
    }

    private void listDir(File dir) {
        currentDir = dir;
        tvPath.setText(dir.getAbsolutePath());

        entries.clear();
        File[] files = dir.listFiles();
        if (files != null) {
            entries.addAll(Arrays.asList(files));
        }
        java.util.Collections.sort(entries, new Comparator<File>() {
            @Override public int compare(File a, File b) {
                if (a.isDirectory() != b.isDirectory()) {
                    return a.isDirectory() ? -1 : 1;
                }
                return a.getName().compareToIgnoreCase(b.getName());
            }
        });

        List<String> labels = new ArrayList<>();
        if (currentDir.getParentFile() != null) {
            labels.add("..");
        }
        for (File f : entries) {
            labels.add(f.isDirectory() ? "\uD83D\uDCC1 " + f.getName() : f.getName());
        }

        ListView listView = (ListView) findViewById(R.id.files_list);
        listView.setAdapter(new ArrayAdapter<>(this, R.layout.app_list_item, labels));
        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                boolean hasParent = currentDir.getParentFile() != null;
                if (hasParent && position == 0) {
                    listDir(currentDir.getParentFile());
                    return;
                }
                int index = hasParent ? position - 1 : position;
                File selected = entries.get(index);
                if (selected.isDirectory()) {
                    listDir(selected);
                } else {
                    playLocalFile(selected);
                }
            }
        });
    }

    private void playLocalFile(File file) {
        String name = file.getName().toLowerCase();
        if (name.endsWith(".mp3") || name.endsWith(".wav") || name.endsWith(".ogg") || name.endsWith(".m4a")) {
            if (player != null) {
                player.release();
            }
            player = new MediaPlayer();
            try {
                player.setDataSource(file.getAbsolutePath()); // local path only
                player.prepare();
                player.start();
                Toast.makeText(this, file.getName(), Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(this, "\u05DC\u05D0 \u05E0\u05D9\u05EA\u05DF \u05DC\u05E0\u05D2\u05DF", Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (player != null) {
            player.release();
            player = null;
        }
    }
}
