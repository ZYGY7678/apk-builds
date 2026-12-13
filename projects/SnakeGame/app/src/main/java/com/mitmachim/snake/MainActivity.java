package com.mitmachim.snake;

import android.app.Activity;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.WindowManager;

public class MainActivity extends Activity {
    GameView gv;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        gv = new GameView(this);
        setContentView(gv);
    }

    // מקשים נקלטים כאן, הכי מוקדם שאפשר, ומועברים ישירות ללוגיקה (בלי תור ובלי דילאי)
    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        if (k == KeyEvent.KEYCODE_BACK) {
            if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0 && gv.back()) return true;
            return super.dispatchKeyEvent(e);
        }
        if (gv.mapped(k)) {
            if (e.getAction() == KeyEvent.ACTION_DOWN) gv.onKey(k, e.getRepeatCount());
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    @Override
    protected void onPause() {
        gv.pauseGame();
        super.onPause();
    }
}