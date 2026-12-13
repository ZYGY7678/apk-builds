package com.example.applocker;

import android.app.Activity;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class AppListActivity extends Activity {

    private LinearLayout container;
    private List<CheckBox> checkBoxes = new ArrayList<>();
    private List<String> packageNames = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(24, 24, 24, 24);

        TextView title = new TextView(this);
        title.setText("בחר אפליקציות לחסימה");
        title.setTextSize(18);
        root.addView(title);

        ScrollView scrollView = new ScrollView(this);
        container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        scrollView.addView(container);

        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(scrollView, scrollParams);

        Button saveBtn = new Button(this);
        saveBtn.setText("שמור");
        saveBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveSelection();
            }
        });
        root.addView(saveBtn);

        setContentView(root);
        populateApps();
    }

    private void populateApps() {
        PackageManager pm = getPackageManager();
        List<ApplicationInfo> apps = pm.getInstalledApplications(PackageManager.GET_META_DATA);
        Set<String> currentlyBlocked = PrefsHelper.getBlockedApps(this);

        for (ApplicationInfo appInfo : apps) {
            // Skip system apps and our own app to keep the list manageable
            boolean isSystemApp = (appInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            if (isSystemApp) continue;
            if (appInfo.packageName.equals(getPackageName())) continue;

            String label = pm.getApplicationLabel(appInfo).toString();

            CheckBox cb = new CheckBox(this);
            cb.setText(label + "\n" + appInfo.packageName);
            cb.setChecked(currentlyBlocked.contains(appInfo.packageName));

            checkBoxes.add(cb);
            packageNames.add(appInfo.packageName);
            container.addView(cb);
        }
    }

    private void saveSelection() {
        Set<String> selected = new HashSet<>();
        for (int i = 0; i < checkBoxes.size(); i++) {
            if (checkBoxes.get(i).isChecked()) {
                selected.add(packageNames.get(i));
            }
        }
        PrefsHelper.saveBlockedApps(this, selected);
        Toast.makeText(this, "רשימת החסימה נשמרה (" + selected.size() + " אפליקציות)", Toast.LENGTH_SHORT).show();
        finish();
    }
}
