package com.keyplayer.app.ui;

import android.app.Activity;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.DocumentsContract;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.keyplayer.app.data.Library;
import com.keyplayer.app.data.Prefs;
import com.keyplayer.app.data.Song;
import com.keyplayer.app.service.PlaybackEngine;
import com.keyplayer.app.ui.widget.ProgressBarView;
import com.keyplayer.app.util.Dp;
import com.keyplayer.app.util.Fmt;

import java.io.File;
import java.util.ArrayList;

/**
 * ניגון מהיר של קובץ שנפתח מבחוץ (סייר קבצים: "פתח באמצעות" > KeyPlayer). חלון קטן מעל האפליקציה הקודמת,
 * בלי לפתוח את הנגן הראשי: שם הקובץ, זמן, סרגל התקדמות, נגן/עצור, והמקור (הכתובת).
 *
 * מקשים: ← אחורה / → קדימה (בכמה שניות לפי הגדרות > מתקדם), ↑ הגברת עוצמה / ↓ הנמכת עוצמה (גם בהחזקה),
 * OK או 5 = נגן/עצור, 7/9 = אחורה/קדימה, 2/8 = עוצמה, # = פתח באפליקציה הראשית (השיר מושמע שם), Back = סגירה.
 * נגן נפרד מהמנוע הראשי: בפתיחה ההשמעה הראשית מושהית. סגירת החלון עוצרת את הניגון.
 */
public class QuickPlayActivity extends Activity implements AudioManager.OnAudioFocusChangeListener {
    private final Handler main = new Handler(Looper.getMainLooper());
    private AudioManager am;
    private MediaPlayer mp;
    private boolean ready, playing, transientPaused, completed;
    private Uri uri;
    private String path;

