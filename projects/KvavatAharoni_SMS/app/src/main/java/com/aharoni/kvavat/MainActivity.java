package com.aharoni.kvavat;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.support.v4.app.ActivityCompat;
import android.support.v4.content.ContextCompat;
import android.support.v7.app.AppCompatActivity;
import android.support.v7.widget.LinearLayoutManager;
import android.support.v7.widget.RecyclerView;
import android.support.v7.widget.Toolbar;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.TextView;

import com.aharoni.kvavat.adapter.GroupListAdapter;
import com.aharoni.kvavat.db.DatabaseHelper;
import com.aharoni.kvavat.model.Group;
import com.aharoni.kvavat.receiver.SmsReceiver;
import com.aharoni.kvavat.util.AppPreferences;

import java.util.List;

public class MainActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private GroupListAdapter adapter;
    private TextView tvEmpty;
    private List<Group> groups;
    private int selectedIndex = 0;

    private BroadcastReceiver messageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            loadGroups();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        AppPreferences prefs = AppPreferences.getInstance(this);
        if (prefs.isDarkMode()) {
            setTheme(R.style.AppThemeDark);
        } else {
            setTheme(R.style.AppTheme);
        }

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        recyclerView = findViewById(R.id.recyclerGroups);
        tvEmpty = findViewById(R.id.tvEmpty);

        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        requestPermissions();
        loadGroups();

        // FAB for creating group
        findViewById(R.id.fabNewGroup).setOnClickListener(v ->
                startActivity(new Intent(this, CreateGroupActivity.class)));
    }

    private void loadGroups() {
        groups = DatabaseHelper.getInstance(this).getAllGroups();
        if (groups.isEmpty()) {
            tvEmpty.setVisibility(View.VISIBLE);
            recyclerView.setVisibility(View.GONE);
        } else {
            tvEmpty.setVisibility(View.GONE);
            recyclerView.setVisibility(View.VISIBLE);
            adapter = new GroupListAdapter(this, groups, group -> {
                Intent i = new Intent(this, GroupChatActivity.class);
                i.putExtra("group_id", group.getId());
                startActivity(i);
            });
            recyclerView.setAdapter(adapter);
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (groups == null || groups.isEmpty()) return super.onKeyDown(keyCode, event);
        if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
            selectedIndex = Math.min(selectedIndex + 1, groups.size() - 1);
            recyclerView.scrollToPosition(selectedIndex);
            if (adapter != null) adapter.setSelectedIndex(selectedIndex);
            return true;
        } else if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
            selectedIndex = Math.max(selectedIndex - 1, 0);
            recyclerView.scrollToPosition(selectedIndex);
            if (adapter != null) adapter.setSelectedIndex(selectedIndex);
            return true;
        } else if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
            Group g = groups.get(selectedIndex);
            Intent i = new Intent(this, GroupChatActivity.class);
            i.putExtra("group_id", g.getId());
            startActivity(i);
            return true;
        }
        return super.onKeyDown(keyCode, event);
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
    protected void onResume() {
        super.onResume();
        loadGroups();
        registerReceiver(messageReceiver, new IntentFilter(SmsReceiver.ACTION_NEW_MESSAGE));
    }

    @Override
    protected void onPause() {
        super.onPause();
        try { unregisterReceiver(messageReceiver); } catch (Exception ignored) {}
    }

    private void requestPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            String[] perms = {
                    Manifest.permission.SEND_SMS,
                    Manifest.permission.RECEIVE_SMS,
                    Manifest.permission.READ_SMS,
                    Manifest.permission.READ_CONTACTS,
                    Manifest.permission.READ_EXTERNAL_STORAGE
            };
            boolean allGranted = true;
            for (String p : perms) {
                if (ContextCompat.checkSelfPermission(this, p) != PackageManager.PERMISSION_GRANTED) {
                    allGranted = false;
                    break;
                }
            }
            if (!allGranted) ActivityCompat.requestPermissions(this, perms, 1);
        }
    }
}
