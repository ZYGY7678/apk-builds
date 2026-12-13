package com.tiles.rhythm;

import android.app.Activity;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;

public class GameActivity extends Activity {
    private GameView view;
    private PianoSynth synth;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN
                | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        Song song;
        try {
            String path = getIntent().getStringExtra("path");
            if (path != null) {
                File f = new File(path);
                String name = f.getName();
                int dot = name.lastIndexOf('.');
                if (dot > 0) name = name.substring(0, dot);
                song = MidiSongBuilder.build(readAll(f), name);
                song.id = "f" + path.hashCode();
            } else {
                song = SongLibrary.build(getIntent().getIntExtra("builtin", 0));
            }
        } catch (Exception e) {
            Toast.makeText(this, "לא ניתן לטעון את השיר", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        synth = new PianoSynth();
        view = new GameView(this, song, synth);
        setContentView(view);
    }

    private static byte[] readAll(File f) throws Exception {
        InputStream in = new FileInputStream(f);
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        } finally {
            in.close();
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (view == null || !view.onBack()) finish();
            return true;
        }
        if (view != null && view.handleKey(keyCode, event, true)) return true;
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) return true;
        if (view != null && view.handleKey(keyCode, event, false)) return true;
        return super.onKeyUp(keyCode, event);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (view != null) view.pause();
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(0, R.anim.fade_out);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (synth != null) synth.release();
    }
}