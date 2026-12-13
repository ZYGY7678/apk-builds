package com.musicplayer;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class SettingsActivity extends Activity {

    // === הגדרות ===
    private int selectedColor    = 0xFFFFFFFF;
    private int selectedFontSize = 14;
    private int selectedColorIdx = 0;

    private static final int[] COLORS = {
        0xFFFFFFFF, 0xFFe94560, 0xFF00e5ff,
        0xFF69ff47, 0xFFffd700, 0xFFff8c00,
        0xFFda70d6, 0xFFaaaaaa,
    };
    private static final String[] COLOR_NAMES = {
        "לבן", "אדום", "כחול", "ירוק", "זהב", "כתום", "סגול", "אפור"
    };
    private static final int[] FONT_SIZES = { 12, 14, 18 };
    private static final String[] FONT_NAMES = { "קטן (12)", "בינוני (14)", "גדול (18)" };
    private int selectedFontIdx = 1;

    // === פוקוס / ניווט ===
    // FOCUS: 0=זמן קפיצה, 1=צבע, 2=גופן, 3=שמור
    private int focusRow = 0;
    private static final int ROWS = 4;

    // UI refs
    private TextView tvJumpLabel;
    private EditText etJump;
    private TextView tvColorLabel;
    private TextView tvFontLabel;
    private TextView tvPreview;
    private Button   btnSave;
    private ScrollView scroll;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        SharedPreferences prefs = getSharedPreferences("settings", MODE_PRIVATE);
        selectedColor    = prefs.getInt("text_color",   0xFFFFFFFF);
        selectedFontSize = prefs.getInt("font_size",    14);
        int jumpSecs     = prefs.getInt("jump_seconds", 10);

        // מצא אינדקסים
        for (int i = 0; i < COLORS.length; i++)
            if (COLORS[i] == selectedColor) { selectedColorIdx = i; break; }
        for (int i = 0; i < FONT_SIZES.length; i++)
            if (FONT_SIZES[i] == selectedFontSize) { selectedFontIdx = i; break; }

        // ── בנה ממשק ──
        scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xFF1a1a2e);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 32, 32, 48);
        scroll.addView(root);
        setContentView(scroll);

        // כותרת
        TextView title = new TextView(this);
        title.setText("⚙️ הגדרות");
        title.setTextSize(22);
        title.setTextColor(0xFFe94560);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 0, 0, 8);
        root.addView(title);

        // הנחיה
        TextView hint = new TextView(this);
        hint.setText("חצים = ניווט בין שורות  |  שמאל/ימין = שינוי ערך  |  חזרה = ביטול");
        hint.setTextSize(11);
        hint.setTextColor(0xFF888888);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, 0, 0, 24);
        root.addView(hint);

        // ── שורה 0: זמן קפיצה ──
        tvJumpLabel = makeRowLabel("⏩ שניות קפיצה (מקש 4 ו-6):");
        root.addView(tvJumpLabel);
        etJump = new EditText(this);
        etJump.setText(String.valueOf(jumpSecs));
        etJump.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        etJump.setTextColor(0xFFFFFFFF);
        etJump.setBackgroundColor(0xFF0f3460);
        etJump.setPadding(16, 12, 16, 12);
        etJump.setTextSize(18);
        etJump.setFocusable(false); // ניווט ידני
        root.addView(etJump);
        addSpace(root, 20);

        // ── שורה 1: צבע ──
        tvColorLabel = makeRowLabel("🎨 צבע: " + COLOR_NAMES[selectedColorIdx]);
        root.addView(tvColorLabel);
        tvPreview = new TextView(this);
        tvPreview.setPadding(16, 10, 16, 10);
        tvPreview.setGravity(Gravity.CENTER);
        tvPreview.setBackgroundColor(0xFF0f3460);
        root.addView(tvPreview);
        addSpace(root, 20);

        // ── שורה 2: גופן ──
        tvFontLabel = makeRowLabel("🔤 גופן: " + FONT_NAMES[selectedFontIdx]);
        root.addView(tvFontLabel);
        addSpace(root, 20);

        // ── שורה 3: שמור ──
        btnSave = new Button(this);
        btnSave.setText("💾  שמור הגדרות");
        btnSave.setTextColor(0xFFFFFFFF);
        btnSave.setTextSize(16);
        btnSave.setPadding(0, 16, 0, 16);
        root.addView(btnSave);

        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { save(); }
        });

        refreshUI();
    }

    // ── ניווט מקשים ──
    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() != KeyEvent.ACTION_DOWN)
            return super.dispatchKeyEvent(event);

        int kc = event.getKeyCode();

        switch (kc) {
            case KeyEvent.KEYCODE_DPAD_UP:
                focusRow = (focusRow - 1 + ROWS) % ROWS;
                refreshUI();
                return true;

            case KeyEvent.KEYCODE_DPAD_DOWN:
                focusRow = (focusRow + 1) % ROWS;
                refreshUI();
                return true;

            case KeyEvent.KEYCODE_DPAD_LEFT:
                changeValue(-1);
                return true;

            case KeyEvent.KEYCODE_DPAD_RIGHT:
                changeValue(1);
                return true;

            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
                if (focusRow == 3) save();
                else changeValue(1);
                return true;

            // ספרות — אם בשורת זמן קפיצה, הוסף ספרה
            case KeyEvent.KEYCODE_0: case KeyEvent.KEYCODE_1:
            case KeyEvent.KEYCODE_2: case KeyEvent.KEYCODE_3:
            case KeyEvent.KEYCODE_4: case KeyEvent.KEYCODE_5:
            case KeyEvent.KEYCODE_6: case KeyEvent.KEYCODE_7:
            case KeyEvent.KEYCODE_8: case KeyEvent.KEYCODE_9:
                if (focusRow == 0) {
                    int digit = kc - KeyEvent.KEYCODE_0;
                    String cur = etJump.getText().toString();
                    if (cur.length() < 4) etJump.setText(cur + digit);
                    return true;
                }
                return false;

            // מחק ספרה אחרונה בשורת זמן
            case KeyEvent.KEYCODE_DEL:
                if (focusRow == 0) {
                    String cur = etJump.getText().toString();
                    if (cur.length() > 0)
                        etJump.setText(cur.substring(0, cur.length() - 1));
                    return true;
                }
                return false;

            case KeyEvent.KEYCODE_BACK:
                finish();
                return true;
        }
        return super.dispatchKeyEvent(event);
    }

    private void changeValue(int dir) {
        switch (focusRow) {
            case 0: // זמן — +1/-1 שניות
                String cur = etJump.getText().toString();
                int val = 10;
                try { val = Integer.parseInt(cur); } catch (Exception e) {}
                val = Math.max(1, val + dir);
                etJump.setText(String.valueOf(val));
                break;

            case 1: // צבע
                selectedColorIdx = (selectedColorIdx + dir + COLORS.length) % COLORS.length;
                selectedColor = COLORS[selectedColorIdx];
                break;

            case 2: // גופן
                selectedFontIdx = (selectedFontIdx + dir + FONT_SIZES.length) % FONT_SIZES.length;
                selectedFontSize = FONT_SIZES[selectedFontIdx];
                break;

            case 3: // שמור — Enter שומר
                save();
                return;
        }
        refreshUI();
    }

    private void refreshUI() {
        // עדכן תוויות
        tvJumpLabel.setText("⏩ שניות קפיצה (מקש 4 ו-6):");
        tvColorLabel.setText("🎨 צבע: ◀  " + COLOR_NAMES[selectedColorIdx] + "  ▶");
        tvFontLabel.setText("🔤 גופן: ◀  " + FONT_NAMES[selectedFontIdx] + "  ▶");

        // הדגש שורה פעילה
        tvJumpLabel.setBackgroundColor(focusRow == 0 ? 0xFF1565C0 : 0xFF16213e);
        etJump.setBackgroundColor(focusRow == 0 ? 0xFF1a3a6e : 0xFF0f3460);
        tvColorLabel.setBackgroundColor(focusRow == 1 ? 0xFF1565C0 : 0xFF16213e);
        tvFontLabel.setBackgroundColor(focusRow == 2 ? 0xFF1565C0 : 0xFF16213e);
        btnSave.setBackgroundColor(focusRow == 3 ? 0xFFff6b6b : 0xFFe94560);

        // תצוגה מקדימה
        tvPreview.setTextColor(selectedColor);
        tvPreview.setTextSize(selectedFontSize);
        tvPreview.setText("🎵 שיר לדוגמה — Artist (" + selectedFontSize + "sp)");

        // גלול לשורה הפעילה
        scroll.post(new Runnable() {
            @Override public void run() {
                if (focusRow == 3) scroll.fullScroll(ScrollView.FOCUS_DOWN);
                else if (focusRow == 0) scroll.fullScroll(ScrollView.FOCUS_UP);
            }
        });
    }

    private void save() {
        String val = etJump.getText().toString().trim();
        int secs = 10;
        try { secs = Integer.parseInt(val); } catch (Exception e) {}
        getSharedPreferences("settings", MODE_PRIVATE).edit()
            .putInt("jump_seconds", secs)
            .putInt("text_color",   selectedColor)
            .putInt("font_size",    selectedFontSize)
            .apply();
        Toast.makeText(this,
            "✅ נשמר! קפיצה: " + secs + "ש׳ | גופן: " + selectedFontSize + "sp | צבע: " + COLOR_NAMES[selectedColorIdx],
            Toast.LENGTH_SHORT).show();
        finish();
    }

    private TextView makeRowLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(0xFFFFFFFF);
        tv.setTextSize(15);
        tv.setPadding(12, 14, 12, 14);
        tv.setBackgroundColor(0xFF16213e);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, 4);
        tv.setLayoutParams(lp);
        return tv;
    }

    private void addSpace(LinearLayout root, int dp) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp));
        root.addView(v);
    }
}