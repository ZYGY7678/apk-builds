package com.example.keypadorgan;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.os.Environment;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.widget.Toast;
import com.example.separator.ChannelSeparator;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;

public class MainActivity extends Activity {
    OrganView v;
    final SongPlayer song = new SongPlayer();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        v = new OrganView(this);
        setContentView(v);
        v.onSong = new Runnable() { public void run() { showSongs(); } };
        v.onMode = new Runnable() {
            public void run() {
                song.mode = (song.mode + 2) % 3;          // original -> no vocals -> vocals only
                v.songMode = song.mode;
                v.invalidate();
            }
        };
        song.onChange = new Runnable() {
            public void run() { v.songState = song.state; v.postInvalidate(); }
        };
    }

    @Override protected void onResume() { super.onResume(); v.synth.start(); }

    @Override
    protected void onPause() {
        super.onPause();
        song.stop();
        v.synth.stop();
    }

    void scan(File dir, int depth, ArrayList<File> out) {
        File[] fs = dir.listFiles();
        if (fs == null || depth > 5 || out.size() > 500) return;
        for (File f : fs) {
            String n = f.getName();
            if (n.startsWith(".")) continue;
            if (f.isDirectory()) {
                if (!n.equals("Android")) scan(f, depth + 1, out);
            } else {
                String l = n.toLowerCase();
                if (l.endsWith(".mp3") || l.endsWith(".m4a") || l.endsWith(".aac") || l.endsWith(".ogg")
                        || l.endsWith(".flac") || l.endsWith(".wav")) out.add(f);
            }
        }
    }

    void showSongs() {
        Toast.makeText(this, "סורק שירים...", Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            public void run() {
                final ArrayList<File> list = new ArrayList<File>();
                scan(Environment.getExternalStorageDirectory(), 0, list);
                Collections.sort(list, new Comparator<File>() {
                    public int compare(File a, File b) { return a.getName().compareToIgnoreCase(b.getName()); }
                });
                runOnUiThread(new Runnable() { public void run() { pick(list); } });
            }
        }).start();
    }

    void pick(final ArrayList<File> list) {
        if (list.isEmpty()) {
            Toast.makeText(this, "לא נמצאו שירים בכרטיס", Toast.LENGTH_LONG).show();
            return;
        }
        String[] names = new String[list.size() + 1];
        names[0] = "עצור שיר";
        for (int i = 0; i < list.size(); i++) names[i + 1] = list.get(i).getName();
        new AlertDialog.Builder(this).setTitle("בחר שיר").setItems(names, new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface d, int which) {
                if (which == 0) {
                    song.stop();
                    v.songName = "";
                } else {
                    File f = list.get(which - 1);
                    v.songName = f.getName().replaceAll("\\.[^.]*$", "");
                    song.play(f.getAbsolutePath());
                }
                v.invalidate();
            }
        }).show();
    }

    @Override
    public boolean onKeyDown(int kc, KeyEvent e) { return v.onKey(kc, true) || super.onKeyDown(kc, e); }

    @Override
    public boolean onKeyUp(int kc, KeyEvent e) { return v.onKey(kc, false) || super.onKeyUp(kc, e); }
}