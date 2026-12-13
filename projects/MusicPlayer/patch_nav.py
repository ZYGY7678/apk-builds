with open('/home/claude/MusicPlayer/app/src/main/java/com/musicplayer/MainActivity.java', 'r') as f:
    content = f.read()

old_move = '''    private void moveSelection(int delta) {
        if (filteredNames.isEmpty()) return;
        selectedListIndex = (selectedListIndex + delta + filteredNames.size()) % filteredNames.size();
        adapter.setSelectedIndex(selectedListIndex);
        lvSongs.smoothScrollToPosition(selectedListIndex);
    }'''

new_move = '''    private void moveSelection(int delta) {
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

content = content.replace(old_move, new_move)

with open('/home/claude/MusicPlayer/app/src/main/java/com/musicplayer/MainActivity.java', 'w') as f:
    f.write(content)
print("Done")