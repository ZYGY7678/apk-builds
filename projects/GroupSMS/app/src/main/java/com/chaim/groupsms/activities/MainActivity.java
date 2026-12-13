package com.chaim.groupsms.activities;

import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.support.v7.app.AlertDialog;
import android.support.v7.app.AppCompatActivity;
import android.support.v7.widget.LinearLayoutManager;
import android.support.v7.widget.RecyclerView;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;

import com.chaim.groupsms.R;
import com.chaim.groupsms.adapters.GroupsAdapter;
import com.chaim.groupsms.models.Group;
import com.chaim.groupsms.utils.DataManager;

import java.util.List;

public class MainActivity extends AppCompatActivity implements GroupsAdapter.OnGroupClickListener {

    private RecyclerView recyclerView;
    private GroupsAdapter adapter;
    private TextView tvEmpty;
    private DataManager dm;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applyTheme();
        setContentView(R.layout.activity_main);

        dm = DataManager.getInstance(this);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(R.string.app_name);
        }

        recyclerView = findViewById(R.id.recycler_groups);
        tvEmpty = findViewById(R.id.tv_empty);
        ImageButton btnCreate = findViewById(R.id.btn_create_group);

        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        List<Group> groups = dm.getGroups();
        adapter = new GroupsAdapter(this, groups, this);
        recyclerView.setAdapter(adapter);

        updateEmptyState(groups);

        btnCreate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, CreateGroupActivity.class));
            }
        });

        btnCreate.setOnKeyListener(new View.OnKeyListener() {
            @Override
            public boolean onKey(View v, int keyCode, KeyEvent event) {
                if (event.getAction() == KeyEvent.ACTION_DOWN &&
                        (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_CENTER)) {
                    startActivity(new Intent(MainActivity.this, CreateGroupActivity.class));
                    return true;
                }
                return false;
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        List<Group> groups = dm.getGroups();
        adapter.updateData(groups);
        updateEmptyState(groups);
    }

    private void updateEmptyState(List<Group> groups) {
        if (groups == null || groups.isEmpty()) {
            tvEmpty.setVisibility(View.VISIBLE);
            recyclerView.setVisibility(View.GONE);
        } else {
            tvEmpty.setVisibility(View.GONE);
            recyclerView.setVisibility(View.VISIBLE);
        }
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
                .setItems(new String[]{
                        getString(R.string.delete_group)
                }, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) {
                            new AlertDialog.Builder(MainActivity.this)
                                    .setTitle(R.string.confirm_delete)
                                    .setMessage(R.string.confirm_delete_msg)
                                    .setPositiveButton(R.string.yes, new DialogInterface.OnClickListener() {
                                        @Override
                                        public void onClick(DialogInterface d, int w) {
                                            dm.deleteGroup(group.getId());
                                            List<Group> groups = dm.getGroups();
                                            adapter.updateData(groups);
                                            updateEmptyState(groups);
                                        }
                                    })
                                    .setNegativeButton(R.string.no, null)
                                    .show();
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

    private void applyTheme() {
        DataManager dm = DataManager.getInstance(this);
        if (dm.isDarkMode()) {
            setTheme(R.style.AppThemeDark);
        } else {
            setTheme(R.style.AppTheme);
        }
    }
}
