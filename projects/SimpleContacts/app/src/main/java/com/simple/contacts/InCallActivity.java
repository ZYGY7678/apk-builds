package com.simple.contacts;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentUris;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.provider.ContactsContract.Contacts;
import android.telephony.PhoneStateListener;
import android.telephony.TelephonyManager;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.view.animation.AnimationSet;
import android.view.animation.LinearInterpolator;
import android.view.animation.ScaleAnimation;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Locale;

/** מסך שיחה מלא ומעוצב: מופיע מעל מסך המערכת, גם במסך נעול. */
public class InCallActivity extends Activity {

    static final String EXTRA_NUMBER = "number";
    static final String EXTRA_RINGING = "ringing";
    static final String EXTRA_PREVIEW = "preview";

    private final Handler handler = new Handler();
    private TelephonyManager tm;
    private PhoneStateListener listener;
    private AudioManager audio;

    private TextView status, nameView, numberView, avatar, timerView, btnMute, btnSpeaker, display, btnMiddle;
    private TextView btnMenu, btnAnswer, btnEnd;
    private View ring1, ring2, dot;
    private final StringBuilder typed = new StringBuilder();
    private ToneGenerator tone;
    private long contactId;

    private String number;
    private boolean ringing;
    private boolean ended;
    private boolean preview;
    private long connectedAt;
    private Prefs.Theme theme;

