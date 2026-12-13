package com.aiask;

import android.accessibilityservice.AccessibilityService;
import android.graphics.Bitmap;
import android.hardware.HardwareBuffer;
import android.view.Display;

/** צילום מסך דרך שירות הנגישות (אנדרואיד 11+) */
public class Shot30 {
    public static void take(AccessibilityService s, final Shot.Cb cb) {
        s.takeScreenshot(Display.DEFAULT_DISPLAY, s.getMainExecutor(),
                new AccessibilityService.TakeScreenshotCallback() {
                    @Override public void onSuccess(AccessibilityService.ScreenshotResult r) {
                        try {
                            HardwareBuffer hb = r.getHardwareBuffer();
                            Bitmap hw = Bitmap.wrapHardwareBuffer(hb, r.getColorSpace());
                            Bitmap b = hw.copy(Bitmap.Config.ARGB_8888, false);
                            hb.close();
                            cb.done(b, null);
                        } catch (Exception e) {
                            cb.done(null, "שגיאה בצילום המסך");
                        }
                    }
                    @Override public void onFailure(int code) {
                        cb.done(null, code == 3 ? "המתן שנייה ונסה שוב" : "צילום המסך נכשל (" + code + ")");
                    }
                });
    }
}