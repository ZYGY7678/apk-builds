package com.keyplayer.app.ui.widget;

import android.content.Context;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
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
 * שלב 9: חלון הקלדת טקסט קצר (שם רשימה). שדה אחד עם פוקוס.
 *
 * מקשים: ספרות, מחיקה, חצים שמאלה/ימינה והקלדה רגילה מגיעים לשדה עצמו (KeyDispatcher מעביר אותם למערכת
 * כל עוד חלון הקלדה פתוח). OK או מקש רך שמאלי = אישור. Back (מקש רך ימני) = ביטול. ↑↓ נבלעים ב-KeyDispatcher
 * כדי שהפוקוס לא יברח מהשדה. הפוקוס של המסך שמאחור חוזר אליו ב-MainActivity.
 */
public class TextPrompt extends FrameLayout implements Overlay {
    public interface Listener {
        /** הטקסט אחרי trim (יכול להיות ריק; הבעלים מחליט מה לעשות). */
        void onResult(String text);

        void onCancel();
    }

    private static final int MAX_LEN = 60;

    private final EditText edit;
    private final Listener listener;
    private boolean dismissed = false;

    public static TextPrompt show(ViewGroup host, String title, String initial, String hint, Listener l) {
        TextPrompt p = new TextPrompt(host.getContext(), title, initial, hint, l);
        host.addView(p, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        p.edit.requestFocus();
        return p;
    }

    private TextPrompt(Context c, String title, String initial, String hint, Listener l) {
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
        edit.setId(View.generateViewId());
        edit.setHint(hint);
        edit.setHintTextColor(Theme.dim);
        edit.setTextColor(Theme.text);
        edit.setTextSize(16);
        edit.setSingleLine(true);
        edit.setInputType(InputType.TYPE_CLASS_TEXT);
        edit.setImeOptions(EditorInfo.IME_ACTION_DONE);
        edit.setFilters(new InputFilter[]{new InputFilter.LengthFilter(MAX_LEN)});
        edit.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        edit.setPadding(Dp.px(12), Dp.px(4), Dp.px(12), Dp.px(4));
        edit.setBackground(Theme.focusBackground());
        // הפוקוס לא יוצא מהשדה (גם לא בקצה הטקסט)
        edit.setNextFocusLeftId(edit.getId());
        edit.setNextFocusRightId(edit.getId());
        edit.setNextFocusUpId(edit.getId());
        edit.setNextFocusDownId(edit.getId());
        edit.setNextFocusForwardId(edit.getId());
        if (initial != null && initial.length() > 0) {
            edit.setText(initial);
            edit.setSelection(edit.getText().length());
        }
        edit.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int actionId, android.view.KeyEvent e) {
                confirm();
                return true;
            }
        });
        card.addView(edit, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Dp.px(44)));

        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER);
        clp.setMargins(Dp.px(8), Dp.px(8), Dp.px(8), Dp.px(8));
        addView(card, clp);
    }

    /** OK ו-Back בלבד מגיעים לכאן (שאר המקשים הולכים לשדה). */
    @Override
    public void onAction(KeyAction a) {
        switch (a) {
            case OK:
            case OPTIONS:
                confirm();
                break;
            case BACK:
                cancel();
                break;
            default:
                break;
        }
    }

    private void confirm() {
        if (dismissed) return;
        String text = edit.getText().toString().trim();
        close();
        listener.onResult(text);
    }

    private void cancel() {
        if (dismissed) return;
        close();
        listener.onCancel();
    }

    private void close() {
        dismissed = true;
        try {
            InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(edit.getWindowToken(), 0);
        } catch (RuntimeException ignored) {
        }
        ViewParent p = getParent();
        if (p instanceof ViewGroup) ((ViewGroup) p).removeView(this);
    }
}
