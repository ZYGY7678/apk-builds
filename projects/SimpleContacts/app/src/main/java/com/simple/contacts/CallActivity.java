package com.simple.contacts;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.provider.ContactsContract.Contacts;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.view.animation.AnimationSet;
import android.view.animation.LinearInterpolator;
import android.view.animation.ScaleAnimation;
import android.widget.TextView;
import android.widget.Toast;

/** מסך חיוג: תמונה, שם ומספר עם אנימציה. מחייג אחרי רגע, אפשר לבטל. */
public class CallActivity extends Activity {

    static final String EXTRA_NUMBER = "number";
    private static final int DELAY_MS = 2000;

    private final Handler handler = new Handler();
    private final Runnable dialRunnable = new Runnable() {
        @Override public void run() { dial(); }
    };
    private String number;
    private boolean dialed;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        number = getIntent().getStringExtra(EXTRA_NUMBER);
        if (number == null) {
            finish();
            return;
        }
        setContentView(R.layout.activity_call);

        String name = null;
        String photo = null;
        Uri contactUri = getIntent().getData();
        if (contactUri != null) {
            Cursor c = getContentResolver().query(contactUri,
                    new String[] { Contacts.DISPLAY_NAME, Contacts.PHOTO_URI }, null, null, null);
            try {
                if (c != null && c.moveToFirst()) {
                    name = c.getString(0);
                    photo = c.getString(1);
                }
            } finally {
                if (c != null) c.close();
            }
        }

        ((TextView) findViewById(R.id.name)).setText(name != null ? name : number);
        ((TextView) findViewById(R.id.number)).setText(number);
        Avatar.bind((TextView) findViewById(R.id.avatar), name != null ? name : number, photo, 256);

        findViewById(R.id.ring1).startAnimation(ring(0));
        findViewById(R.id.ring2).startAnimation(ring(650));

        findViewById(R.id.btn_dial).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dial(); }
        });
        findViewById(R.id.btn_cancel).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });

        findViewById(R.id.btn_cancel).requestFocus();
        handler.postDelayed(dialRunnable, DELAY_MS);
    }

    private Animation ring(long offset) {
        ScaleAnimation scale = new ScaleAnimation(1f, 1.55f, 1f, 1.55f,
                Animation.RELATIVE_TO_SELF, 0.5f, Animation.RELATIVE_TO_SELF, 0.5f);
        scale.setDuration(1300);
        scale.setRepeatCount(Animation.INFINITE);
        scale.setStartOffset(offset);
        scale.setInterpolator(new LinearInterpolator());

        AlphaAnimation fade = new AlphaAnimation(0.9f, 0f);
        fade.setDuration(1300);
        fade.setRepeatCount(Animation.INFINITE);
        fade.setStartOffset(offset);
        fade.setInterpolator(new LinearInterpolator());

        AnimationSet set = new AnimationSet(false);
        set.addAnimation(scale);
        set.addAnimation(fade);
        return set;
    }

    private void dial() {
        if (dialed) return;
        dialed = true;
        handler.removeCallbacks(dialRunnable);
        try {
            startActivity(new Intent(Intent.ACTION_CALL, Uri.fromParts("tel", number, null)));
        } catch (Exception e) {
            Toast.makeText(this, R.string.cant_do, Toast.LENGTH_SHORT).show();
        }
        finish();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_CALL) {
            dial();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(dialRunnable);
        if (!dialed && !isFinishing()) finish();
    }
}