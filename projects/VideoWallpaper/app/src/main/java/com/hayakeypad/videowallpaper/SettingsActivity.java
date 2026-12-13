package com.hayakeypad.videowallpaper;

import android.app.Activity;
import android.app.WallpaperManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

public class SettingsActivity extends Activity {

    public static final String PREFS_NAME = "video_wallpaper_prefs";
    public static final String KEY_VIDEO_PATH = "video_path";

    private static final int REQ_PICK_VIDEO = 100;

    private EditText etPath;
    private TextView tvStatus;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        etPath = (EditText) findViewById(R.id.etPath);
        tvStatus = (TextView) findViewById(R.id.tvStatus);
        Button btnChoose = (Button) findViewById(R.id.btnChoose);
        Button btnSave = (Button) findViewById(R.id.btnSave);
        Button btnApply = (Button) findViewById(R.id.btnApply);

        // Load saved path, if any
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        String savedPath = prefs.getString(KEY_VIDEO_PATH, "");
        if (!savedPath.isEmpty()) {
            etPath.setText(savedPath);
            tvStatus.setText(savedPath);
        }

        btnChoose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                intent.setType("*/*");
                intent.putExtra(Intent.EXTRA_MIME_TYPES,
                        new String[]{"video/*", "image/gif"});
                try {
                    startActivityForResult(intent, REQ_PICK_VIDEO);
                } catch (Exception e) {
                    Toast.makeText(SettingsActivity.this,
                            "לא נמצא אפליקציית קבצים - הזן נתיב ידנית",
                            Toast.LENGTH_LONG).show();
                }
            }
        });

        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String path = etPath.getText().toString().trim();
                if (path.isEmpty()) {
                    Toast.makeText(SettingsActivity.this, R.string.no_file_chosen, Toast.LENGTH_SHORT).show();
                    return;
                }
                SharedPreferences.Editor editor =
                        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit();
                editor.putString(KEY_VIDEO_PATH, path);
                editor.commit();
                tvStatus.setText(path);
                Toast.makeText(SettingsActivity.this, R.string.saved_msg, Toast.LENGTH_SHORT).show();
            }
        });

        btnApply.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                applyLiveWallpaper();
            }
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_VIDEO && resultCode == RESULT_OK && data != null) {
            Uri uri = data.getData();
            String path = getRealPathFromUri(uri);
            if (path != null) {
                etPath.setText(path);
            } else if (uri != null) {
                // Fallback: store the content:// uri string itself
                etPath.setText(uri.toString());
            }
        }
    }

    /**
     * Tries several ways to open/apply the live wallpaper, since some
     * keypad / custom-ROM devices don't ship the standard wallpaper
     * chooser that ACTION_CHANGE_LIVE_WALLPAPER expects.
     */
    private void applyLiveWallpaper() {
        ComponentName cn = new ComponentName(SettingsActivity.this, VideoWallpaperService.class);

        // 1) Standard system live-wallpaper chooser.
        Intent chooser = new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER);
        chooser.putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, cn);
        if (chooser.resolveActivity(getPackageManager()) != null) {
            try {
                startActivity(chooser);
                return;
            } catch (Exception e) {
                // fall through to next attempt
            }
        }

        // 2) Some OEM ROMs only expose the generic "set wallpaper" picker,
        // which still lists installed live wallpapers.
        Intent generic = new Intent(Intent.ACTION_SET_WALLPAPER);
        if (generic.resolveActivity(getPackageManager()) != null) {
            try {
                startActivity(generic);
                Toast.makeText(SettingsActivity.this,
                        "בחר '" + getString(R.string.app_name) + "' מהרשימה",
                        Toast.LENGTH_LONG).show();
                return;
            } catch (Exception e) {
                // fall through to next attempt
            }
        }

        // 3) Direct low-level set. Only succeeds on system/privileged
        // installs where SET_WALLPAPER_COMPONENT is granted; harmless
        // no-op failure on a normal user install.
        if (trySetWallpaperComponentDirect(cn)) {
            Toast.makeText(SettingsActivity.this, R.string.saved_msg, Toast.LENGTH_SHORT).show();
            return;
        }

        // 4) Nothing worked automatically — guide the user to the manual path
        // instead of a dead-end error.
        Toast.makeText(SettingsActivity.this,
                "המכשיר לא תומך בפתיחת בורר הרקעים אוטומטית.\n" +
                        "עבור להגדרות > רקע > רקעים חיים ובחר את " + getString(R.string.app_name),
                Toast.LENGTH_LONG).show();
    }

    private boolean trySetWallpaperComponentDirect(ComponentName cn) {
        try {
            WallpaperManager wm = WallpaperManager.getInstance(this);
            java.lang.reflect.Method m =
                    WallpaperManager.class.getMethod("setWallpaperComponent", ComponentName.class);
            m.invoke(wm, cn);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Best-effort resolution of a content:// Uri to a real filesystem path.
     * Works for the common MediaStore-backed file pickers found on these devices.
     */
    private String getRealPathFromUri(Uri uri) {
        if (uri == null) return null;
        if ("file".equals(uri.getScheme())) {
            return uri.getPath();
        }
        String[] projection = {MediaStore.Video.Media.DATA};
        Cursor cursor = null;
        try {
            cursor = getContentResolver().query(uri, projection, null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                int idx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATA);
                return cursor.getString(idx);
            }
        } catch (Exception e) {
            // ignore, fall through to null
        } finally {
            if (cursor != null) cursor.close();
        }
        return null;
    }
}
