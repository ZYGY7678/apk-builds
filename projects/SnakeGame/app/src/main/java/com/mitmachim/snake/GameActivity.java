package com.mitmachim.snake;

import android.app.Activity;
import android.media.AudioManager;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.WindowManager;

public class GameActivity extends Activity {

    private SnakeView view;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        boolean cont = getIntent().getBooleanExtra("continue", false);
        view = new SnakeView(this, cont);
        setContentView(view);
        view.requestFocus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        view.onActivityResume();
    }

    @Override
    protected void onPause() {
        view.onActivityPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        view.release();
        super.onDestroy();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (view.handleKey(keyCode, event)) return true;
        return super.onKeyDown(keyCode, event);
    }
}