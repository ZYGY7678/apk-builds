with open('/home/claude/MusicPlayer/app/src/main/java/com/musicplayer/MainActivity.java', 'r') as f:
    content = f.read()

# Fix 1: moveSelection - remove ALL scroll logic, just update highlight
old = '''    private void moveSelection(int delta) {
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

new = '''    private void moveSelection(int delta) {
        if (filteredNames.isEmpty()) return;
        selectedListIndex = (selectedListIndex + delta + filteredNames.size()) % filteredNames.size();
        adapter.setSelectedIndex(selectedListIndex);
        // גלול רק אם הפריט מחוץ לתחום הנראה - פעם אחת בלבד
        int first = lvSongs.getFirstVisiblePosition();
        int last  = lvSongs.getLastVisiblePosition();
        if (selectedListIndex < first || selectedListIndex > last) {
            lvSongs.setSelectionFromTop(selectedListIndex, 0);
        }
    }'''

content = content.replace(old, new)

# Fix 2: Add KEYCODE_MENU to open settings
old_media = '''                case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                case KeyEvent.KEYCODE_HEADSETHOOK:
                    if (bound) musicService.togglePlayPause();
                    return true;'''

new_media = '''                case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                case KeyEvent.KEYCODE_HEADSETHOOK:
                    if (bound) musicService.togglePlayPause();
                    return true;
                case KeyEvent.KEYCODE_MENU:
                    startActivity(new Intent(MainActivity.this, SettingsActivity.class));
                    return true;'''

content = content.replace(old_media, new_media)

with open('/home/claude/MusicPlayer/app/src/main/java/com/musicplayer/MainActivity.java', 'w') as f:
    f.write(content)
print("Done")