package com.chiya.groupsms.activities;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.chiya.groupsms.R;
import com.chiya.groupsms.adapters.GroupsAdapter;
import com.chiya.groupsms.models.Group;
import com.chiya.groupsms.receivers.SmsReceiver;
import com.chiya.groupsms.utils.DataManager;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.List;

public class MainActivity extends AppCompatActivity implements GroupsAdapter.OnGroupClickListener {

    private static final int PERMISSIONS_REQUEST = 100;
    private RecyclerView rvGroups;
    private GroupsAdapter adapter;
    private TextView tvEmpty;
    private List<Group> groups;

    private BroadcastReceiver smsUpdateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refreshGroups();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Apply dark mode
        if (DataManager.isDarkMode(this)) {
            setTheme(R.style.AppThemeDark);
        }

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        rvGroups = findViewById(R.id.rvGroups);
        tvEmpty = findViewById(R.id.tvEmpty);
        FloatingActionButton fab = findViewById(R.id.fab);

        groups = DataManager.getGroups(this);
        adapter = new GroupsAdapter(this, groups, this);
        rvGroups.setLayoutManager(new LinearLayoutManager(this));
        rvGroups.setAdapter(adapter);

        fab.setOnClickListener(v -> {
            if (groups.size() >= DataManager.GROUP_SYMBOLS.length) {
                Toast.makeText(this, "מקסימום 4 קבוצות", Toast.LENGTH_SHORT).show();
                return;
            }
            startActivity(new Intent(this, CreateGroupActivity.class));
        });

        requestPermissions();
        updateEmptyState();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshGroups();
        registerReceiver(smsUpdateReceiver, new IntentFilter(SmsReceiver.ACTION_SMS_RECEIVED));
    }

    @Override
    protected void onPause() {
        super.onPause();
        try { unregisterReceiver(smsUpdateReceiver); } catch (Exception ignored) {}
    }

    private void refreshGroups() {
        groups = DataManager.getGroups(this);
        adapter.updateGroups(groups);
        updateEmptyState();
    }

    private void updateEmptyState() {
        if (groups.isEmpty()) {
            tvEmpty.setVisibility(View.VISIBLE);
            rvGroups.setVisibility(View.GONE);
        } else {
            tvEmpty.setVisibility(View.GONE);
            rvGroups.setVisibility(View.VISIBLE);
        }
    }

    @Override
    public void onGroupClick(Group group) {
        Intent intent = new Intent(this, GroupChatActivity.class);
        intent.putExtra("groupId", group.getId());
        startActivity(intent);
    }

    @Override
    public void onGroupLongClick(Group group) {
        new AlertDialog.Builder(this)
                .setTitle(group.getName())
                .setItems(new String[]{"מחק קבוצה"}, (dialog, which) -> {
                    DataManager.deleteGroup(this, group.getId());
                    refreshGroups();
                    Toast.makeText(this, "קבוצה נמחקה", Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_menu, menu);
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

    // Keyboard navigation support
    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN || keyCode == KeyEvent.KEYCODE_DPAD_UP) {
            rvGroups.requestFocus();
        }
        return super.onKeyDown(keyCode, event);
    }

    private void requestPermissions() {
        String[] permissions = {
                Manifest.permission.SEND_SMS,
                Manifest.permission.RECEIVE_SMS,
                Manifest.permission.READ_SMS,
                Manifest.permission.READ_CONTACTS,
                Manifest.permission.READ_EXTERNAL_STORAGE
        };

        boolean allGranted = true;
        for (String perm : permissions) {
            if (ContextCompat.checkSelfPermission(this, perm) != PackageManager.PERMISSION_GRANTED) {
                allGranted = false;
                break;
            }
        }

        if (!allGranted) {
            ActivityCompat.requestPermissions(this, permissions, PERMISSIONS_REQUEST);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSIONS_REQUEST) {
            for (int result : grantResults) {
                if (result != PackageManager.PERMISSION_GRANTED) {
                    Toast.makeText(this, "נדרשות הרשאות לפעולה תקינה", Toast.LENGTH_LONG).show();
                    break;
                }
            }
        }
    }
}
