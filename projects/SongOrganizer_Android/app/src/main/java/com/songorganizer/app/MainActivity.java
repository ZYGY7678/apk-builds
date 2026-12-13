package com.songorganizer.app;

import android.app.Activity;
import android.content.Intent;
import android.os.AsyncTask;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {

    private static final int REQ_PICK_SOURCE = 1;
    private static final int REQ_PICK_EXCLUDE = 2;
    private static final int MAX_EXCLUDED_DIRS = 64;

    private TextView pathText, logText;
    private Button browseBtn, startBtn, addExcludeBtn, removeExcludeBtn;
    private RadioButton copyRadio, moveRadio;
    private CheckBox fuzzyCheckbox;
    private ProgressBar progressBar;
    private ListView excludeListView;
    private ScrollView logScroll;

    private String sourcePath = null;
    private final List<String> excludedDirs = new ArrayList<>();
    private ArrayAdapter<String> excludeAdapter;

    private boolean running = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        pathText = (TextView) findViewById(R.id.pathText);
        logText = (TextView) findViewById(R.id.logText);
        logScroll = (ScrollView) logText.getParent();
        browseBtn = (Button) findViewById(R.id.browseBtn);
        startBtn = (Button) findViewById(R.id.startBtn);
        addExcludeBtn = (Button) findViewById(R.id.addExcludeBtn);
        removeExcludeBtn = (Button) findViewById(R.id.removeExcludeBtn);
        copyRadio = (RadioButton) findViewById(R.id.copyRadio);
        moveRadio = (RadioButton) findViewById(R.id.moveRadio);
        fuzzyCheckbox = (CheckBox) findViewById(R.id.fuzzyCheckbox);
        progressBar = (ProgressBar) findViewById(R.id.progressBar);
        excludeListView = (ListView) findViewById(R.id.excludeListView);

        excludeAdapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, excludedDirs);
        excludeListView.setAdapter(excludeAdapter);
        excludeListView.setChoiceMode(ListView.CHOICE_MODE_SINGLE);

        browseBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(MainActivity.this, FolderPickerActivity.class);
                startActivityForResult(i, REQ_PICK_SOURCE);
            }
        });

        addExcludeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (excludedDirs.size() >= MAX_EXCLUDED_DIRS) {
                    Toast.makeText(MainActivity.this, R.string.error_max_excluded, Toast.LENGTH_SHORT).show();
                    return;
                }
                Intent i = new Intent(MainActivity.this, FolderPickerActivity.class);
                if (sourcePath != null) i.putExtra(FolderPickerActivity.EXTRA_START_PATH, sourcePath);
                startActivityForResult(i, REQ_PICK_EXCLUDE);
            }
        });

        removeExcludeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                int pos = excludeListView.getCheckedItemPosition();
                if (pos == AdapterView.INVALID_POSITION || pos < 0 || pos >= excludedDirs.size()) return;
                excludedDirs.remove(pos);
                excludeAdapter.notifyDataSetChanged();
            }
        });

        startBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                onStartClicked();
            }
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) return;
        String path = data.getStringExtra(FolderPickerActivity.EXTRA_RESULT_PATH);
        if (path == null) return;

        if (requestCode == REQ_PICK_SOURCE) {
            sourcePath = path;
            pathText.setText(path);
        } else if (requestCode == REQ_PICK_EXCLUDE) {
            String canonical = canonicalize(path);
            for (String existing : excludedDirs) {
                if (canonicalize(existing).equalsIgnoreCase(canonical)) return; // already in list
            }
            excludedDirs.add(path);
            excludeAdapter.notifyDataSetChanged();
        }
    }

    private static String canonicalize(String path) {
        try {
            return new File(path).getCanonicalPath();
        } catch (Exception e) {
            return new File(path).getAbsolutePath();
        }
    }

    private void onStartClicked() {
        if (running) return;
        if (TextUtils.isEmpty(sourcePath)) {
            Toast.makeText(this, R.string.error_choose_folder, Toast.LENGTH_SHORT).show();
            return;
        }

        logText.setText("");
        progressBar.setProgress(0);
        setRunning(true);

        final boolean moveMode = moveRadio.isChecked();
        final boolean fuzzyMatching = fuzzyCheckbox.isChecked();
        final File source = new File(sourcePath);
        final List<String> excludedSnapshot = new ArrayList<>(excludedDirs);

        new OrganizeTask(moveMode, fuzzyMatching, excludedSnapshot).execute(source);
    }

    private void setRunning(boolean r) {
        running = r;
        startBtn.setEnabled(!r);
        addExcludeBtn.setEnabled(!r);
        removeExcludeBtn.setEnabled(!r);
        excludeListView.setEnabled(!r);
        browseBtn.setEnabled(!r);
        fuzzyCheckbox.setEnabled(!r);
        copyRadio.setEnabled(!r);
        moveRadio.setEnabled(!r);
    }

    private void appendLog(String line) {
        logText.append(line + "\n");
        logScroll.post(new Runnable() {
            @Override public void run() { logScroll.fullScroll(View.FOCUS_DOWN); }
        });
    }

    /** Runs OrganizerEngine.run() off the UI thread; publishProgress carries
     *  both log lines and progress-bar updates back to the UI thread. */
    private class OrganizeTask extends AsyncTask<File, Object, Void> {
        private final boolean moveMode;
        private final boolean fuzzyMatching;
        private final List<String> excluded;

        OrganizeTask(boolean moveMode, boolean fuzzyMatching, List<String> excluded) {
            this.moveMode = moveMode;
            this.fuzzyMatching = fuzzyMatching;
            this.excluded = excluded;
        }

        @Override
        protected Void doInBackground(File... params) {
            OrganizerEngine engine = new OrganizerEngine(new OrganizerEngine.Listener() {
                @Override public void log(String line) { publishProgress("log", line); }
                @Override public void progress(int value, int max) { publishProgress("progress", value, max); }
            }, excluded, fuzzyMatching);
            engine.run(params[0], moveMode);
            return null;
        }

        @Override
        protected void onProgressUpdate(Object... values) {
            if ("log".equals(values[0])) {
                appendLog((String) values[1]);
            } else {
                int value = (Integer) values[1];
                int max = (Integer) values[2];
                progressBar.setMax(max);
                progressBar.setProgress(value);
            }
        }

        @Override
        protected void onPostExecute(Void aVoid) {
            setRunning(false);
        }
    }
}
