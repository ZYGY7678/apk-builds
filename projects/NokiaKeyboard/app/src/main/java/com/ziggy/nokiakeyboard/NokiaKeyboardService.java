package com.ziggy.nokiakeyboard;

import android.content.Intent;
import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.util.Log;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

public class NokiaKeyboardService extends InputMethodService {

    private static final String TAG = "NokiaKB";

    // [0]=עברית [1]=אנגלית [2]=מספרים
    private static final String[][] LAYOUTS = {
        { " ", ".,?!-", "דהו", "אבג", "מםנן", "יכךל", "זחט", "רשת", "צץק", "סעפף" },
        { " ", ".,?!-", "abc", "def", "ghi",  "jkl",  "mno", "pqrs","tuv", "wxyz" },
        { "0", "1",     "2",   "3",   "4",    "5",    "6",   "7",   "8",   "9"    }
    };

    private static final String[][] BTN_LABELS = {
        { "0\n ", "1\n.,", "2\nדהו","3\nאבג","4\nמנ","5\nיכל","6\nזחט","7\nרשת","8\nצק","9\nסע" },
        { "0\n ", "1\n.,", "2\nabc","3\ndef","4\nghi","5\njkl","6\nmno","7\npqrs","8\ntuv","9\nwxyz" },
        { "0\n ", "1\n.,", "2\nABC","3\nDEF","4\nGHI","5\nJKL","6\nMNO","7\nPQRS","8\nTUV","9\nWXYZ" },
        { "0",   "1",     "2",    "3",    "4",    "5",    "6",   "7",    "8",   "9"   }
    };

    private int     mLayoutIndex = 0;
    private boolean mCaps        = false;

    private static final long TAP_TIMEOUT = 1200;
    private int     mCachedDigit = 10;
    private int     mRotIndex    = 0;
    private boolean mRotMode     = false;
    private final Handler mRotResetHandler = new Handler();

    private static final long LONG_PRESS_MS = 600;
    private boolean mStarLong = false;
    private final Handler mLongPressHandler = new Handler();
    private final Runnable mStarLongRunnable = new Runnable() {
        @Override public void run() { mStarLong = true; openStarMenu(); }
    };

    private View     mKbView;
    private TextView mModeHint;
    private Button[] mDigitBtns = new Button[10];

    public static NokiaKeyboardService sInstance;

    @Override public void onCreate()  { super.onCreate();  sInstance = this; Log.d(TAG,"onCreate"); }
    @Override public void onDestroy() { super.onDestroy(); sInstance = null; Log.d(TAG,"onDestroy"); }

    @Override
    public View onCreateInputView() {
        Log.d(TAG, "onCreateInputView called, mLayoutIndex=" + mLayoutIndex);
        mKbView   = getLayoutInflater().inflate(R.layout.keyboard, null);
        mModeHint = (TextView) mKbView.findViewById(R.id.tv_mode_hint);
        setupKeys();
        updateUI();
        return mKbView;
    }

