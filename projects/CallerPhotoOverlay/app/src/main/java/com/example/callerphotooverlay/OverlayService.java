package com.example.callerphotooverlay;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.IBinder;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.lang.reflect.Method;
import android.telephony.TelephonyManager;

public class OverlayService extends Service {

    public static final String ACTION_SHOW   = "ACTION_SHOW";
    public static final String ACTION_HIDE   = "ACTION_HIDE";
    public static final String EXTRA_NUMBER  = "EXTRA_NUMBER";

    private WindowManager windowManager;
    private View overlayView;

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) return START_STICKY;
        String action = intent.getAction();
        if (ACTION_SHOW.equals(action)) {
            showOverlay(intent.getStringExtra(EXTRA_NUMBER));
        } else if (ACTION_HIDE.equals(action)) {
            hideOverlay();
        }
        return START_STICKY;
    }

    // -----------------------------------------------------------------------
    // הצגת ה-Overlay
    // -----------------------------------------------------------------------
    private void showOverlay(final String phoneNumber) {
        hideOverlay();

        final ContactHelper.ContactInfo info = ContactHelper.getContactInfo(this, phoneNumber);
        overlayView = buildOverlayView(info);

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_SYSTEM_ALERT,
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                        | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.LEFT;

        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        windowManager.addView(overlayView, params);

        overlayView.setFocusable(true);
        overlayView.setFocusableInTouchMode(true);
        overlayView.requestFocus();

        overlayView.setOnKeyListener(new View.OnKeyListener() {
            @Override
            public boolean onKey(View v, int keyCode, KeyEvent event) {
                if (event.getAction() != KeyEvent.ACTION_DOWN) return false;

                // ענה לשיחה — כפתור CALL / מרכז / ENTER
                if (keyCode == KeyEvent.KEYCODE_CALL
                        || keyCode == KeyEvent.KEYCODE_DPAD_CENTER
                        || keyCode == KeyEvent.KEYCODE_ENTER) {
                    answerCall();
                    return true;
                }

                // דחה שיחה — END / BACK
                if (keyCode == KeyEvent.KEYCODE_ENDCALL
                        || keyCode == KeyEvent.KEYCODE_BACK) {
                    rejectCall();
                    return true;
                }

                // כפתור 5 — מסתיר את ה-Overlay ומעביר את הלחיצה למערכת
                // כאילו ה-Overlay לא היה קיים
                if (keyCode == KeyEvent.KEYCODE_5) {
                    hideOverlay();
                    passKeyToSystem(keyCode, event);
                    return true;
                }

                return false;
            }
        });
    }

    // -----------------------------------------------------------------------
    // העברת לחיצת מקש למערכת (כאילו ה-Overlay לא קיים)
    // -----------------------------------------------------------------------
    private void passKeyToSystem(int keyCode, KeyEvent originalEvent) {
        try {
            // שולח את הלחיצה כ-broadcast לטיפול המערכת
            Intent downIntent = new Intent(Intent.ACTION_MEDIA_BUTTON);
            downIntent.putExtra(Intent.EXTRA_KEY_EVENT,
                    new KeyEvent(KeyEvent.ACTION_DOWN, keyCode));
            sendOrderedBroadcast(downIntent, null);

            Intent upIntent = new Intent(Intent.ACTION_MEDIA_BUTTON);
            upIntent.putExtra(Intent.EXTRA_KEY_EVENT,
                    new KeyEvent(KeyEvent.ACTION_UP, keyCode));
            sendOrderedBroadcast(upIntent, null);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // -----------------------------------------------------------------------
    // בניית ה-View: תמונה מסך מלא + טקסט שקוף מעליה
    // -----------------------------------------------------------------------
    private View buildOverlayView(ContactHelper.ContactInfo info) {
        Context ctx = this;

        FrameLayout root = new FrameLayout(ctx);
        root.setBackgroundColor(Color.BLACK);

        // ---- שכבה 1: תמונת רקע מסך מלא ----
        if (info.photo != null) {
            ImageView imageView = new ImageView(ctx);
            imageView.setImageBitmap(info.photo);
            imageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
            FrameLayout.LayoutParams imgParams = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT);
            imageView.setLayoutParams(imgParams);
            root.addView(imageView);
        }

        // ---- שכבה 2: פס טקסט שקוף בתחתית המסך ----
        LinearLayout textLayout = new LinearLayout(ctx);
        textLayout.setOrientation(LinearLayout.VERTICAL);
        textLayout.setGravity(Gravity.CENTER_HORIZONTAL);
        textLayout.setBackgroundColor(Color.argb(160, 0, 0, 0));
        textLayout.setPadding(24, 48, 24, 48);

        FrameLayout.LayoutParams textParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM);
        textLayout.setLayoutParams(textParams);

        // שם
        TextView nameView = new TextView(ctx);
        nameView.setText(info.name);
        nameView.setTextColor(Color.WHITE);
        nameView.setTextSize(32f);
        nameView.setGravity(Gravity.CENTER);
        textLayout.addView(nameView);

        // מספר
        TextView numberView = new TextView(ctx);
        numberView.setText(info.number);
        numberView.setTextColor(Color.LTGRAY);
        numberView.setTextSize(20f);
        numberView.setGravity(Gravity.CENTER);
        textLayout.addView(numberView);

        // הוראות — עודכן: 5 = סגור overlay
        TextView hintView = new TextView(ctx);
        hintView.setText("חיוג=ענה  |  סיום/חזור=דחה  |  5=ביטול תמונה");
        hintView.setTextColor(Color.GRAY);
        hintView.setTextSize(13f);
        hintView.setGravity(Gravity.CENTER);
        hintView.setPadding(0, 16, 0, 0);
        textLayout.addView(hintView);

        root.addView(textLayout);
        return root;
    }

    // -----------------------------------------------------------------------
    // עניה לשיחה
    // -----------------------------------------------------------------------
    private void answerCall() {
        try {
            TelephonyManager tm = (TelephonyManager) getSystemService(TELEPHONY_SERVICE);
            Class<?> c = Class.forName(tm.getClass().getName());
            Method m   = c.getDeclaredMethod("getITelephony");
            m.setAccessible(true);
            Object iT  = m.invoke(tm);
            Method ans = iT.getClass().getDeclaredMethod("answerRingingCall");
            ans.setAccessible(true);
            ans.invoke(iT);
        } catch (Exception e) {
            e.printStackTrace();
            try {
                Intent i = new Intent(Intent.ACTION_MEDIA_BUTTON);
                i.putExtra(Intent.EXTRA_KEY_EVENT,
                        new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_HEADSETHOOK));
                sendOrderedBroadcast(i, null);
            } catch (Exception ignored) {}
        }
        hideOverlay();
    }

    // -----------------------------------------------------------------------
    // דחיית שיחה
    // -----------------------------------------------------------------------
    private void rejectCall() {
        try {
            TelephonyManager tm = (TelephonyManager) getSystemService(TELEPHONY_SERVICE);
            Class<?> c   = Class.forName(tm.getClass().getName());
            Method m     = c.getDeclaredMethod("getITelephony");
            m.setAccessible(true);
            Object iT    = m.invoke(tm);
            Method end   = iT.getClass().getDeclaredMethod("endCall");
            end.setAccessible(true);
            end.invoke(iT);
        } catch (Exception e) {
            e.printStackTrace();
        }
        hideOverlay();
    }

    // -----------------------------------------------------------------------
    private void hideOverlay() {
        if (overlayView != null && windowManager != null) {
            try { windowManager.removeView(overlayView); } catch (Exception ignored) {}
            overlayView = null;
        }
    }

    @Override
    public void onDestroy() {
        hideOverlay();
        super.onDestroy();
    }
}