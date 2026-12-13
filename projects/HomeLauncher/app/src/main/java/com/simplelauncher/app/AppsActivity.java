package com.simplelauncher.app;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class AppsActivity extends Activity {

    private List<ApplicationInfo> apps = new ArrayList<>();
    private PackageManager pm;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_apps);

        pm = getPackageManager();
        List<ApplicationInfo> all = pm.getInstalledApplications(PackageManager.GET_META_DATA);
        for (ApplicationInfo info : all) {
            if (pm.getLaunchIntentForPackage(info.packageName) != null) {
                apps.add(info);
            }
        }
        Collections.sort(apps, new Comparator<ApplicationInfo>() {
            @Override public int compare(ApplicationInfo a, ApplicationInfo b) {
                return a.loadLabel(pm).toString().compareToIgnoreCase(b.loadLabel(pm).toString());
            }
        });

        ListView listView = (ListView) findViewById(R.id.apps_list);
        listView.setAdapter(new AppAdapter());
        listView.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(android.widget.AdapterView<?> parent, View view, int position, long id) {
                ApplicationInfo info = apps.get(position);
                Intent launch = pm.getLaunchIntentForPackage(info.packageName);
                if (launch != null) {
                    startActivity(launch);
                }
            }
        });
    }

    private class AppAdapter extends ArrayAdapter<ApplicationInfo> {
        AppAdapter() {
            super(AppsActivity.this, R.layout.app_list_item, apps);
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View row = convertView;
            if (row == null) {
                row = LayoutInflater.from(getContext()).inflate(R.layout.app_list_item, parent, false);
            }
            TextView tv = (TextView) row.findViewById(R.id.app_name);
            tv.setText(apps.get(position).loadLabel(pm));
            return row;
        }
    }
}
