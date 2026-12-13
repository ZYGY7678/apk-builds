package com.example.applocker;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.List;
import java.util.Set;

public class AppListAdapter extends ArrayAdapter<ApplicationInfo> {

    private PackageManager pm;
    private Set<String> blockedApps;
    private Context context;

    public AppListAdapter(Context context, List<ApplicationInfo> apps, Set<String> blockedApps) {
        super(context, 0, apps);
        this.context = context;
        this.pm = context.getPackageManager();
        this.blockedApps = blockedApps;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        if (convertView == null) {
            convertView = LayoutInflater.from(getContext()).inflate(R.layout.app_list_item, parent, false);
        }

        final ApplicationInfo appInfo = getItem(position);

        ImageView icon = (ImageView) convertView.findViewById(R.id.appIcon);
        TextView name = (TextView) convertView.findViewById(R.id.appName);
        CheckBox checkBox = (CheckBox) convertView.findViewById(R.id.appCheckBox);

        icon.setImageDrawable(appInfo.loadIcon(pm));
        name.setText(appInfo.loadLabel(pm));

        checkBox.setOnCheckedChangeListener(null);
        checkBox.setChecked(blockedApps.contains(appInfo.packageName));

        checkBox.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                blockedApps.add(appInfo.packageName);
                AppPrefs.addBlockedApp(context, appInfo.packageName);
            } else {
                blockedApps.remove(appInfo.packageName);
                AppPrefs.removeBlockedApp(context, appInfo.packageName);
            }
        });

        return convertView;
    }
}
