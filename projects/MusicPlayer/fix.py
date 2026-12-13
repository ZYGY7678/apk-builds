with open('/home/claude/MusicPlayer/app/src/main/java/com/musicplayer/MainActivity.java', 'r') as f:
    content = f.read()

# Fix moveSelection - use smoothScrollToPosition only, avoid setSelection and notifyDataSetChanged together
old = '''    private void moveSelection(int delta) {
        if (filteredNames.isEmpty()) return;
        selectedListIndex = (selectedListIndex + delta + filteredNames.size()) % filteredNames.size();
        adapter.setSelectedIndex(selectedListIndex);
        // גלילה חלקה שמראה את הפריט הנבחר בלי לקפץ
        int first = lvSongs.getFirstVisiblePosition();
        int last  = lvSongs.getLastVisiblePosition();
        if (selectedListIndex < first) {
            lvSongs.setSelection(selectedListIndex);
        } else if (selectedListIndex >= last) {
            lvSongs.setSelection(selectedListIndex - (last - first) + 1);
        }
        // וודא הדגשה
        adapter.notifyDataSetChanged();
    }'''

new = '''    private void moveSelection(int delta) {
        if (filteredNames.isEmpty()) return;
        selectedListIndex = (selectedListIndex + delta + filteredNames.size()) % filteredNames.size();
        // עדכן רק את השורות הרלוונטיות בלי לאפס גלילה
        adapter.setSelectedIndex(selectedListIndex);
        // גלול רק אם הפריט מחוץ לתצוגה
        int first = lvSongs.getFirstVisiblePosition();
        int last  = lvSongs.getLastVisiblePosition();
        if (last == -1) last = first;
        if (selectedListIndex < first) {
            lvSongs.smoothScrollToPosition(selectedListIndex);
        } else if (selectedListIndex > last) {
            lvSongs.smoothScrollToPosition(selectedListIndex);
        }
        // רענן ישירות את השורה הנוכחית בלי notifyDataSetChanged
        int visibleOffset = selectedListIndex - first;
        if (visibleOffset >= 0 && visibleOffset < lvSongs.getChildCount()) {
            View child = lvSongs.getChildAt(visibleOffset);
            if (child != null) child.setBackgroundColor(0xFF1565C0);
        }
    }'''

content = content.replace(old, new)

# Add View import if not present
if 'import android.view.View;' not in content:
    content = content.replace('import android.view.KeyEvent;', 'import android.view.KeyEvent;\nimport android.view.View;')

with open('/home/claude/MusicPlayer/app/src/main/java/com/musicplayer/MainActivity.java', 'w') as f:
    f.write(content)
print("Done")