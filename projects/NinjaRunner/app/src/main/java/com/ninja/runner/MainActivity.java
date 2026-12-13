package com.ninja.runner;

import android.app.Activity;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.WindowManager;

public class MainActivity extends Activity {
    private GameView game;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        game = new GameView(this);
        setContentView(game);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (game.handleKey(keyCode)) return true;
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onPause() { super.onPause(); game.pauseGame(); }

    @Override
    protected void onResume() { super.onResume(); game.resumeGame(); }
}