    private TextView titleView, timeView, volView, srcView;
    private ProgressBarView bar;
    private PlayIcon icon;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            refreshTime(-1);
            main.postDelayed(this, 250);
        }
    };

    /** אייקון נגן/עצור מצויר בקוד (אין vector ב-API 19). */
    private static final class PlayIcon extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path tri = new Path();
        private boolean on;

        PlayIcon(Context c) {
            super(c);
            p.setColor(Theme.accent);
            p.setStyle(Paint.Style.FILL);
        }

        void setPlaying(boolean v) {
            on = v;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas cv) {
            float w = getWidth(), h = getHeight();
            float s = Math.min(w, h) * 0.6f;
            float l = (w - s) / 2f, t = (h - s) / 2f;
            if (on) {
                cv.drawRect(l, t, l + s * 0.38f, t + s, p);
                cv.drawRect(l + s * 0.62f, t, l + s, t + s, p);
            } else {
                tri.reset();
                tri.moveTo(l, t);
                tri.lineTo(l + s, t + s / 2f);
                tri.lineTo(l, t + s);
                tri.close();
                cv.drawPath(tri, p);
            }
        }
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Dp.init(this);
        Theme.load(this);
        am = (AudioManager) getSystemService(AUDIO_SERVICE);
        buildUi();
        handle(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handle(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        main.removeCallbacks(tick);
        main.post(tick);
        refreshVolume();
    }

    @Override
    protected void onPause() {
        main.removeCallbacks(tick);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        main.removeCallbacks(tick);
        releasePlayer();
        super.onDestroy();
    }

    // ---------------------------------------------------------------- בניית המסך

    private TextView text(String s, float sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setGravity(Gravity.START);
        return t;
    }

    private void buildUi() {
        int pad = Dp.px(16);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        card.setBackground(Theme.round(Theme.surface, 16));
        card.setPadding(pad, pad, pad, pad);

        TextView head = text("KeyPlayer", 16, Theme.accent);
        head.setTypeface(null, Typeface.BOLD);
        card.addView(head);

        titleView = text("", 17, Theme.text);
        titleView.setMaxLines(2);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        titleView.setPadding(0, Dp.px(10), 0, 0);
        card.addView(titleView);

        timeView = text("0:00/0:00", 13, Theme.dim);
        timeView.setPadding(0, Dp.px(4), 0, Dp.px(6));
        card.addView(timeView);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        icon = new PlayIcon(this);
        row.addView(icon, new LinearLayout.LayoutParams(Dp.px(40), Dp.px(40)));
        bar = new ProgressBarView(this, false, 6);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, Dp.px(24), 1f);
        bp.leftMargin = Dp.px(8);
        bp.rightMargin = Dp.px(8);
        row.addView(bar, bp);
        card.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        volView = text("", 12, Theme.dim);
        volView.setPadding(0, Dp.px(6), 0, 0);
        card.addView(volView);

        srcView = text("", 11, Theme.dim);
        srcView.setMaxLines(2);
        srcView.setEllipsize(TextUtils.TruncateAt.END);
        srcView.setPadding(0, Dp.px(6), 0, Dp.px(10));
        card.addView(srcView);

        TextView open = text("#  פתח באפליקציה הראשית", 14, Theme.accent);
        open.setGravity(Gravity.CENTER);
        open.setPadding(Dp.px(8), Dp.px(10), Dp.px(8), Dp.px(10));
        open.setBackground(Theme.round(Theme.bg, 10));
        open.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openMain(); }
        });
        card.addView(open, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView hint = text("←→ דילוג · ↑↓ עוצמה · OK נגן/עצור · Back סגור", 11, Theme.dim);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, Dp.px(8), 0, 0);
        card.addView(hint);

        FrameLayout frame = new FrameLayout(this);
        frame.setPadding(Dp.px(8), Dp.px(8), Dp.px(8), Dp.px(8));
        frame.addView(card, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(frame);
        getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    // ---------------------------------------------------------------- קובץ ונגן

    private void handle(Intent i) {
        Uri u = i == null ? null : i.getData();
        if (u == null) {
            Toast.makeText(this, "לא התקבל קובץ", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        uri = u;
        path = resolvePath(u);
        titleView.setText(displayName(u));
        srcView.setText(Fmt.ltr(u.toString()));
        bar.setRatio(0f);
        timeView.setText(Fmt.ltr("0:00/0:00"));
        PlaybackEngine.get(getApplicationContext()).pause();   // ההשמעה הראשית מושהית
        startPlayer();
    }

    private void startPlayer() {
        releasePlayer();
        ready = false;
        completed = false;
        playing = false;
        transientPaused = false;
        try {
            final MediaPlayer m = new MediaPlayer();
            mp = m;
            m.setAudioStreamType(AudioManager.STREAM_MUSIC);
            try {
                m.setWakeMode(getApplicationContext(), PowerManager.PARTIAL_WAKE_LOCK);
            } catch (RuntimeException ignored) {
            }
            m.setDataSource(this, uri);
            m.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override public void onPrepared(MediaPlayer p) {
                    if (p != mp) return;
                    ready = true;
                    if (requestFocus()) {
                        try {
                            p.start();
                            playing = true;
                        } catch (IllegalStateException ignored) {
                        }
                    }
                    refreshAll();
                }
            });
            m.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override public void onCompletion(MediaPlayer p) {
                    if (p != mp) return;
                    completed = true;
                    playing = false;
                    refreshAll();
                }
            });
            m.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override public boolean onError(MediaPlayer p, int what, int extra) {
                    if (p != mp) return true;
                    Toast.makeText(QuickPlayActivity.this, "לא ניתן לנגן את הקובץ", Toast.LENGTH_SHORT).show();
                    finish();
                    return true;
                }
            });
            m.prepareAsync();
        } catch (Exception e) {
            Toast.makeText(this, "לא ניתן לנגן את הקובץ", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    private void releasePlayer() {
        MediaPlayer m = mp;
        mp = null;
        ready = false;
        playing = false;
        if (m != null) {
            try {
                m.setOnPreparedListener(null);
                m.setOnCompletionListener(null);
                m.setOnErrorListener(null);
            } catch (RuntimeException ignored) {
            }
            try {
                m.release();
            } catch (RuntimeException ignored) {
            }
        }
        if (am != null) am.abandonAudioFocus(this);
    }

    private boolean requestFocus() {
        return am.requestAudioFocus(this, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
                == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
    }

    @Override
    public void onAudioFocusChange(int change) {
        MediaPlayer m = mp;
        if (m == null || !ready) return;
        try {
            switch (change) {
                case AudioManager.AUDIOFOCUS_LOSS:
                    if (playing) {
                        m.pause();
                        playing = false;
                    }
                    break;
                case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT:
                    if (playing) {
                        m.pause();
                        playing = false;
                        transientPaused = true;
                    }
                    break;
                case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK:
                    m.setVolume(0.3f, 0.3f);
                    break;
                case AudioManager.AUDIOFOCUS_GAIN:
                    m.setVolume(1f, 1f);
                    if (transientPaused) {
                        transientPaused = false;
                        m.start();
                        playing = true;
                    }
                    break;
                default:
                    break;
            }
        } catch (IllegalStateException ignored) {
        }
        refreshAll();
    }

    // ---------------------------------------------------------------- פעולות

    private void toggle() {
        MediaPlayer m = mp;
        if (m == null || !ready) return;
        try {
            if (playing) {
                m.pause();
                playing = false;
                transientPaused = false;
            } else {
                if (completed) {
                    m.seekTo(0);
                    completed = false;
                }
                if (!requestFocus()) {
                    Toast.makeText(this, "לא התקבל מיקוד שמע (שיחה פעילה?)", Toast.LENGTH_SHORT).show();
                    return;
                }
                m.start();
                playing = true;
            }
        } catch (IllegalStateException ignored) {
        }
        refreshAll();
    }

    /** dir: -1 אחורה, +1 קדימה. הצעד לפי הגדרות > מתקדם (ברירת מחדל 10 שניות). */
    private void seekBy(int dir) {
        MediaPlayer m = mp;
        if (m == null || !ready) return;
        try {
            int step = Math.max(1, Prefs.seekStepSec(this)) * 1000;
            int dur = m.getDuration();
            int pos = m.getCurrentPosition() + dir * step;
            pos = Math.max(0, Math.min(pos, Math.max(0, dur - 1)));
            m.seekTo(pos);
            completed = false;
            refreshTime(pos);
        } catch (IllegalStateException ignored) {
        }
    }

    private void adjustVolume(boolean up) {
        am.adjustStreamVolume(AudioManager.STREAM_MUSIC,
                up ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER, 0);
        refreshVolume();
    }

    /** # : השיר מושמע באפליקציה הראשית (אם הוא בספרייה) והאפליקציה נפתחת. */
    private void openMain() {
        final String p = path;
        releasePlayer();
        final Intent open = new Intent(this, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        if (p == null) {
            Toast.makeText(this, "השיר לא נמצא בספרייה", Toast.LENGTH_SHORT).show();
            startActivity(open);
            finish();
            return;
        }
        Library.get(this).loadSongByPath(p, new Library.Callback<Song>() {
            @Override public void done(Song s) {
                if (s != null) {
                    ArrayList<Song> one = new ArrayList<Song>();
                    one.add(s);
                    PlaybackEngine.get(getApplicationContext()).playSongs(one, 0);
                } else {
                    Toast.makeText(QuickPlayActivity.this, "השיר עוד לא בספרייה (סרוק ספרייה)", Toast.LENGTH_SHORT).show();
                }
                startActivity(open);
                finish();
            }
        });
    }

    // ---------------------------------------------------------------- תצוגה

    private void refreshAll() {
        icon.setPlaying(playing);
        refreshTime(-1);
        refreshVolume();
    }

    private void refreshTime(int overridePos) {
        MediaPlayer m = mp;
        if (m == null || !ready) return;
        try {
            int dur = m.getDuration();
            int pos = overridePos >= 0 ? overridePos : (completed ? dur : m.getCurrentPosition());
            timeView.setText(Fmt.ltr(Fmt.duration(pos) + "/" + Fmt.duration(dur)));
            bar.setRatio(dur > 0 ? pos / (float) dur : 0f);
        } catch (IllegalStateException ignored) {
        }
    }

    private void refreshVolume() {
        if (am == null || volView == null) return;
        int v = am.getStreamVolume(AudioManager.STREAM_MUSIC);
        int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        volView.setText("עוצמה " + v + "/" + max);
    }

    // ---------------------------------------------------------------- מקשים

    @Override
    public boolean onKeyDown(int code, KeyEvent e) {
        boolean first = e.getRepeatCount() == 0;
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_7:
                seekBy(-1);
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_9:
                seekBy(1);
                return true;
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_2:
                adjustVolume(true);
                return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
            case KeyEvent.KEYCODE_8:
                adjustVolume(false);
                return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_5:
                if (first) toggle();
                return true;
            case KeyEvent.KEYCODE_POUND:
                if (first) openMain();
                return true;
            default:
                return super.onKeyDown(code, e);
        }
    }

    // ---------------------------------------------------------------- זיהוי הקובץ

    /** נתיב הקובץ (כדי למצוא אותו בספרייה). null אם לא ניתן לדעת. */
    private String resolvePath(Uri u) {
        if ("file".equals(u.getScheme())) return u.getPath();
        if (!"content".equals(u.getScheme())) return null;
        String auth = u.getAuthority();
        try {
            if ("com.android.externalstorage.documents".equals(auth)) {
                String id = DocumentsContract.getDocumentId(u);   // "primary:Music/a.mp3" או "XXXX-XXXX:Music/a.mp3"
                int c = id.indexOf(':');
                if (c > 0) {
                    String vol = id.substring(0, c);
                    String rel = id.substring(c + 1);
                    File base = vol.equalsIgnoreCase("primary")
                            ? Environment.getExternalStorageDirectory() : new File("/storage/" + vol);
                    return new File(base, rel).getAbsolutePath();
                }
                return null;
            }
            if ("com.android.providers.media.documents".equals(auth)) {
                String id = DocumentsContract.getDocumentId(u);   // "audio:3127"
                int c = id.indexOf(':');
                if (c > 0) {
                    u = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                            Long.parseLong(id.substring(c + 1)));
                }
            }
        } catch (RuntimeException ignored) {
            return null;
        }
        Cursor c = null;
        try {
            c = getContentResolver().query(u, new String[]{MediaStore.MediaColumns.DATA}, null, null, null);
            if (c != null && c.moveToFirst()) {
                String p = c.getString(0);
                if (p != null && p.length() > 0) return p;
            }
        } catch (RuntimeException ignored) {
        } finally {
            if (c != null) c.close();
        }
        return null;
    }

    private String displayName(Uri u) {
        String name = null;
        if ("content".equals(u.getScheme())) {
            Cursor c = null;
            try {
                c = getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null);
                if (c != null && c.moveToFirst()) name = c.getString(0);
            } catch (RuntimeException ignored) {
            } finally {
                if (c != null) c.close();
            }
        }
        if (name == null || name.length() == 0) {
            String seg = path != null ? new File(path).getName() : u.getLastPathSegment();
            name = seg == null ? "" : seg;
        }
        return name;
    }
}