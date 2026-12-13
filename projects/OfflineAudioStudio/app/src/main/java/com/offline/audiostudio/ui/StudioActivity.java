package com.offline.audiostudio.ui;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.offline.audiostudio.engine.Exporter;
import com.offline.audiostudio.engine.MixSettings;
import com.offline.audiostudio.engine.Project;
import com.offline.audiostudio.engine.Session;

import java.io.File;
import java.util.Locale;

/** מסך הסטודיו הראשי. */
public final class StudioActivity extends Activity implements Session.Listener {
    private static final int REQ_MERGE = 11, REQ_FOLDER = 12, REQ_MIC = 13;
    private static final String[] TABS = {"🎛 מערבל", "🎼 סולם ומהירות", "✂ עריכה", "🎚 אפקטים", "🔁 חזרות", "💾 ייצוא"};

    private Session session;
    private MixSettings ms;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private WaveformView waveform;
    private TextView titleText, timeText, selText, recLevel, folderText, sepNote;
    private Button playBtn, recBtn, recBtn2, undoBtn, redoBtn, modeBtn, loopBtn;
    private final Button[] tabBtns = new Button[TABS.length];
    private final View[] panels = new View[TABS.length];
    private int currentTab;

    // מערבל
    private final Button[] muteBtns = new Button[4], soloBtns = new Button[4];
    private final Ui.Slider[] gainSliders = new Ui.Slider[4];
    private Button qualityBtn, fastBtn, tailsBtn, odMuteBtn;
    private Ui.Slider masterSlider, odGainSlider;
    private LinearLayout stemBox;
    // סולם
    private Ui.Slider semiSlider, centSlider, tempoSlider;
    // עריכה
    private Ui.Slider fadeInSlider, fadeOutSlider;
    // אפקטים
    private Ui.Slider eqLow, eqMid, eqHigh, revAmt, revRoom, dlTime, dlFb, dlMix;
    private Button revBtn, dlBtn, limBtn;
    // חזרות
    private Button metroBtn, countInBtn;
    private Ui.Slider bpmSlider, metroVol, latencySlider;
    private long lastTap;
    // ייצוא
    private int exportFormat = Exporter.FORMAT_WAV, exportKbps = 192;
    private int exportPart = Session.PART_MUSIC;
    private final Button[] partBtns = new Button[3];
    private Button wavBtn, m4aBtn;
    private final Button[] kbpsBtns = new Button[4];
    private static final int[] KBPS = {128, 192, 256, 320};
    private EditText nameEdit;
    private Button normBtn;
    private boolean normalize = true;
    private File exportDir;

