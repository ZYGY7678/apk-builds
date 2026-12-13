with open('/home/claude/MusicPlayer/app/src/main/java/com/musicplayer/FavoritesActivity.java', 'r') as f:
    content = f.read()

old = '''    private void scrollToSelected() {
        adapter.notifyDataSetChanged();
        int first = lv.getFirstVisiblePosition();
        int last  = lv.getLastVisiblePosition();
        if (selectedIndex < first) {
            lv.setSelection(selectedIndex);
        } else if (selectedIndex >= last) {
            lv.setSelection(selectedIndex - (last - first) + 1);
        }
    }'''

new = '''    private void scrollToSelected() {
        adapter.notifyDataSetChanged();
        int first = lv.getFirstVisiblePosition();
        int last  = lv.getLastVisiblePosition();
        if (selectedIndex < first || selectedIndex > last) {
            lv.setSelectionFromTop(selectedIndex, 0);
        }
    }'''

# Also add KEYCODE_MENU in FavoritesActivity
old_keys = '''                case KeyEvent.KEYCODE_DPAD_CENTER:
                case KeyEvent.KEYCODE_ENTER:
                    playAt(selectedIndex);
                    return true;'''

new_keys = '''                case KeyEvent.KEYCODE_DPAD_CENTER:
                case KeyEvent.KEYCODE_ENTER:
                    playAt(selectedIndex);
                    return true;
                case KeyEvent.KEYCODE_MENU:
                    startActivity(new Intent(FavoritesActivity.this, SettingsActivity.class));
                    return true;'''

content = content.replace(old, new)
content = content.replace(old_keys, new_keys)

with open('/home/claude/MusicPlayer/app/src/main/java/com/musicplayer/FavoritesActivity.java', 'w') as f:
    f.write(content)
print("Done")