    private final Runnable timer = new Runnable() {
        @Override
        public void run() {
            if (ended || connectedAt == 0) return;
            long s = (SystemClock.elapsedRealtime() - connectedAt) / 1000;
            timerView.setText(s >= 3600
                    ? String.format(Locale.US, "%d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60)
                    : String.format(Locale.US, "%02d:%02d", s / 60, s % 60));
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        int flags = WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD;
        if (Prefs.on(this, Prefs.KEEP_ON)) flags |= WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON;
        getWindow().addFlags(flags);
        setContentView(R.layout.activity_incall);

        preview = getIntent().getBooleanExtra(EXTRA_PREVIEW, false);
        theme = Prefs.theme(this);
        audio = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        status = (TextView) findViewById(R.id.status);
        nameView = (TextView) findViewById(R.id.name);
        numberView = (TextView) findViewById(R.id.number);
        avatar = (TextView) findViewById(R.id.avatar);
        timerView = (TextView) findViewById(R.id.timer);
        btnMute = (TextView) findViewById(R.id.btn_mute);
        btnSpeaker = (TextView) findViewById(R.id.btn_speaker);
        btnAnswer = (TextView) findViewById(R.id.btn_answer);
        btnEnd = (TextView) findViewById(R.id.btn_end);
        btnMenu = (TextView) findViewById(R.id.btn_menu);
        btnMiddle = (TextView) findViewById(R.id.btn_middle);
        display = (TextView) findViewById(R.id.display);
        ring1 = findViewById(R.id.ring1);
        ring2 = findViewById(R.id.ring2);
        dot = findViewById(R.id.dot);

        applyStyle();

        btnMute.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean m = !audio.isMicrophoneMute();
                audio.setMicrophoneMute(m);
                btnMute.setSelected(m);
                btnMute.setText(m ? R.string.muted : R.string.mute);
            }
        });
        btnSpeaker.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean on = !audio.isSpeakerphoneOn();
                audio.setSpeakerphoneOn(on);
                btnSpeaker.setSelected(on);
                btnSpeaker.setText(on ? R.string.speaker_on : R.string.speaker);
            }
        });
        btnAnswer.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (preview) handleState(TelephonyManager.CALL_STATE_OFFHOOK);
                else CallControl.answer(InCallActivity.this);
            }
        });
        btnEnd.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { hangUp(); }
        });
        btnMenu.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showMenu(); }
        });
        btnMiddle.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (ringing) sendMessage(); else backspace();
            }
        });
        btnMiddle.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                if (ringing) return false;
                clearDisplay();
                return true;
            }
        });

        if (Prefs.on(this, Prefs.RINGS)) {
            ring1.startAnimation(ring(0));
            ring2.startAnimation(ring(650));
        } else {
            ring1.setVisibility(View.GONE);
            ring2.setVisibility(View.GONE);
        }
        AlphaAnimation pulse = new AlphaAnimation(1f, 0.2f);
        pulse.setDuration(800);
        pulse.setRepeatMode(Animation.REVERSE);
        pulse.setRepeatCount(Animation.INFINITE);
        dot.startAnimation(pulse);

        applyIntent(getIntent());
        updateDisplay();

        if (!preview) {
            tm = (TelephonyManager) getSystemService(Context.TELEPHONY_SERVICE);
            listener = new PhoneStateListener() {
                @Override
                public void onCallStateChanged(int state, String incomingNumber) {
                    handleState(state);
                }
            };
            tm.listen(listener, PhoneStateListener.LISTEN_CALL_STATE);
        }
    }

    // ---------------- עיצוב ----------------
    private void applyStyle() {
        final Context c = this;
        View root = findViewById(R.id.root);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] { theme.top, theme.bottom }));

        boolean decor = Prefs.on(c, Prefs.DECOR);
        View d1 = findViewById(R.id.decor1);
        View d2 = findViewById(R.id.decor2);
        d1.setVisibility(decor ? View.VISIBLE : View.GONE);
        d2.setVisibility(decor ? View.VISIBLE : View.GONE);
        d1.setBackground(oval((theme.accent & 0x00FFFFFF) | 0x26000000, 0));
        d2.setBackground(oval((theme.accent & 0x00FFFFFF) | 0x18000000, 0));

        findViewById(R.id.chip).setBackground(Prefs.shape(0x33FFFFFF, Prefs.dp(c, 20), 0, 0));
        dot.setBackground(oval(theme.accent, 0));
        ring1.setBackground(oval(0x00000000, theme.accent));
        ring2.setBackground(oval(0x00000000, theme.accent));
        ring1.getBackground().setAlpha(200);
        ring2.getBackground().setAlpha(200);

        // גודל תמונה
        int a = Prefs.dp(c, Prefs.get(c, Prefs.AVATAR_SIZE));
        View frame = findViewById(R.id.avatar_frame);
        ViewGroup.LayoutParams fp = frame.getLayoutParams();
        fp.width = fp.height = (int) (a * 1.45f);
        frame.setLayoutParams(fp);
        for (View v : new View[] { avatar, ring1, ring2 }) {
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) v.getLayoutParams();
            lp.width = lp.height = a;
            v.setLayoutParams(lp);
        }
        avatar.setTextSize(a / c.getResources().getDisplayMetrics().density * 0.42f);

        nameView.setTextSize(Prefs.get(c, Prefs.NAME_SIZE));
        numberView.setVisibility(Prefs.on(c, Prefs.SHOW_NUMBER) ? View.VISIBLE : View.GONE);
        timerView.setTextSize(Prefs.on(c, Prefs.BIG_TIMER) ? 40 : 22);
        timerView.setTextColor(theme.accent);

        Prefs.styleDisplay(c, display);

        // כפתורים
        int padV = Prefs.dp(c, new int[] { 11, 16, 22 }[Prefs.get(c, Prefs.BTN_SIZE) % 3]);
        int padH = Prefs.dp(c, 8);
        ColorStateList toggleText = new ColorStateList(
                new int[][] { new int[] { android.R.attr.state_selected }, new int[] {} },
                new int[] { 0xFF0B1220, 0xFFFFFFFF });
        for (TextView t : new TextView[] { btnMenu, btnMute, btnSpeaker, btnMiddle }) {
            t.setBackground(Prefs.glass(c, theme, 22));
            t.setPadding(padH, padV, padH, padV);
            t.setTextColor(toggleText);
        }
        btnEnd.setBackground(Prefs.solid(c, 0xFFE53935, 0xFFB71C1C, 22));
        btnAnswer.setBackground(Prefs.solid(c, 0xFF00C853, 0xFF00963F, 22));
        btnEnd.setPadding(padH, padV + Prefs.dp(c, 2), padH, padV + Prefs.dp(c, 2));
        btnAnswer.setPadding(padH, padV + Prefs.dp(c, 2), padH, padV + Prefs.dp(c, 2));
    }

    private static GradientDrawable oval(int fill, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(fill);
        if (stroke != 0) g.setStroke(6, stroke);
        return g;
    }

    // ---------------- מצב השיחה ----------------
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        applyIntent(intent);
    }

    private void applyIntent(Intent intent) {
        number = intent.getStringExtra(EXTRA_NUMBER);
        ringing = intent.getBooleanExtra(EXTRA_RINGING, false);
        showIdentity();
        showRinging(ringing);
        if (ringing) status.setText(R.string.incall_ringing);
        else if (connectedAt == 0) status.setText(R.string.incall_dialing);
        if (preview && !ringing && connectedAt == 0) handleState(TelephonyManager.CALL_STATE_OFFHOOK);
    }

    private void showIdentity() {
        boolean hidden = CallLogAdapter.isHidden(number);
        ContactLookup.Info info;
        if (preview) info = new ContactLookup.Info(0, "דנה כהן", null);
        else info = hidden ? ContactLookup.NONE : ContactLookup.find(this, number);
        contactId = info.id;
        String shown = info.name != null ? info.name
                : hidden ? getString(R.string.private_number) : number;
        nameView.setText(shown);
        numberView.setText(info.name != null && !hidden ? number : "");

        String photo = null;
        if (info.id > 0) {
            Cursor c = getContentResolver().query(
                    ContentUris.withAppendedId(Contacts.CONTENT_URI, info.id),
                    new String[] { Contacts.PHOTO_URI }, null, null, null);
            try {
                if (c != null && c.moveToFirst()) photo = c.getString(0);
            } finally {
                if (c != null) c.close();
            }
        }
        Avatar.bind(avatar, shown, photo, 256, Prefs.get(this, Prefs.AVATAR_SHAPE) == 1);
    }

    private void showRinging(boolean r) {
        btnAnswer.setVisibility(r ? View.VISIBLE : View.INVISIBLE);
        updateMiddle();
        if (r) btnAnswer.requestFocus();
    }

    private void handleState(int state) {
        if (ended) return;
        if (state == TelephonyManager.CALL_STATE_RINGING) {
            ringing = true;
            showRinging(true);
            status.setText(R.string.incall_ringing);
        } else if (state == TelephonyManager.CALL_STATE_OFFHOOK) {
            boolean wasRinging = ringing;
            ringing = false;
            btnAnswer.setVisibility(View.INVISIBLE);
            updateMiddle();
            status.setText(R.string.incall_connected);
            if (connectedAt == 0) connectedAt = SystemClock.elapsedRealtime();
            timerView.setVisibility(View.VISIBLE);
            handler.removeCallbacks(timer);
            handler.post(timer);
            if (wasRinging || getCurrentFocus() == null) btnSpeaker.requestFocus();
        } else if (state == TelephonyManager.CALL_STATE_IDLE) {
            endScreen();
        }
    }

    private void endScreen() {
        ended = true;
        handler.removeCallbacks(timer);
        status.setText(R.string.incall_ended);
        dot.clearAnimation();
        handler.postDelayed(new Runnable() {
            @Override public void run() { finish(); }
        }, 900);
    }

    private void hangUp() {
        if (preview) {
            finish();
            return;
        }
        if (!CallControl.endCall(this)) {
            Toast.makeText(this, R.string.end_failed, Toast.LENGTH_LONG).show();
        }
    }

    // ---------------- הצג וכפתורים ----------------
    /** לפני מענה: כפתור אמצע = כתיבת הודעה. אחרי מענה: מחיקת ספרה מההצג. */
    private void updateMiddle() {
        btnMiddle.setText(ringing ? R.string.message : R.string.backspace);
    }

    private void sendMessage() {
        if (preview || number == null || CallLogAdapter.isHidden(number)) {
            Toast.makeText(this, R.string.cant_do, Toast.LENGTH_SHORT).show();
            return;
        }
        CallGuard.suspended = true;   // שלא יחזיר אותנו בכוח מעל אפליקציית ההודעות
        Actions.sms(this, number);
    }

    private void pressDigit(String d) {
        typed.append(d);
        if (Prefs.on(this, Prefs.KEY_TONE)) playTone(d);
        if (!preview && Prefs.on(this, Prefs.SEND_DTMF)) CallControl.sendDtmf(this, d.charAt(0));
        updateDisplay();
    }

    private void backspace() {
        if (typed.length() > 0) {
            typed.setLength(typed.length() - 1);
            updateDisplay();
        }
    }

    private void clearDisplay() {
        typed.setLength(0);
        updateDisplay();
    }

    private void updateDisplay() {
        String t = typed.toString();
        display.setText(t);
        display.setTextSize(Prefs.displaySize(this, t.length()));
    }

    private void playTone(String val) {
        char ch = val.charAt(0);
        int code;
        if (ch >= '0' && ch <= '9') code = ToneGenerator.TONE_DTMF_0 + (ch - '0');
        else if (ch == '*') code = ToneGenerator.TONE_DTMF_S;
        else if (ch == '#') code = ToneGenerator.TONE_DTMF_P;
        else return;
        try {
            if (tone == null) tone = new ToneGenerator(AudioManager.STREAM_DTMF, 70);
            tone.startTone(code, 120);
        } catch (Exception ignored) {
            // בלי צליל
        }
    }

    private static String digitFor(int keyCode) {
        if (keyCode >= KeyEvent.KEYCODE_0 && keyCode <= KeyEvent.KEYCODE_9) {
            return String.valueOf((char) ('0' + (keyCode - KeyEvent.KEYCODE_0)));
        }
        if (keyCode == KeyEvent.KEYCODE_STAR) return "*";
        if (keyCode == KeyEvent.KEYCODE_POUND) return "#";
        return null;
    }

    /** תפריט אפשרויות: הוספת שיחה, מסך הבית, הגדרות ועוד. */
    private void showMenu() {
        final ArrayList<String> labels = new ArrayList<String>();
        final ArrayList<Integer> ids = new ArrayList<Integer>();
        labels.add(getString(R.string.opt_add_call));   ids.add(0);
        labels.add(getString(R.string.opt_home));       ids.add(1);
        labels.add(getString(R.string.opt_clear));      ids.add(2);
        boolean known = number != null && !CallLogAdapter.isHidden(number);
        if (contactId > 0) {
            labels.add(getString(R.string.opt_contact_open)); ids.add(3);
        } else if (known) {
            labels.add(getString(R.string.opt_contact_add));  ids.add(4);
        }
        labels.add(getString(R.string.settings_title)); ids.add(6);
        labels.add(getString(R.string.opt_system));     ids.add(5);

        new AlertDialog.Builder(this)
                .setItems(labels.toArray(new String[labels.size()]), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        runOption(ids.get(which));
                    }
                })
                .show();
    }

    private void runOption(int id) {
        try {
            switch (id) {
                case 0:   // הוספת שיחה: פותח את החייגן שלנו; החיוג מחזיק את השיחה הנוכחית
                    startActivity(new Intent(this, DialerActivity.class));
                    break;
                case 1:   // מסך הבית: מפסיקים להחזיר בכוח עד סוף השיחה
                    CallGuard.suspended = true;
                    Intent home = new Intent(Intent.ACTION_MAIN);
                    home.addCategory(Intent.CATEGORY_HOME);
                    home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(home);
                    break;
                case 2:
                    clearDisplay();
                    break;
                case 3: {
                    Intent open = new Intent(this, ContactActivity.class);
                    open.setData(ContentUris.withAppendedId(Contacts.CONTENT_URI, contactId));
                    startActivity(open);
                    break;
                }
                case 4: {
                    Intent add = new Intent(this, EditContactActivity.class);
                    add.putExtra(EditContactActivity.EXTRA_PHONE, number);
                    startActivity(add);
                    break;
                }
                case 5:
                    if (preview) { finish(); break; }
                    CallGuard.suspended = true;
                    moveTaskToBack(true);
                    break;
                case 6:
                    startActivity(new Intent(this, SettingsActivity.class));
                    break;
                default:
                    break;
            }
        } catch (Exception e) {
            Toast.makeText(this, R.string.cant_do, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        CallGuard.suspended = false;   // חזרנו למסך: ההגנה חוזרת לפעול
        // אם שינו הגדרות, מציירים מחדש
        if (!ended) {
            theme = Prefs.theme(this);
            applyStyle();
            updateDisplay();
        }
    }

    private Animation ring(long offset) {
        ScaleAnimation scale = new ScaleAnimation(1f, 1.45f, 1f, 1.45f,
                Animation.RELATIVE_TO_SELF, 0.5f, Animation.RELATIVE_TO_SELF, 0.5f);
        scale.setDuration(1500);
        scale.setRepeatCount(Animation.INFINITE);
        scale.setStartOffset(offset);
        scale.setInterpolator(new LinearInterpolator());

        AlphaAnimation fade = new AlphaAnimation(0.9f, 0f);
        fade.setDuration(1500);
        fade.setRepeatCount(Animation.INFINITE);
        fade.setStartOffset(offset);
        fade.setInterpolator(new LinearInterpolator());

        AnimationSet set = new AnimationSet(false);
        set.addAnimation(scale);
        set.addAnimation(fade);
        return set;
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_CALL) {
            if (ringing) {
                if (preview) handleState(TelephonyManager.CALL_STATE_OFFHOOK);
                else CallControl.answer(this);
            }
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_ENDCALL) {
            hangUp();
            return true;
        }
        String digit = digitFor(keyCode);
        if (digit != null) {
            pressDigit(digit);
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DEL && !ringing) {
            backspace();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            showMenu();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public void onBackPressed() {
        if (preview) finish();
        // בשיחה אמיתית חזרה לא סוגרת את המסך; "מסך מערכת" בתפריט הוא דרך היציאה
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
        if (tone != null) tone.release();
        if (tm != null && listener != null) tm.listen(listener, PhoneStateListener.LISTEN_NONE);
        try {
            audio.setMicrophoneMute(false);
            audio.setSpeakerphoneOn(false);
        } catch (Exception ignored) {
            // לא קריטי
        }
    }
}