    // משימות
    private FrameLayout overlay;
    private TextView overlayText, overlayPct;
    private ProgressBar overlayBar;
    private boolean wasTaskRunning;
    private Project lastProject;
    private boolean updating;

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            tick();
            handler.postDelayed(this, 50);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        session = Session.get(this);
        ms = session.settings;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (b != null) {
            currentTab = b.getInt("tab", 0);
            exportFormat = b.getInt("fmt", exportFormat);
            exportKbps = b.getInt("kbps", exportKbps);
            exportPart = b.getInt("part", exportPart);
            normalize = b.getBoolean("norm", true);
            String d = b.getString("dir");
            if (d != null) exportDir = new File(d);
        }
        if (exportDir == null) exportDir = session.defaultExportDir();
        buildUi(b);
        lastProject = session.project;
        wasTaskRunning = session.taskRunning;
        refreshAll();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", currentTab);
        out.putInt("fmt", exportFormat);
        out.putInt("kbps", exportKbps);
        out.putInt("part", exportPart);
        out.putBoolean("norm", normalize);
        out.putString("dir", exportDir.getAbsolutePath());
        if (nameEdit != null) out.putString("name", nameEdit.getText().toString());
    }

    @Override
    protected void onResume() {
        super.onResume();
        session.listener = this;
        handler.post(ticker);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(ticker);
        if (session.listener == this) session.listener = null;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (isFinishing()) {
            session.engine.pause();
            if (session.recorder != null) stopRecording();
        }
    }

    @Override
    public void onPlaybackEnded() {
        if (session.recorder != null) stopRecording();
        updatePlayButton();
    }

    // ======================================================================
    // בניית ממשק
    // ======================================================================
    private void buildUi(Bundle saved) {
        boolean land = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(land ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        root.addView(content, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout left = Ui.column(this);
        int pad = Ui.dp(this, 6);
        left.setPadding(pad, pad, pad, pad);
        left.addView(buildTopBar());

        waveform = new WaveformView(this, session);
        waveform.setListener(new WaveformView.Listener() {
            @Override public void onSeek(int frame) { session.engine.seek(frame); waveform.setPlayhead(frame, false); }
            @Override public void onSelectionChanged() { updateSelText(); }
        });
        int screenH = getResources().getConfiguration().screenHeightDp;
        if (land) {
            left.addView(waveform, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        } else {
            int wh = Math.max(90, Math.min(220, (int) (screenH * 0.24f)));
            left.addView(waveform, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, wh)));
        }
        left.addView(buildTimeRow());
        left.addView(buildTransport());

        LinearLayout right = Ui.column(this);
        right.setPadding(pad, land ? pad : 0, pad, pad);
        HorizontalScrollView tabScroll = new HorizontalScrollView(this);
        tabScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout tabs = Ui.row(this);
        for (int i = 0; i < TABS.length; i++) {
            final int idx = i;
            Button t = Ui.button(this, TABS[i]);
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showTab(idx); }
            });
            tabBtns[i] = t;
            tabs.addView(t, Ui.wrapMargins(this, 2));
        }
        tabScroll.addView(tabs);
        right.addView(tabScroll);

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(false);
        FrameLayout panelBox = new FrameLayout(this);
        int pp = Ui.dp(this, 8);
        panelBox.setPadding(pp, pp, pp, pp);
        panelBox.setBackgroundDrawable(Ui.round(Ui.PANEL, Ui.dp(this, 10)));
        panels[0] = buildMixer();
        panels[1] = buildPitch();
        panels[2] = buildEdit();
        panels[3] = buildEffects();
        panels[4] = buildRehearsal();
        panels[5] = buildExport(saved);
        for (View p : panels) panelBox.addView(p);
        sv.addView(panelBox);
        right.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        if (land) {
            content.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.1f));
            content.addView(right, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        } else {
            content.addView(left, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            content.addView(right, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        }

        root.addView(buildOverlay(), new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);
        showTab(currentTab);
    }

    private View buildTopBar() {
        LinearLayout r = Ui.row(this);
        titleText = Ui.text(this, "", Ui.baseText(this) + 1, Ui.TEXT);
        titleText.setTypeface(Typeface.DEFAULT_BOLD);
        titleText.setSingleLine(true);
        titleText.setEllipsize(android.text.TextUtils.TruncateAt.END);
        r.addView(titleText, Ui.weight(1));
        undoBtn = Ui.button(this, "↶");
        undoBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { doUndo(true); }
        });
        redoBtn = Ui.button(this, "↷");
        redoBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { doUndo(false); }
        });
        Button open = Ui.button(this, "📂");
        open.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        r.addView(undoBtn, Ui.wrapMargins(this, 2));
        r.addView(redoBtn, Ui.wrapMargins(this, 2));
        r.addView(open, Ui.wrapMargins(this, 2));
        return r;
    }

    private View buildTimeRow() {
        LinearLayout r = Ui.row(this);
        timeText = Ui.text(this, "0:00.0 / 0:00.0", Ui.baseText(this), Ui.TEXT);
        timeText.setTextDirection(View.TEXT_DIRECTION_LTR);
        timeText.setTypeface(Typeface.MONOSPACE);
        r.addView(timeText, Ui.weight(1));
        Button zin = Ui.button(this, "🔍+");
        zin.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { waveform.zoom(0.5f); }
        });
        Button zout = Ui.button(this, "🔍−");
        zout.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { waveform.zoom(2f); }
        });
        Button fit = Ui.button(this, "⤢");
        fit.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { waveform.zoomToFit(); }
        });
        modeBtn = Ui.button(this, "בחירה");
        modeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                waveform.setSelectMode(!waveform.isSelectMode());
                modeBtn.setText(waveform.isSelectMode() ? "בחירה" : "גלילה");
            }
        });
        r.addView(zin, Ui.wrapMargins(this, 2));
        r.addView(zout, Ui.wrapMargins(this, 2));
        r.addView(fit, Ui.wrapMargins(this, 2));
        r.addView(modeBtn, Ui.wrapMargins(this, 2));
        return r;
    }

    private View buildTransport() {
        Button start = Ui.button(this, "⏮");
        start.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { session.engine.seek(ms.loopOn && ms.loopValid() ? ms.loopA : 0); }
        });
        Button back = Ui.button(this, "⏪ 5");
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { session.engine.seek(session.engine.getPosition() - 5 * 44100); }
        });
        playBtn = Ui.button(this, "▶");
        Ui.setButtonBg(playBtn, true);
        playBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (session.project == null) return;
                if (session.engine.isPlaying() && session.recorder != null) stopRecording();
                session.engine.togglePlay();
                updatePlayButton();
            }
        });
        Button fwd = Ui.button(this, "5 ⏩");
        fwd.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { session.engine.seek(session.engine.getPosition() + 5 * 44100); }
        });
        recBtn = Ui.button(this, "⏺");
        recBtn.setTextColor(Ui.RED);
        recBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggleRecording(); }
        });
        // בכיוון RTL הסדר מתהפך – מכריחים LTR לשורת הנגן
        LinearLayout r = Ui.row(this);
        r.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        r.addView(start, Ui.weightMargins(this, 1, 2));
        r.addView(back, Ui.weightMargins(this, 1, 2));
        r.addView(playBtn, Ui.weightMargins(this, 1.4f, 2));
        r.addView(fwd, Ui.weightMargins(this, 1, 2));
        r.addView(recBtn, Ui.weightMargins(this, 1, 2));
        return r;
    }

    private View buildOverlay() {
        overlay = new FrameLayout(this);
        overlay.setBackgroundColor(0xCC000000);
        overlay.setClickable(true);
        overlay.setVisibility(View.GONE);
        LinearLayout card = Ui.column(this);
        card.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        int p = Ui.dp(this, 18);
        card.setPadding(p, p, p, p);
        card.setBackgroundDrawable(Ui.round(Ui.PANEL, Ui.dp(this, 14)));
        overlayText = Ui.text(this, "", Ui.baseText(this) + 1, Ui.TEXT);
        card.addView(overlayText);
        overlayBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        overlayBar.setMax(1000);
        card.addView(overlayBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 24)));
        overlayPct = Ui.text(this, "", Ui.baseText(this), Ui.ACCENT);
        card.addView(overlayPct);
        Button cancel = Ui.button(this, "ביטול");
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { session.taskCancel = true; }
        });
        card.addView(cancel, Ui.wrapMargins(this, 4));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        int m = Ui.dp(this, 24);
        lp.setMargins(m, m, m, m);
        overlay.addView(card, lp);
        return overlay;
    }

    private LinearLayout panel() {
        LinearLayout l = Ui.column(this);
        l.setVisibility(View.GONE);
        return l;
    }

    // ---------------- מערבל ----------------
    private View buildMixer() {
        LinearLayout p = panel();
        Button create = Ui.button(this, "✨ הפרד קול ומוזיקה (צור פלייבק)");
        Ui.setButtonBg(create, true);
        create.setTextSize(TypedValue.COMPLEX_UNIT_SP, Ui.baseText(this) + 2);
        create.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Project pr = session.project;
                if (pr == null) return;
                if (pr.isSeparated()) { session.applyMode(Session.MODE_PLAYBACK); refreshMixer(); toast("מצב פלייבק מלא"); }
                else if (!session.separateAll(true)) toast("פעולה אחרת עדיין רצה");
            }
        });
        p.addView(create, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        p.addView(Ui.title(this, "שמירה מהירה"));
        Button saveMusic = Ui.button(this, "🎵 שמור מוזיקה בלבד");
        saveMusic.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { quickExport(Session.PART_MUSIC); }
        });
        Button saveVocals = Ui.button(this, "🎤 שמור קול בלבד");
        saveVocals.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { quickExport(Session.PART_VOCALS); }
        });
        p.addView(Ui.buttonGrid(this, saveMusic, saveVocals));
        TextView qn = Ui.text(this, "אם הקובץ עוד לא הופרד – ההפרדה תתבצע אוטומטית לפני השמירה. הפורמט והתיקייה נקבעים בלשונית הייצוא.",
                Ui.baseText(this) - 2, Ui.DIM);
        p.addView(qn);

        p.addView(Ui.title(this, "מצב עיבוד"));
        qualityBtn = Ui.button(this, "איכות מקסימלית");
        fastBtn = Ui.button(this, "מהיר (פי 2)");
        tailsBtn = Ui.button(this, "ניקוי זנבות שירה");
        qualityBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { session.qualityMode = true; refreshMixer(); }
        });
        fastBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { session.qualityMode = false; refreshMixer(); }
        });
        tailsBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { session.cleanTails = !session.cleanTails; refreshMixer(); }
        });
        p.addView(Ui.buttonGrid(this, qualityBtn, fastBtn, tailsBtn));
        Button reSep = Ui.button(this, "הפרד מחדש בהגדרות אלו");
        reSep.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Project pr = session.project;
                if (pr == null) return;
                for (Project.Source s : pr.sources) s.stems = null;
                session.separateAll(false);
            }
        });
        p.addView(reSep, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        p.addView(Ui.title(this, "מצבים מוכנים"));
        String[] names = {"פלייבק מלא", "פלייבק קצב", "פלייבק הרמוני", "אקפלה", "מקור מלא"};
        int[] modes = {Session.MODE_PLAYBACK, Session.MODE_RHYTHM, Session.MODE_HARMONIC, Session.MODE_ACAPELLA, Session.MODE_ALL};
        Button[] mb = new Button[names.length];
        for (int i = 0; i < names.length; i++) {
            final int mode = modes[i];
            mb[i] = Ui.button(this, names[i]);
            mb[i].setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Project pr = session.project;
                    if (pr != null && !pr.isSeparated() && mode != Session.MODE_ALL) {
                        toast("יש להפריד ערוצים תחילה (צור פלייבק)");
                        return;
                    }
                    session.applyMode(mode);
                    refreshMixer();
                }
            });
        }
        p.addView(Ui.buttonGrid(this, mb));

        p.addView(Ui.title(this, "ערוצים"));
        sepNote = Ui.text(this, "הערוצים יופעלו לאחר ההפרדה – לחצו \"הפרד קול ומוזיקה\".", Ui.baseText(this) - 1, Ui.DIM);
        p.addView(sepNote);
        stemBox = Ui.column(this);
        for (int i = 0; i < 4; i++) stemBox.addView(buildStemRow(i));
        p.addView(stemBox);

        p.addView(Ui.divider(this));
        masterSlider = Ui.slider(this, "עוצמה כללית", 0, 150, 100, pct(), new Ui.SliderListener() {
            @Override public void onChange(int v, boolean u) { ms.masterGain = v / 100f; }
            @Override public void onRelease(int v) { }
        });
        p.addView(masterSlider.view);

        p.addView(Ui.title(this, "הקלטות (Overdub)"));
        odGainSlider = Ui.slider(this, "עוצמת ההקלטה", 0, 200, 100, pct(), new Ui.SliderListener() {
            @Override public void onChange(int v, boolean u) { ms.overdubGain = v / 100f; }
            @Override public void onRelease(int v) { }
        });
        p.addView(odGainSlider.view);
        odMuteBtn = Ui.button(this, "השתק הקלטות");
        odMuteBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { ms.overdubMute = !ms.overdubMute; refreshMixer(); }
        });
        Button delLast = Ui.button(this, "מחק הקלטה אחרונה");
        delLast.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Project pr = session.project;
                if (pr != null && !pr.takes.isEmpty()) {
                    Project.Take t = pr.takes.remove(pr.takes.size() - 1);
                    toast("ההקלטה נמחקה");
                    t.pcm.file.delete();
                }
            }
        });
        p.addView(Ui.buttonGrid(this, odMuteBtn, delLast));
        return p;
    }

    private View buildStemRow(final int i) {
        LinearLayout col = Ui.column(this);
        LinearLayout r = Ui.row(this);
        View color = new View(this);
        color.setBackgroundColor(Ui.STEM_COLORS[i]);
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(Ui.dp(this, 5), Ui.dp(this, 28));
        cl.setMargins(0, 0, Ui.dp(this, 6), 0);
        cl.setMarginEnd(Ui.dp(this, 6));
        r.addView(color, cl);
        TextView name = Ui.text(this, MixSettings.STEM_NAMES[i], Ui.baseText(this), Ui.TEXT);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        r.addView(name, Ui.weight(1));
        muteBtns[i] = Ui.button(this, "השתק");
        muteBtns[i].setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { ms.mute[i] = !ms.mute[i]; refreshMixer(); }
        });
        soloBtns[i] = Ui.button(this, "סולו");
        soloBtns[i].setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { ms.solo[i] = !ms.solo[i]; refreshMixer(); }
        });
        r.addView(muteBtns[i], Ui.wrapMargins(this, 2));
        r.addView(soloBtns[i], Ui.wrapMargins(this, 2));
        col.addView(r);
        gainSliders[i] = Ui.slider(this, "עוצמה", 0, 200, 100, pct(), new Ui.SliderListener() {
            @Override public void onChange(int v, boolean u) { ms.gain[i] = v / 100f; }
            @Override public void onRelease(int v) { }
        });
        col.addView(gainSliders[i].view);
        col.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        return col;
    }

    // ---------------- סולם ומהירות ----------------
    private View buildPitch() {
        LinearLayout p = panel();
        p.addView(Ui.title(this, "סולם (Pitch)"));
        semiSlider = Ui.slider(this, "חצאי טונים", -12, 12, 0, new Ui.ValueFormatter() {
            @Override public String format(int v) { return (v > 0 ? "+" : "") + v; }
        }, new Ui.SliderListener() {
            @Override public void onChange(int v, boolean u) { ms.semitones = v; }
            @Override public void onRelease(int v) { }
        });
        p.addView(semiSlider.view);
        Button sDown = Ui.button(this, "−½ טון");
        sDown.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { semiSlider.set(Math.max(-12, ms.semitones - 1)); }
        });
        Button sUp = Ui.button(this, "+½ טון");
        sUp.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { semiSlider.set(Math.min(12, ms.semitones + 1)); }
        });
        p.addView(Ui.buttonGrid(this, sDown, sUp));
        centSlider = Ui.slider(this, "כוונון עדין (סנט)", -100, 100, 0, new Ui.ValueFormatter() {
            @Override public String format(int v) { return (v > 0 ? "+" : "") + v; }
        }, new Ui.SliderListener() {
            @Override public void onChange(int v, boolean u) { ms.cents = v; }
            @Override public void onRelease(int v) { }
        });
        p.addView(centSlider.view);

        p.addView(Ui.title(this, "מהירות (Tempo)"));
        tempoSlider = Ui.slider(this, "מהירות נגינה", 50, 150, 100, pct(), new Ui.SliderListener() {
            @Override public void onChange(int v, boolean u) { ms.tempo = v / 100f; }
            @Override public void onRelease(int v) { }
        });
        p.addView(tempoSlider.view);
        Button tDown = Ui.button(this, "−5%");
        tDown.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { tempoSlider.set(Math.max(50, Math.round(ms.tempo * 100) - 5)); }
        });
        Button tUp = Ui.button(this, "+5%");
        tUp.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { tempoSlider.set(Math.min(150, Math.round(ms.tempo * 100) + 5)); }
        });
        p.addView(Ui.buttonGrid(this, tDown, tUp));
        p.addView(Ui.divider(this));
        Button reset = Ui.button(this, "איפוס סולם ומהירות");
        reset.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { semiSlider.set(0); centSlider.set(0); tempoSlider.set(100); }
        });
        p.addView(reset);
        TextView note = Ui.text(this, "כל שינוי נשמע מיד תוך כדי נגינה, בלי רינדור מחדש.", Ui.baseText(this) - 1, Ui.DIM);
        note.setPadding(0, Ui.dp(this, 8), 0, 0);
        p.addView(note);
        return p;
    }

    // ---------------- עריכה ----------------
    private View buildEdit() {
        LinearLayout p = panel();
        p.addView(Ui.title(this, "בחירה"));
        selText = Ui.text(this, "", Ui.baseText(this), Ui.TEXT);
        selText.setTextDirection(View.TEXT_DIRECTION_RTL);
        p.addView(selText);
        TextView hint = Ui.text(this, "גררו על גל הקול לבחירת קטע (במצב \"בחירה\"), הקישו לקפיצה, צבטו לזום.",
                Ui.baseText(this) - 2, Ui.DIM);
        p.addView(hint);
        Button all = Ui.button(this, "בחר הכל");
        all.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Project pr = session.project;
                if (pr != null) { waveform.setSelection(0, pr.edl.length); updateSelText(); }
            }
        });
        Button clear = Ui.button(this, "בטל בחירה");
        clear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { waveform.clearSelection(); }
        });
        p.addView(Ui.buttonGrid(this, all, clear));

        p.addView(Ui.title(this, "חיתוך"));
        Button cut = Ui.button(this, "✂ מחק את הבחירה");
        cut.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Project pr = session.project;
                if (pr == null || !waveform.hasSelection()) { toast("בחרו קטע תחילה"); return; }
                if (pr.cut(waveform.getSelA(), waveform.getSelB())) {
                    session.engine.seek(waveform.getSelA());
                    waveform.clearSelection();
                    afterEdit();
                } else toast("לא ניתן למחוק את כל הרצועה");
            }
        });
        Button trim = Ui.button(this, "השאר רק את הבחירה");
        trim.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Project pr = session.project;
                if (pr == null || !waveform.hasSelection()) { toast("בחרו קטע תחילה"); return; }
                if (pr.trim(waveform.getSelA(), waveform.getSelB())) {
                    session.engine.seek(0);
                    waveform.clearSelection();
                    afterEdit();
                    waveform.zoomToFit();
                }
            }
        });
        Button headCut = Ui.button(this, "חתוך מההתחלה עד הסמן");
        headCut.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Project pr = session.project;
                if (pr == null) return;
                int pos = session.engine.getPosition();
                if (pos > 441 && pr.cut(0, pos)) { session.engine.seek(0); afterEdit(); waveform.zoomToFit(); }
            }
        });
        Button tailCut = Ui.button(this, "חתוך מהסמן עד הסוף");
        tailCut.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Project pr = session.project;
                if (pr == null) return;
                int pos = session.engine.getPosition();
                if (pr.cut(pos, pr.edl.length)) { afterEdit(); waveform.zoomToFit(); }
            }
        });
        p.addView(Ui.buttonGrid(this, cut, trim));
        p.addView(Ui.buttonGrid(this, headCut, tailCut));

        p.addView(Ui.title(this, "מיזוג רצועות"));
        Button merge = Ui.button(this, "➕ צרף קובץ לסוף הרצועה");
        merge.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(StudioActivity.this, FileBrowserActivity.class);
                i.putExtra(FileBrowserActivity.EXTRA_MODE, FileBrowserActivity.MODE_FILE);
                i.putExtra(FileBrowserActivity.EXTRA_TITLE, "בחירת קובץ לצירוף");
                Project pr = session.project;
                if (pr != null) {
                    File f = new File(pr.sources.get(pr.sources.size() - 1).path).getParentFile();
                    if (f != null) i.putExtra(FileBrowserActivity.EXTRA_PATH, f.getAbsolutePath());
                }
                startActivityForResult(i, REQ_MERGE);
            }
        });
        p.addView(merge, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        p.addView(Ui.title(this, "כניסה ויציאה הדרגתית"));
        Ui.ValueFormatter secs = new Ui.ValueFormatter() {
            @Override public String format(int v) { return String.format(Locale.ROOT, "%.1f שנ'", v / 10f); }
        };
        fadeInSlider = Ui.slider(this, "Fade In", 0, 100, 0, secs, new Ui.SliderListener() {
            @Override public void onChange(int v, boolean u) { }
            @Override public void onRelease(int v) { applyFades(); }
        });
        fadeOutSlider = Ui.slider(this, "Fade Out", 0, 100, 0, secs, new Ui.SliderListener() {
            @Override public void onChange(int v, boolean u) { }
            @Override public void onRelease(int v) { applyFades(); }
        });
        p.addView(fadeInSlider.view);
        p.addView(fadeOutSlider.view);

        p.addView(Ui.title(this, "היסטוריה"));
        Button u = Ui.button(this, "↶ בטל פעולה");
        u.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { doUndo(true); }
        });
        Button r = Ui.button(this, "↷ בצע שוב");
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { doUndo(false); }
        });
        p.addView(Ui.buttonGrid(this, u, r));
        return p;
    }

    // ---------------- אפקטים ----------------
    private View buildEffects() {
        LinearLayout p = panel();
        p.addView(Ui.title(this, "אקולייזר"));
        String[] pn = {"מאוזן", "חיזוק באס", "בהירות קולית", "אקוסטי", "במה חיה"};
        final int[][] pv = {{0, 0, 0}, {6, -1, 0}, {-2, 3, 4}, {2, -2, 3}, {3, 1, 4}};
        Button[] pb = new Button[pn.length];
        for (int i = 0; i < pn.length; i++) {
            final int k = i;
            pb[i] = Ui.button(this, pn[i]);
            pb[i].setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { eqLow.set(pv[k][0]); eqMid.set(pv[k][1]); eqHigh.set(pv[k][2]); }
            });
        }
        p.addView(Ui.buttonGrid(this, pb));
        Ui.ValueFormatter db = new Ui.ValueFormatter() {
            @Override public String format(int v) { return (v > 0 ? "+" : "") + v + " dB"; }
        };
        eqLow = Ui.slider(this, "נמוכים (Bass)", -12, 12, 0, db, new Ui.SliderListener() {
            @Override public void onChange(int v, boolean u) { ms.eqLow = v; ms.touchEq(); }
            @Override public void onRelease(int v) { }
        });
        eqMid = Ui.slider(this, "בינוניים (Mid)", -12, 12, 0, db, new Ui.SliderListener() {
            @Override public void onChange(int v, boolean u) { ms.eqMid = v; ms.touchEq(); }
            @Override public void onRelease(int v) { }
        });
        eqHigh = Ui.slider(this, "גבוהים (Treble)", -12, 12, 0, db, new Ui.SliderListener() {
            @Override public void onChange(int v, boolean u) { ms.eqHigh = v; ms.touchEq(); }
            @Override public void onRelease(int v) { }
        });
        p.addView(eqLow.view);
        p.addView(eqMid.view);
        p.addView(eqHigh.view);

        p.addView(Ui.title(this, "הדהוד (Reverb)"));
        revBtn = Ui.button(this, "הדהוד פעיל");
        revBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { ms.reverbOn = !ms.reverbOn; refreshEffects(); }
        });
        p.addView(revBtn);
        revAmt = Ui.slider(this, "כמות", 0, 100, 30, pct(), new Ui.SliderListener() {
            @Override public void onChange(int v, boolean u) { ms.reverbAmount = v / 100f; }
            @Override public void onRelease(int v) { }
        });
        revRoom = Ui.slider(this, "גודל חלל (חדר ← אולם)", 0, 100, 50, pct(), new Ui.SliderListener() {
            @Override public void onChange(int v, boolean u) { ms.roomSize = v / 100f; }
            @Override public void onRelease(int v) { }
        });
        p.addView(revAmt.view);
        p.addView(revRoom.view);

        p.addView(Ui.title(this, "דיליי (Delay)"));
        dlBtn = Ui.button(this, "דיליי פעיל");
        dlBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { ms.delayOn = !ms.delayOn; refreshEffects(); }
        });
        p.addView(dlBtn);
        dlTime = Ui.slider(this, "זמן", 50, 1000, 300, new Ui.ValueFormatter() {
            @Override public String format(int v) { return v + " ms"; }
        }, new Ui.SliderListener() {
            @Override public void onChange(int v, boolean u) { ms.delayMs = v; }
            @Override public void onRelease(int v) { }
        });
        dlFb = Ui.slider(this, "משוב", 0, 85, 30, pct(), new Ui.SliderListener() {
            @Override public void onChange(int v, boolean u) { ms.delayFeedback = v / 100f; }
            @Override public void onRelease(int v) { }
        });
        dlMix = Ui.slider(this, "עוצמת הד", 0, 100, 25, pct(), new Ui.SliderListener() {
            @Override public void onChange(int v, boolean u) { ms.delayMix = v / 100f; }
            @Override public void onRelease(int v) { }
        });
        p.addView(dlTime.view);
        p.addView(dlFb.view);
        p.addView(dlMix.view);

        p.addView(Ui.title(this, "עוצמה"));
        limBtn = Ui.button(this, "מגביל עיוותים (Limiter)");
        limBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { ms.limiterOn = !ms.limiterOn; refreshEffects(); }
        });
        p.addView(limBtn);
        return p;
    }

    // ---------------- חזרות ----------------
    private View buildRehearsal() {
        LinearLayout p = panel();
        p.addView(Ui.title(this, "לולאת A-B"));
        Button setA = Ui.button(this, "סמן A");
        setA.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                ms.loopA = session.engine.getPosition();
                if (ms.loopB >= 0 && ms.loopB <= ms.loopA) ms.loopB = -1;
                refreshRehearsal();
            }
        });
        Button setB = Ui.button(this, "סמן B");
        setB.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                int pos = session.engine.getPosition();
                if (ms.loopA >= 0 && pos <= ms.loopA) { toast("נקודה B חייבת להיות אחרי A"); return; }
                ms.loopB = pos;
                if (ms.loopValid()) ms.loopOn = true;
                refreshRehearsal();
            }
        });
        loopBtn = Ui.button(this, "לולאה פעילה");
        loopBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!ms.loopValid()) { toast("סמנו A ו-B תחילה"); return; }
                ms.loopOn = !ms.loopOn;
                if (ms.loopOn) session.engine.seek(ms.loopA);
                refreshRehearsal();
            }
        });
        Button fromSel = Ui.button(this, "A-B מהבחירה");
        fromSel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!waveform.hasSelection()) { toast("בחרו קטע על גל הקול"); return; }
                ms.loopA = waveform.getSelA();
                ms.loopB = waveform.getSelB();
                ms.loopOn = true;
                session.engine.seek(ms.loopA);
                refreshRehearsal();
            }
        });
        Button clr = Ui.button(this, "נקה לולאה");
        clr.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { ms.loopOn = false; ms.loopA = ms.loopB = -1; refreshRehearsal(); }
        });
        p.addView(Ui.buttonGrid(this, setA, setB, loopBtn));
        p.addView(Ui.buttonGrid(this, fromSel, clr));

        p.addView(Ui.title(this, "מטרונום"));
        metroBtn = Ui.button(this, "מטרונום פעיל");
        metroBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { ms.metronomeOn = !ms.metronomeOn; refreshRehearsal(); }
        });
        countInBtn = Ui.button(this, "ספירה מקדימה");
        countInBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { ms.countIn = !ms.countIn; refreshRehearsal(); }
        });
        p.addView(Ui.buttonGrid(this, metroBtn, countInBtn));
        bpmSlider = Ui.slider(this, "קצב (BPM)", 40, 240, 100, new Ui.ValueFormatter() {
            @Override public String format(int v) { return String.valueOf(v); }
        }, new Ui.SliderListener() {
            @Override public void onChange(int v, boolean u) { ms.bpm = v; }
            @Override public void onRelease(int v) { }
        });
        p.addView(bpmSlider.view);
        Button bDown = Ui.button(this, "−1");
        bDown.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { bpmSlider.set(Math.max(40, ms.bpm - 1)); }
        });
        Button tap = Ui.button(this, "👆 הקשת קצב");
        tap.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                long now = SystemClock.elapsedRealtime();
                long d = now - lastTap;
                lastTap = now;
                if (d > 250 && d < 1500) bpmSlider.set((int) Math.round(60000.0 / d));
            }
        });
        Button bUp = Ui.button(this, "+1");
        bUp.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { bpmSlider.set(Math.min(240, ms.bpm + 1)); }
        });
        p.addView(Ui.buttonGrid(this, bDown, tap, bUp));
        metroVol = Ui.slider(this, "עוצמת מטרונום", 0, 100, 60, pct(), new Ui.SliderListener() {
            @Override public void onChange(int v, boolean u) { ms.metronomeVolume = v / 100f; }
            @Override public void onRelease(int v) { }
        });
        p.addView(metroVol.view);

        p.addView(Ui.title(this, "הקלטה על גבי הפלייבק"));
        recBtn2 = Ui.button(this, "⏺ התחל הקלטה");
        recBtn2.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggleRecording(); }
        });
        p.addView(recBtn2, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        recLevel = Ui.text(this, "", Ui.baseText(this), Ui.DIM);
        p.addView(recLevel);
        latencySlider = Ui.slider(this, "תיקון השהייה", 0, 400, 120, new Ui.ValueFormatter() {
            @Override public String format(int v) { return v + " ms"; }
        }, new Ui.SliderListener() {
            @Override public void onChange(int v, boolean u) { ms.latencyMs = v; }
            @Override public void onRelease(int v) { }
        });
        p.addView(latencySlider.view);
        TextView n = Ui.text(this, "מומלץ להשתמש באוזניות. ההקלטה מתבצעת במהירות מקורית (100%), והמיקס בין ההקלטה לליווי נקבע בלשונית המערבל.",
                Ui.baseText(this) - 2, Ui.DIM);
        p.addView(n);
        return p;
    }

    // ---------------- ייצוא ----------------
    private View buildExport(Bundle saved) {
        LinearLayout p = panel();
        p.addView(Ui.title(this, "מה לשמור"));
        String[] pn = {"🎵 מוזיקה בלבד", "🎤 קול בלבד", "🎛 לפי המערבל"};
        final int[] pv = {Session.PART_MUSIC, Session.PART_VOCALS, Session.PART_MIX};
        for (int i = 0; i < 3; i++) {
            final int part = pv[i];
            partBtns[i] = Ui.button(this, pn[i]);
            partBtns[i].setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    exportPart = part;
                    Project pr = session.project;
                    if (pr != null) nameEdit.setText(pr.title() + suffix(part));
                    refreshExport();
                }
            });
        }
        p.addView(Ui.buttonGrid(this, partBtns));
        p.addView(Ui.title(this, "פורמט"));
        wavBtn = Ui.button(this, "WAV (ללא דחיסה)");
        wavBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { exportFormat = Exporter.FORMAT_WAV; refreshExport(); }
        });
        m4aBtn = Ui.button(this, "M4A (AAC)");
        m4aBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { exportFormat = Exporter.FORMAT_M4A; refreshExport(); }
        });
        p.addView(Ui.buttonGrid(this, wavBtn, m4aBtn));
        for (int i = 0; i < 4; i++) {
            final int k = KBPS[i];
            kbpsBtns[i] = Ui.button(this, k + " kbps");
            kbpsBtns[i].setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { exportKbps = k; refreshExport(); }
            });
        }
        p.addView(Ui.buttonGrid(this, kbpsBtns));

        p.addView(Ui.title(this, "שם הקובץ"));
        nameEdit = new EditText(this);
        nameEdit.setTextColor(Ui.TEXT);
        nameEdit.setSingleLine(true);
        nameEdit.setTextSize(TypedValue.COMPLEX_UNIT_SP, Ui.baseText(this));
        nameEdit.setBackgroundDrawable(Ui.round(Ui.PANEL2, Ui.dp(this, 8)));
        int pd = Ui.dp(this, 8);
        nameEdit.setPadding(pd, pd, pd, pd);
        String sn = saved != null ? saved.getString("name") : null;
        Project pr = session.project;
        nameEdit.setText(sn != null ? sn : (pr != null ? pr.title() + suffix(exportPart) : "פלייבק"));
        p.addView(nameEdit, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        p.addView(Ui.title(this, "תיקיית שמירה"));
        folderText = Ui.text(this, "", Ui.baseText(this) - 1, Ui.DIM);
        folderText.setTextDirection(View.TEXT_DIRECTION_LTR);
        p.addView(folderText);
        Button folder = Ui.button(this, "📁 בחר תיקייה");
        folder.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(StudioActivity.this, FileBrowserActivity.class);
                i.putExtra(FileBrowserActivity.EXTRA_MODE, FileBrowserActivity.MODE_FOLDER);
                i.putExtra(FileBrowserActivity.EXTRA_PATH, exportDir.getAbsolutePath());
                startActivityForResult(i, REQ_FOLDER);
            }
        });
        p.addView(folder);

        p.addView(Ui.title(this, "עיבוד"));
        normBtn = Ui.button(this, "איזון עוצמה אוטומטי (Normalize)");
        normBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { normalize = !normalize; refreshExport(); }
        });
        p.addView(normBtn);
        TextView note = Ui.text(this, "הקובץ כולל את העריכה, הסולם, המהירות והאפקטים. \"לפי המערבל\" כולל גם את מצב הערוצים וההקלטות.",
                Ui.baseText(this) - 2, Ui.DIM);
        note.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
        p.addView(note);
        Button go = Ui.button(this, "💾 ייצא קובץ");
        Ui.setButtonBg(go, true);
        go.setTextSize(TypedValue.COMPLEX_UNIT_SP, Ui.baseText(this) + 2);
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { doExport(); }
        });
        p.addView(go, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return p;
    }

    // ======================================================================
    // פעולות
    // ======================================================================
    private Ui.ValueFormatter pct() {
        return new Ui.ValueFormatter() {
            @Override public String format(int v) { return v + "%"; }
        };
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    private void showTab(int i) {
        currentTab = i;
        for (int k = 0; k < panels.length; k++) {
            panels[k].setVisibility(k == i ? View.VISIBLE : View.GONE);
            Ui.setButtonBg(tabBtns[k], k == i);
        }
    }

    private void doUndo(boolean undo) {
        Project pr = session.project;
        if (pr == null) return;
        boolean ok = undo ? pr.undo() : pr.redo();
        if (!ok) { toast(undo ? "אין פעולה לביטול" : "אין פעולה לביצוע שוב"); return; }
        int len = pr.edl.length;
        if (session.engine.getPosition() > len) session.engine.seek(len);
        afterEdit();
        waveform.zoomToFit();
    }

    private void afterEdit() {
        Project pr = session.project;
        if (pr != null) {
            if (ms.loopB > pr.edl.length) { ms.loopOn = false; ms.loopA = ms.loopB = -1; }
            updating = true;
            fadeInSlider.set(Math.round(pr.edl.fadeIn / 4410f));
            fadeOutSlider.set(Math.round(pr.edl.fadeOut / 4410f));
            updating = false;
        }
        updateUndoButtons();
        updateSelText();
        waveform.invalidate();
    }

    private void applyFades() {
        Project pr = session.project;
        if (pr == null || updating) return;
        pr.setFades(fadeInSlider.get() * 4410, fadeOutSlider.get() * 4410);
        afterEdit();
    }

    private void updateUndoButtons() {
        Project pr = session.project;
        undoBtn.setEnabled(pr != null && pr.canUndo());
        redoBtn.setEnabled(pr != null && pr.canRedo());
    }

    private void updateSelText() {
        if (waveform.hasSelection()) {
            selText.setText("נבחר: " + Ui.time(waveform.getSelA()) + " – " + Ui.time(waveform.getSelB())
                    + "  (" + Ui.time(waveform.getSelB() - waveform.getSelA()) + ")");
        } else selText.setText("אין בחירה");
    }

    private void updatePlayButton() {
        playBtn.setText(session.engine.isPlaying() ? "⏸" : "▶");
    }

    private void toggleRecording() {
        if (session.project == null) return;
        if (session.recorder != null) { stopRecording(); return; }
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
            return;
        }
        try {
            tempoSlider.set(100);
            session.startRecording();
            toast("מקליט…");
        } catch (Exception e) {
            toast("שגיאת הקלטה: " + e.getMessage());
        }
        updateRecordButtons();
        updatePlayButton();
    }

    private void stopRecording() {
        try {
            Project.Take t = session.stopRecording();
            toast(t != null ? "ההקלטה נוספה לפרויקט" : "ההקלטה קצרה מדי");
        } catch (Exception e) {
            toast("שגיאת הקלטה: " + e.getMessage());
        }
        updateRecordButtons();
        waveform.invalidate();
    }

    private void updateRecordButtons() {
        boolean rec = session.recorder != null;
        recBtn.setText(rec ? "⏹" : "⏺");
        Ui.setButtonBg(recBtn, false);
        recBtn.setBackgroundDrawable(Ui.round(rec ? Ui.RED : Ui.PANEL2, Ui.dp(this, 8)));
        recBtn.setTextColor(rec ? Ui.TEXT : Ui.RED);
        recBtn2.setText(rec ? "⏹ עצור הקלטה" : "⏺ התחל הקלטה");
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] res) {
        super.onRequestPermissionsResult(req, perms, res);
        if (req == REQ_MIC) {
            if (res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) toggleRecording();
            else toast("נדרשת הרשאת מיקרופון להקלטה");
        }
    }

    private void doExport() {
        Project pr = session.project;
        if (pr == null) return;
        String name = nameEdit.getText().toString().trim().replaceAll("[\\\\/:*?\"<>|]", "_");
        if (name.isEmpty()) name = "פלייבק";
        String ext = exportFormat == Exporter.FORMAT_WAV ? ".wav" : ".m4a";
        if (!exportDir.exists()) exportDir.mkdirs();
        File out = new File(exportDir, name + ext);
        int n = 2;
        while (out.exists()) out = new File(exportDir, name + " (" + (n++) + ")" + ext);
        if (session.engine.isPlaying()) { session.engine.pause(); updatePlayButton(); }
        if (!session.export(out, exportFormat, exportKbps, normalize, exportPart)) toast("פעולה אחרת עדיין רצה");
    }

    private static String suffix(int part) {
        return part == Session.PART_VOCALS ? " - קול" : part == Session.PART_MUSIC ? " - מוזיקה" : " - מיקס";
    }

    /** שמירה מהירה של מוזיקה בלבד / קול בלבד (מפריד קודם אם צריך). */
    private void quickExport(int part) {
        Project pr = session.project;
        if (pr == null) return;
        String name = (pr.title() + suffix(part)).replaceAll("[\\\\/:*?\"<>|]", "_");
        String ext = exportFormat == Exporter.FORMAT_WAV ? ".wav" : ".m4a";
        if (!exportDir.exists()) exportDir.mkdirs();
        File out = new File(exportDir, name + ext);
        int n = 2;
        while (out.exists()) out = new File(exportDir, name + " (" + (n++) + ")" + ext);
        if (session.engine.isPlaying()) { session.engine.pause(); updatePlayButton(); }
        if (!session.export(out, exportFormat, exportKbps, normalize, part)) toast("פעולה אחרת עדיין רצה");
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null) return;
        String path = data.getStringExtra(FileBrowserActivity.EXTRA_PATH);
        if (path == null) return;
        if (req == REQ_MERGE) {
            if (!session.appendFile(path)) toast("פעולה אחרת עדיין רצה");
        } else if (req == REQ_FOLDER) {
            exportDir = new File(path);
            refreshExport();
        }
    }

    // ======================================================================
    // רענון תצוגה
    // ======================================================================
    private void refreshAll() {
        Project pr = session.project;
        titleText.setText(pr != null ? pr.title() : "אין פרויקט פתוח");
        semiSlider.set(ms.semitones);
        centSlider.set(ms.cents);
        tempoSlider.set(Math.round(ms.tempo * 100));
        masterSlider.set(Math.round(ms.masterGain * 100));
        odGainSlider.set(Math.round(ms.overdubGain * 100));
        eqLow.set(Math.round(ms.eqLow));
        eqMid.set(Math.round(ms.eqMid));
        eqHigh.set(Math.round(ms.eqHigh));
        revAmt.set(Math.round(ms.reverbAmount * 100));
        revRoom.set(Math.round(ms.roomSize * 100));
        dlTime.set(Math.round(ms.delayMs));
        dlFb.set(Math.round(ms.delayFeedback * 100));
        dlMix.set(Math.round(ms.delayMix * 100));
        bpmSlider.set(ms.bpm);
        metroVol.set(Math.round(ms.metronomeVolume * 100));
        latencySlider.set(ms.latencyMs);
        refreshMixer();
        refreshEffects();
        refreshRehearsal();
        refreshExport();
        afterEdit();
        updatePlayButton();
        updateRecordButtons();
    }

    private void refreshMixer() {
        Project pr = session.project;
        boolean sep = pr != null && pr.isSeparated();
        Ui.setButtonBg(qualityBtn, session.qualityMode);
        Ui.setButtonBg(fastBtn, !session.qualityMode);
        Ui.setButtonBg(tailsBtn, session.cleanTails);
        sepNote.setVisibility(sep ? View.GONE : View.VISIBLE);
        for (int i = 0; i < 4; i++) {
            gainSliders[i].set(Math.round(ms.gain[i] * 100));
            gainSliders[i].bar.setEnabled(sep);
            muteBtns[i].setEnabled(sep);
            soloBtns[i].setEnabled(sep);
            Ui.setButtonBg(muteBtns[i], ms.mute[i]);
            Ui.setButtonBg(soloBtns[i], ms.solo[i]);
        }
        stemBox.setAlpha(sep ? 1f : 0.45f);
        Ui.setButtonBg(odMuteBtn, ms.overdubMute);
    }

    private void refreshEffects() {
        Ui.setButtonBg(revBtn, ms.reverbOn);
        Ui.setButtonBg(dlBtn, ms.delayOn);
        Ui.setButtonBg(limBtn, ms.limiterOn);
    }

    private void refreshRehearsal() {
        Ui.setButtonBg(loopBtn, ms.loopOn);
        Ui.setButtonBg(metroBtn, ms.metronomeOn);
        Ui.setButtonBg(countInBtn, ms.countIn);
        waveform.invalidate();
    }

    private void refreshExport() {
        int[] pv = {Session.PART_MUSIC, Session.PART_VOCALS, Session.PART_MIX};
        for (int i = 0; i < 3; i++) Ui.setButtonBg(partBtns[i], exportPart == pv[i]);
        Ui.setButtonBg(wavBtn, exportFormat == Exporter.FORMAT_WAV);
        Ui.setButtonBg(m4aBtn, exportFormat == Exporter.FORMAT_M4A);
        for (int i = 0; i < 4; i++) {
            kbpsBtns[i].setEnabled(exportFormat == Exporter.FORMAT_M4A);
            Ui.setButtonBg(kbpsBtns[i], exportFormat == Exporter.FORMAT_M4A && KBPS[i] == exportKbps);
        }
        folderText.setText(exportDir.getAbsolutePath());
        Ui.setButtonBg(normBtn, normalize);
    }

    private void tick() {
        // משימת רקע
        boolean running = session.taskRunning;
        if (running) {
            overlay.setVisibility(View.VISIBLE);
            overlayText.setText(session.taskName);
            int pr = Math.round(session.taskProgress * 1000);
            overlayBar.setProgress(pr);
            overlayPct.setText(String.format(Locale.ROOT, "%d%%", pr / 10));
        } else if (wasTaskRunning || overlay.getVisibility() == View.VISIBLE) {
            overlay.setVisibility(View.GONE);
            String msg = session.taskMessage;
            session.taskMessage = null;
            if (session.project == null && session.taskFailed) {
                new AlertDialog.Builder(this).setMessage(msg).setPositiveButton("אישור", null).show();
            } else if (msg != null) {
                if (session.taskFailed || msg.startsWith("נשמר")) {
                    new AlertDialog.Builder(this).setMessage(msg).setPositiveButton("אישור", null).show();
                } else toast(msg);
            }
            if (session.project != lastProject) {
                lastProject = session.project;
                Project p = session.project;
                if (p != null) nameEdit.setText(p.title() + suffix(exportPart));
                waveform.clearSelection();
                waveform.zoomToFit();
            }
            refreshAll();
        }
        wasTaskRunning = running;

        Project p = session.project;
        if (p == null) {
            if (!running) titleText.setText("אין פרויקט פתוח");
            return;
        }
        int pos = session.engine.getPosition();
        timeText.setText(Ui.time(pos) + " / " + Ui.time(p.edl.length));
        waveform.setPlayhead(pos, session.engine.isPlaying());
        String pt = session.engine.isPlaying() ? "⏸" : "▶";
        if (!pt.contentEquals(playBtn.getText())) playBtn.setText(pt);
        if (session.recorder != null) {
            int lv = Math.round(session.recorder.level * 20);
            StringBuilder sb = new StringBuilder("רמת קלט: ");
            for (int i = 0; i < 20; i++) sb.append(i < lv ? '█' : '░');
            recLevel.setText(sb.toString());
        } else if (recLevel.length() > 0) recLevel.setText("");
    }
}
