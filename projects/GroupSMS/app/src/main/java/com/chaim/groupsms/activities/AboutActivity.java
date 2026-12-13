package com.chaim.groupsms.activities;

import android.os.Bundle;
import android.support.v7.app.AppCompatActivity;
import android.widget.TextView;

import com.chaim.groupsms.R;
import com.chaim.groupsms.utils.DataManager;

public class AboutActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applyTheme();
        setContentView(R.layout.activity_about);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(R.string.about);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    private void applyTheme() {
        DataManager dm = DataManager.getInstance(this);
        if (dm.isDarkMode()) setTheme(R.style.AppThemeDark);
        else setTheme(R.style.AppTheme);
    }
}
