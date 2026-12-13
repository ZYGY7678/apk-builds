package com.example.mitmachim.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.KeyEvent;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.example.mitmachim.R;
import com.example.mitmachim.ui.home.HomeFragment;
import com.example.mitmachim.ui.login.LoginActivity;
import com.example.mitmachim.ui.recent.TopicListFragment;
import com.google.android.material.bottomnavigation.BottomNavigationView;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        BottomNavigationView bottomNav = findViewById(R.id.bottomNav);
        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_home) {
                showFragment(new HomeFragment());
                return true;
            } else if (id == R.id.nav_recent) {
                showFragment(TopicListFragment.newInstance(TopicListFragment.MODE_RECENT));
                return true;
            } else if (id == R.id.nav_popular) {
                showFragment(TopicListFragment.newInstance(TopicListFragment.MODE_POPULAR));
                return true;
            } else if (id == R.id.nav_login) {
                startActivity(new Intent(this, LoginActivity.class));
                return true;
            }
            return false;
        });

        if (savedInstanceState == null) {
            showFragment(new HomeFragment());
        }
    }

    private void showFragment(Fragment fragment) {
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer, fragment)
                .commit();
    }

    /**
     * Keypad phones often have physical number keys even when the app
     * itself uses D-Pad navigation for everything else. Let 1/2/3/4 jump
     * straight to a tab, the way many featurephone menus behave.
     */
    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        BottomNavigationView bottomNav = findViewById(R.id.bottomNav);
        switch (keyCode) {
            case KeyEvent.KEYCODE_1:
                bottomNav.setSelectedItemId(R.id.nav_home);
                return true;
            case KeyEvent.KEYCODE_2:
                bottomNav.setSelectedItemId(R.id.nav_recent);
                return true;
            case KeyEvent.KEYCODE_3:
                bottomNav.setSelectedItemId(R.id.nav_popular);
                return true;
            case KeyEvent.KEYCODE_4:
                bottomNav.setSelectedItemId(R.id.nav_login);
                return true;
            default:
                return super.onKeyDown(keyCode, event);
        }
    }
}
