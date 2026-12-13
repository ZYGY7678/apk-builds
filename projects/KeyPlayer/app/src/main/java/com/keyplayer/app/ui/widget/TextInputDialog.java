package com.keyplayer.app.ui.widget;

import android.content.Context;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.keyplayer.app.ui.Theme;
import com.keyplayer.app.util.Dp;
import com.keyplayer.app.util.KeyAction;

/**
 * שלב 9: דיאלוג הקלדת שם (רשימה חדשה, שינוי שם). בזמן שהוא פתוח ספרות ואותיות מגיעות לשדה
 * (KeyDispatcher במצב הקלדה, ראו MainActivity.overlayTyping). OK (או Enter) מאשר, Back / אפשרויות סוגרים.
 * שם ריק לא מתקבל.
 */
public class TextInputDialog extends FrameLayout {
    public interface Listener {
        void onText(String text);
        void onDismiss();
    }

    private final EditText edit;
    private final Listener listener;
    private boolean dismissed = false;

    public static TextInputDialog show(ViewGroup host, String title, String initial, Listener l) {
        TextInputDialog d = new TextInputDialog(host.getContext(), title, initial, l);
        host.addView(d, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return d;
    }

    private TextInputDialog(Context c, String title, String initial, Listener l) {
        super(c);
        this.listener = l;
        setBackgroundColor(Theme.scrim);
        setClickable(true);

        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Theme.round(Theme.bg, 16));
        card.setPadding(Dp.px(8), Dp.px(8), Dp.px(8), Dp.px(8));

        TextView t = new TextView(c);
        t.setText(title);
        t.setTextColor(Theme.accent);
        t.setTextSize(15);
        t.setPadding(Dp.px(8), Dp.px(4), Dp.px(8), Dp.px(8));
        card.addView(t);

        edit = new EditText(c);
        edit.setText(initial == null ? "" : initial);
        edit.setTextColor(Theme.text);
        edit.setHintTextColor(Theme.dim);
        edit.setHint("הקלד שם");
        edit.setTextSize(16);
        edit.setSingleLine(true);
        edit.setInputType(InputType.TYPE_CLASS_TEXT);
        edit.setImeOptions(EditorInfo.IME_ACTION_DONE);
        edit.setFilters(new InputFilter[]{new InputFilter.LengthFilter(40)});
        edit.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        edit.setPadding(Dp.px(12), Dp.px(6), Dp.px(12), Dp.px(6));
        edit.setBackground(Theme.focusBackground());
        edit.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int actionId, KeyEvent e) {
                confirm();
                return true;
            }
        });
        // במצב הקלדה KeyDispatcher מעביר הכול למערכת, ולכן OK מטופל כאן ישירות (לחיצה חדשה בלבד)
        edit.setOnKeyListener(new OnKeyListener() {
            @Override public boolean onKey(android.view.View v, int keyCode, KeyEvent e) {
                if (keyCode != KeyEvent.KEYCODE_DPAD_CENTER && keyCode != KeyEvent.KEYCODE_ENTER) return false;
                if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) confirm();
                return true;
            }
        });
        card.addView(edit, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP);
        clp.setMargins(Dp.px(8), Dp.px(40), Dp.px(8), Dp.px(8));
        addView(card, clp);

        post(new Runnable() {
            @Override public void run() {
                edit.requestFocus();
                edit.setSelection(edit.getText().length());
                InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) imm.showSoftInput(edit, 0);
            }
        });
    }

    private void confirm() {
        if (dismissed) return;
        String text = edit.getText().toString().trim();
        if (text.length() == 0) return;
        dismiss();
        listener.onText(text);
    }

    /** מקשים שמגיעים דרך KeyDispatcher (Back, אפשרויות; OK רק אם לא במצב הקלדה). */
    public void onAction(KeyAction a) {
        switch (a) {
            case OK:
                confirm();
                break;
            case BACK:
            case OPTIONS:
                dismiss();
                break;
            default:
                break;
        }
    }

    public void dismiss() {
        if (dismissed) return;
        dismissed = true;
        InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(edit.getWindowToken(), 0);
        ViewParent p = getParent();
        if (p instanceof ViewGroup) ((ViewGroup) p).removeView(this);
        listener.onDismiss();
    }
}