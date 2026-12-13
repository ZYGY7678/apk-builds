with open('/home/claude/MusicPlayer/app/src/main/java/com/musicplayer/SettingsActivity.java', 'r') as f:
    content = f.read()

old_refresh = '''    private void refreshUI() {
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
    }'''

new_refresh = '''    private void refreshUI() {
        // שורת זמן קפיצה
        tvJumpLabel.setBackgroundColor(focusRow == 0 ? 0xFF1565C0 : 0xFF16213e);
        tvJumpLabel.setText((focusRow == 0 ? "▶ " : "   ") + "⏩ שניות קפיצה (4/6): " + etJump.getText());
        etJump.setBackgroundColor(focusRow == 0 ? 0xFF1a3a6e : 0xFF0f3460);

        // שורת צבע — מראה את הצבע הנוכחי בברור
        String colorBlock = "  ██  ";  // בלוק שיוצבע ע"י הרקע
        tvColorLabel.setBackgroundColor(focusRow == 1 ? 0xFF1565C0 : 0xFF16213e);
        tvColorLabel.setText(
            (focusRow == 1 ? "▶ " : "   ") +
            "🎨 צבע: ◀  " + COLOR_NAMES[selectedColorIdx] + "  ▶"
        );
        // הצג את הצבע הנבחר ברקע של ה-preview
        tvPreview.setBackgroundColor(0xFF0f3460);
        tvPreview.setTextColor(selectedColor);
        tvPreview.setTextSize(selectedFontSize);
        // בנה שורת צבעים טקסטואלית עם סמן
        StringBuilder colorLine = new StringBuilder();
        for (int i = 0; i < COLOR_NAMES.length; i++) {
            if (i == selectedColorIdx) colorLine.append("[").append(COLOR_NAMES[i]).append("]  ");
            else colorLine.append(COLOR_NAMES[i]).append("  ");
        }
        tvPreview.setText("צבע נבחר: " + COLOR_NAMES[selectedColorIdx] + "\n" +
                          colorLine.toString().trim() + "\n\n" +
                          "🎵 שיר לדוגמה — Artist (" + selectedFontSize + "sp)");

        // שורת גופן — מראה את הנבחר בסוגריים מרובעים
        StringBuilder fontLine = new StringBuilder();
        for (int i = 0; i < FONT_NAMES.length; i++) {
            if (i == selectedFontIdx) fontLine.append("[").append(FONT_NAMES[i]).append("]  ");
            else fontLine.append(FONT_NAMES[i]).append("  ");
        }
        tvFontLabel.setBackgroundColor(focusRow == 2 ? 0xFF1565C0 : 0xFF16213e);
        tvFontLabel.setText(
            (focusRow == 2 ? "▶ " : "   ") +
            "🔤 גופן: ◀  " + FONT_NAMES[selectedFontIdx] + "  ▶\n   " + fontLine.toString().trim()
        );

        // כפתור שמור
        btnSave.setBackgroundColor(focusRow == 3 ? 0xFFff6b6b : 0xFFe94560);
        btnSave.setText(focusRow == 3 ? "▶  💾 שמור הגדרות  ◀" : "    💾 שמור הגדרות");
    }'''

content = content.replace(old_refresh, new_refresh)

with open('/home/claude/MusicPlayer/app/src/main/java/com/musicplayer/SettingsActivity.java', 'w') as f:
    f.write(content)
print("Done")