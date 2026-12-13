package com.simplelauncher.app;

import android.app.Activity;
import android.content.pm.PackageInfo;
import android.os.Bundle;
import android.widget.TextView;

/**
 * Purely local "About" screen. It reads only this app's own PackageInfo
 * (name/version) from the device — nothing is sent to the system settings
 * app and nothing leaves the device.
 */
public class AboutActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_about);

        TextView tvName = (TextView) findViewById(R.id.tv_app_name);
        TextView tvVersion = (TextView) findViewById(R.id.tv_version);

        tvName.setText(getString(R.string.app_name));

        String versionText;
        try {
            PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
            versionText = "Version " + info.versionName;
        } catch (Exception e) {
            versionText = "Version 1.0";
        }
        tvVersion.setText(versionText);
    }
}
