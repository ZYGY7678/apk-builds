package com.songorganizer.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Environment;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ListView;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Minimal folder browser: KitKat (Android 4.4.4) predates the Storage
 * Access Framework's folder-picker UI (that arrived in Lollipop), so this
 * is a plain ListView drill-down over java.io.File instead - starts at
 * external storage, ".." goes up, tapping a folder goes in, and "בחר
 * תיקייה זו" returns the folder currently shown.
 *
 * Used both for "which folder to scan" and for "which folder to exclude" -
 * the caller doesn't need to know the difference; only the result path is
 * read back.
 */
public class FolderPickerActivity extends Activity {

    public static final String EXTRA_RESULT_PATH = "result_path";
    public static final String EXTRA_START_PATH = "start_path";

    private File currentDir;
    private TextView pathLabel;
    private ListView listView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_folder_picker);

        pathLabel = (TextView) findViewById(R.id.pathLabel);
        listView = (ListView) findViewById(R.id.folderListView);
        Button selectBtn = (Button) findViewById(R.id.selectFolderBtn);

        String startPath = getIntent().getStringExtra(EXTRA_START_PATH);
        currentDir = (startPath != null) ? new File(startPath)
                : Environment.getExternalStorageDirectory();
        if (!currentDir.isDirectory()) currentDir = Environment.getExternalStorageDirectory();

        refresh();

        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                List<File> subDirs = listSubDirs(currentDir);
                boolean hasParent = currentDir.getParentFile() != null;
                if (hasParent && position == 0) {
                    currentDir = currentDir.getParentFile();
                } else {
                    int idx = hasParent ? position - 1 : position;
                    currentDir = subDirs.get(idx);
                }
                refresh();
            }
        });

        selectBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent result = new Intent();
                result.putExtra(EXTRA_RESULT_PATH, currentDir.getAbsolutePath());
                setResult(RESULT_OK, result);
                finish();
            }
        });
    }

    private List<File> listSubDirs(File dir) {
        File[] entries = dir.listFiles();
        List<File> dirs = new ArrayList<>();
        if (entries != null) {
            for (File f : entries) if (f.isDirectory() && !f.isHidden()) dirs.add(f);
        }
        Collections.sort(dirs, new Comparator<File>() {
            @Override public int compare(File a, File b) {
                return a.getName().compareToIgnoreCase(b.getName());
            }
        });
        return dirs;
    }

    private void refresh() {
        pathLabel.setText(currentDir.getAbsolutePath());
        List<File> subDirs = listSubDirs(currentDir);

        List<String> rows = new ArrayList<>();
        boolean hasParent = currentDir.getParentFile() != null;
        if (hasParent) rows.add(".. (תיקיית אב)");
        for (File f : subDirs) rows.add(f.getName());

        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_list_item_1, rows);
        listView.setAdapter(adapter);
    }
}
