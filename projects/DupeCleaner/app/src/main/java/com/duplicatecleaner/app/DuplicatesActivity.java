package com.duplicatecleaner.app;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.AsyncTask;
import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;
import android.view.View;
import android.widget.Button;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class DuplicatesActivity extends AppCompatActivity {

    private ListView listView;
    private TextView tvEmpty;
    private Button btnDelete;
    private DuplicateListAdapter adapter;
    private List<DuplicateGroup> groups;

    // Groups needing internal-vs-sdcard decision, queued for sequential dialogs.
    private List<DuplicateGroup> pendingStorageDecisions = new ArrayList<DuplicateGroup>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_duplicates);

        listView = (ListView) findViewById(R.id.listView);
        tvEmpty = (TextView) findViewById(R.id.tvEmpty);
        btnDelete = (Button) findViewById(R.id.btnDelete);

        groups = MainActivity.lastScanResult;
        if (groups == null) groups = new ArrayList<DuplicateGroup>();

        if (groups.isEmpty()) {
            listView.setVisibility(View.GONE);
            tvEmpty.setVisibility(View.VISIBLE);
        } else {
            adapter = new DuplicateListAdapter(this, groups);
            listView.setAdapter(adapter);

            for (DuplicateGroup g : groups) {
                if (g.needsStorageDecision) pendingStorageDecisions.add(g);
            }
        }

        btnDelete.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmAndDelete();
            }
        });

        if (!pendingStorageDecisions.isEmpty()) {
            showNextStorageDecision();
        }
    }

    /**
     * Walks through groups whose duplicates span internal storage and the sd card,
     * asking the user per-group where to delete from, or to skip that group entirely.
     */
    private void showNextStorageDecision() {
        if (pendingStorageDecisions.isEmpty()) return;

        final DuplicateGroup g = pendingStorageDecisions.remove(0);

        new AlertDialog.Builder(this)
                .setTitle(R.string.storage_conflict_title)
                .setMessage(R.string.storage_conflict_message)
                .setCancelable(false)
                .setPositiveButton(R.string.btn_delete_internal, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        resolveStorageGroup(g, false);
                        showNextStorageDecision();
                    }
                })
                .setNegativeButton(R.string.btn_delete_sdcard, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        resolveStorageGroup(g, true);
                        showNextStorageDecision();
                    }
                })
                .setNeutralButton(R.string.btn_skip, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        for (FileEntry fe : g.files) {
                            fe.checked = false;
                            fe.markedForDeletion = false;
                        }
                        adapter.notifyDataSetChanged();
                        showNextStorageDecision();
                    }
                })
                .show();
    }

    /**
     * Marks for deletion every copy of this group located on the chosen storage
     * (deleteFromSd=true means delete the sd-card copies, keep the internal one).
     */
    private void resolveStorageGroup(DuplicateGroup g, boolean deleteFromSd) {
        for (FileEntry fe : g.files) {
            boolean shouldDelete = (fe.isOnSdCard == deleteFromSd);
            fe.markedForDeletion = shouldDelete;
            fe.checked = shouldDelete;
        }
        adapter.notifyDataSetChanged();
    }

    private void confirmAndDelete() {
        final List<FileEntry> toDelete = collectCheckedFiles();
        if (toDelete.isEmpty()) {
            Toast.makeText(this, R.string.no_duplicates, Toast.LENGTH_SHORT).show();
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle(R.string.confirm_delete_title)
                .setMessage(R.string.confirm_delete_message)
                .setPositiveButton(R.string.btn_confirm, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        new DeleteTask().execute(toDelete);
                    }
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private List<FileEntry> collectCheckedFiles() {
        List<FileEntry> checked = new ArrayList<FileEntry>();
        for (DuplicateGroup g : groups) {
            for (FileEntry fe : g.files) {
                if (fe.checked) checked.add(fe);
            }
        }
        return checked;
    }

    private class DeleteTask extends AsyncTask<List<FileEntry>, Void, Integer> {

        @Override
        protected Integer doInBackground(List<FileEntry>[] params) {
            List<FileEntry> files = params[0];
            int deletedCount = 0;
            for (FileEntry fe : files) {
                File f = new File(fe.path);
                if (f.exists() && f.delete()) {
                    deletedCount++;
                }
            }
            return deletedCount;
        }

        @Override
        protected void onPostExecute(Integer deletedCount) {
            if (isFinishing()) return;

            // remove deleted entries from the groups/adapter data
            for (Iterator<DuplicateGroup> git = groups.iterator(); git.hasNext(); ) {
                DuplicateGroup g = git.next();
                for (Iterator<FileEntry> fit = g.files.iterator(); fit.hasNext(); ) {
                    FileEntry fe = fit.next();
                    if (fe.checked && !new File(fe.path).exists()) {
                        fit.remove();
                    }
                }
                if (g.files.size() < 2) git.remove();
            }

            Toast.makeText(DuplicatesActivity.this, R.string.delete_done, Toast.LENGTH_LONG).show();

            adapter = new DuplicateListAdapter(DuplicatesActivity.this, groups);
            listView.setAdapter(adapter);

            if (groups.isEmpty()) {
                listView.setVisibility(View.GONE);
                tvEmpty.setVisibility(View.VISIBLE);
            }
        }
    }
}
