package com.aiask;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.media.projection.MediaProjectionManager;
import android.os.Bundle;

/** מבקש מהמשתמש הרשאת צילום מסך (אנדרואיד 5-10) ואז חוזר מיד */
public class ProjectionActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        MediaProjectionManager m = (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);
        startActivityForResult(m.createScreenCaptureIntent(), 1);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        boolean ok = false;
        if (res == RESULT_OK && data != null) {
            MediaProjectionManager m = (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);
            Shot.mp = m.getMediaProjection(res, data);
            ok = Shot.mp != null;
        }
        PageService s = PageService.instance;
        if (s != null) s.onProjection(ok);
        finish();
    }
}