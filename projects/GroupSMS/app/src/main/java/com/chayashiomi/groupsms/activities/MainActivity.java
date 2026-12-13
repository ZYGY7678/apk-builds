package com.chayashiomi.groupsms.activities;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.support.v7.app.AppCompatActivity;
import android.support.v7.widget.LinearLayoutManager;
import android.support.v7.widget.RecyclerView;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.TextView;

import com.chayashiomi.groupsms.R;
import com.chayashiomi.groupsms.adapters.GroupAdapter;
import com.chayashiomi.groupsms.models.Group;
import com.chayashiomi.groupsms.utils.DataManager;
import com.chayashiomi.groupsms.utils.PrefsManager;

import java.util.List;

public class MainActivity extends AppCompatActivity implements GroupAdapter.GroupClickListener {

    private RecyclerView recyclerView;
    private GroupAdapter adapter;
    private TextView emptyText;
    private View fabCreateGroup;

    private static final int REQ_PERMISSIONS = 1;
    private static final int REQ_CREATE_GROUP = 2;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Apply theme
        if (PrefsManager.getInstance(this).isDarkMode()) {
            setTheme(R.style.AppTheme_Dark);
        }

        setContentView(R.layout.activity_main);

        recyclerView = (RecyclerView) findViewById(R.id.recyclerGroups);
        emptyText    = (TextView) findViewById(R.id.tvEmpty);
        fabCreateGroup = findViewById(R.id.fabCreateGroup);

        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        fabCreateGroup.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onCreateGroupClicked();
            }
        });
        fabCreateGroup.setNextFocusDownId(R.id.recyclerGroups);

        // Request permissions on Android 6+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            requestPermissions(new String[]{
                Manifest.permission.SEND_SMS,
                Manifest.permission.RECEIVE_SMS,
                Manifest.permission.READ_SMS,
                Manifest.permission.READ_CONTACTS,
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            }, REQ_PERMISSIONS);
        }

        loadGroups();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadGroups();
    }

    private void loadGroups() {
        List<Group> groups = DataManager.getInstance(this).loadGroups();
        if (adapter == null) {
            adapter = new GroupAdapter(this, groups, this);
            recyclerView.setAdapter(adapter);
        } else {
            adapter.updateGroups(groups);
        }
        emptyText.setVisibility(groups.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void onCreateGroupClicked() {
        List<Group> groups = DataManager.getInstance(this).loadGroups();
        if (groups.size() >= 4) {
            new AlertDialog.Builder(this)
                .setTitle(R.string.max_groups)
                .setMessage(R.string.max_groups_msg)
                .setPositiveButton(android.R.string.ok, null)
                .show();
            return;
        }
        Intent intent = new Intent(this, CreateGroupActivity.class);
        intent.putExtra("group_index", groups.size());
        startActivityForResult(intent, REQ_CREATE_GROUP);
    }

    @Override
    public void onGroupClick(Group group) {
        Intent intent = new Intent(this, ChatActivity.class);
        intent.putExtra("group_id", group.getId());
        startActivity(intent);
    }

    @Override
    public void onGroupLongClick(final Group group) {
        new AlertDialog.Builder(this)
            .setTitle(group.getName())
            .setItems(new CharSequence[]{
                getString(R.string.delete_group)
            }, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    if (which == 0) {
                        DataManager.getInstance(MainActivity.this).deleteGroup(group.getId());
                        loadGroups();
                    }
                }
            })
            .show();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_main, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_settings) {
            startActivity(new Intent(this, SettingsActivity.class));
            return true;
        } else if (id == R.id.action_about) {
            startActivity(new Intent(this, AboutActivity.class));
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_CREATE_GROUP && resultCode == RESULT_OK) {
            loadGroups();
        }
    }
}