    @Override
    public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        Log.d(TAG, "onStartInputView, mLayoutIndex=" + mLayoutIndex);
        resetRotator();
        updateUI();
    }

    private void setupKeys() {
        int[] ids = { R.id.key_0,R.id.key_1,R.id.key_2,R.id.key_3,R.id.key_4,
                      R.id.key_5,R.id.key_6,R.id.key_7,R.id.key_8,R.id.key_9 };
        for (int i = 0; i < 10; i++) {
            final int d = i;
            mDigitBtns[i] = (Button) mKbView.findViewById(ids[i]);
            if (mDigitBtns[i] != null) {
                mDigitBtns[i].setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        Log.d(TAG, "digit " + d + " clicked, layoutIndex=" + mLayoutIndex);
                        handleInput(d, false, false);
                    }
                });
                mDigitBtns[i].setOnLongClickListener(new View.OnLongClickListener() {
                    @Override public boolean onLongClick(View v) {
                        InputConnection ic = getCurrentInputConnection();
                        if (ic != null) {
                            ic.deleteSurroundingText(1, 0);
                            ic.commitText(String.valueOf(d), 1);
                        }
                        resetRotator();
                        return true;
                    }
                });
            }
        }

        Button star = (Button) mKbView.findViewById(R.id.key_star);
        if (star != null) {
            star.setOnTouchListener(new View.OnTouchListener() {
                @Override public boolean onTouch(View v, MotionEvent e) {
                    if (e.getAction() == MotionEvent.ACTION_DOWN) {
                        mStarLong = false;
                        mLongPressHandler.postDelayed(mStarLongRunnable, LONG_PRESS_MS);
                    } else if (e.getAction() == MotionEvent.ACTION_UP) {
                        mLongPressHandler.removeCallbacks(mStarLongRunnable);
                        if (!mStarLong) handleInput(0, true, false);
                    } else if (e.getAction() == MotionEvent.ACTION_CANCEL) {
                        mLongPressHandler.removeCallbacks(mStarLongRunnable);
                    }
                    return true;
                }
            });
        }

        Button hash = (Button) mKbView.findViewById(R.id.key_hash);
        if (hash != null) {
            Log.d(TAG, "hash button found, setting listener");
            hash.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Log.d(TAG, "# clicked! mLayoutIndex before=" + mLayoutIndex);
                    handleInput(0, false, true);
                    Log.d(TAG, "# clicked! mLayoutIndex after=" + mLayoutIndex);
                }
            });
        } else {
            Log.e(TAG, "HASH BUTTON NOT FOUND IN LAYOUT!");
        }

        Button del = (Button) mKbView.findViewById(R.id.key_delete);
        if (del != null) {
            del.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    resetRotator();
                    InputConnection ic = getCurrentInputConnection();
                    if (ic != null) ic.deleteSurroundingText(1, 0);
                }
            });
            del.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    resetRotator();
                    InputConnection ic = getCurrentInputConnection();
                    if (ic != null) {
                        CharSequence txt = ic.getTextBeforeCursor(50, 0);
                        if (txt != null && txt.length() > 0) {
                            int count = 0;
                            for (int i = txt.length()-1; i >= 0; i--) {
                                if (txt.charAt(i) == ' ' && count > 0) break;
                                count++;
                            }
                            if (count > 0) ic.deleteSurroundingText(count, 0);
                        }
                    }
                    return true;
                }
            });
        }

        Button space = (Button) mKbView.findViewById(R.id.key_space);
        if (space != null) {
            space.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    resetRotator();
                    InputConnection ic = getCurrentInputConnection();
                    if (ic != null) ic.commitText(" ", 1);
                }
            });
        }

        Button enter = (Button) mKbView.findViewById(R.id.key_enter);
        if (enter != null) {
            enter.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    resetRotator();
                    InputConnection ic = getCurrentInputConnection();
                    if (ic != null) {
                        ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER));
                        ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,   KeyEvent.KEYCODE_ENTER));
                    }
                }
            });
        }
    }

    private void handleInput(int digit, boolean star, boolean pound) {
        // # = החלף שפה
        if (pound) {
            mLayoutIndex = (mLayoutIndex + 1) % 3;
            mCaps = false;
            resetRotator();
            String[] modes = {"עברית","English","123"};
            Toast.makeText(this, modes[mLayoutIndex], Toast.LENGTH_SHORT).show();
            updateUI();
            return;
        }

        // * = caps (באנגלית בלבד)
        if (star) {
            if (mLayoutIndex == 1) { mCaps = !mCaps; updateUI(); }
            return;
        }

        // מספרים
        if (mLayoutIndex == 2) {
            InputConnection ic = getCurrentInputConnection();
            if (ic != null) ic.commitText(String.valueOf(digit), 1);
            return;
        }

        // multi-tap
        String sel = LAYOUTS[mLayoutIndex][digit];
        mRotResetHandler.removeCallbacksAndMessages(null);

        if (digit != mCachedDigit) {
            resetRotator();
            mCachedDigit = digit;
        } else {
            mRotMode = true;
            mRotIndex = (mRotIndex + 1) % sel.length();
        }

        final int ri = mRotIndex;
        mRotResetHandler.postDelayed(new Runnable() {
            @Override public void run() { resetRotator(); }
        }, TAP_TIMEOUT);

        String ch = String.valueOf(sel.charAt(ri));
        if (mRotMode) {
            InputConnection ic = getCurrentInputConnection();
            if (ic != null) ic.deleteSurroundingText(1, 0);
        }
        if (mCaps && mLayoutIndex == 1) ch = ch.toUpperCase();

        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.commitText(ch, 1);
    }

    private void resetRotator() {
        mRotIndex    = 0;
        mRotMode     = false;
        mCachedDigit = 10;
        mRotResetHandler.removeCallbacksAndMessages(null);
    }

    private void updateUI() {
        if (mModeHint != null) {
            switch (mLayoutIndex) {
                case 0: mModeHint.setText("עב"); break;
                case 1: mModeHint.setText(mCaps ? "EN" : "en"); break;
                case 2: mModeHint.setText("123"); break;
            }
        }
        String[] labels = mLayoutIndex == 0 ? BTN_LABELS[0]
                        : mLayoutIndex == 1 ? (mCaps ? BTN_LABELS[2] : BTN_LABELS[1])
                        : BTN_LABELS[3];
        for (int i = 0; i < 10; i++) {
            if (mDigitBtns[i] != null) mDigitBtns[i].setText(labels[i]);
        }
    }

    private void openStarMenu() {
        resetRotator();
        Intent intent = new Intent(this, StarMenuActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
    }

    public void insertEmoji(String text) {
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.commitText(text, 1);
    }
}