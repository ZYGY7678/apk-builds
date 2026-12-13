with open('/home/claude/MusicPlayer/app/src/main/java/com/musicplayer/FavoritesActivity.java', 'r') as f:
    content = f.read()

old_down = '''                case KeyEvent.KEYCODE_DPAD_DOWN:
                    if (!favPaths.isEmpty()) {
                        selectedIndex = (selectedIndex + 1) % favPaths.size();
                        adapter.notifyDataSetChanged();
                        lv.smoothScrollToPosition(selectedIndex);
                    }
                    return true;
                case KeyEvent.KEYCODE_DPAD_UP:
                    if (!favPaths.isEmpty()) {
                        selectedIndex = (selectedIndex - 1 + favPaths.size()) % favPaths.size();
                        adapter.notifyDataSetChanged();
                        lv.smoothScrollToPosition(selectedIndex);
                    }
                    return true;'''

new_down = '''                case KeyEvent.KEYCODE_DPAD_DOWN:
                    if (!favPaths.isEmpty()) {
                        selectedIndex = (selectedIndex + 1) % favPaths.size();
                        scrollToSelected();
                    }
                    return true;
                case KeyEvent.KEYCODE_DPAD_UP:
                    if (!favPaths.isEmpty()) {
                        selectedIndex = (selectedIndex - 1 + favPaths.size()) % favPaths.size();
                        scrollToSelected();
                    }
                    return true;'''

content = content.replace(old_down, new_down)

# Add scrollToSelected method before onDestroy
old_destroy = '''    @Override
    protected void onDestroy() {'''

new_scroll = '''    private void scrollToSelected() {
        adapter.notifyDataSetChanged();
        int first = lv.getFirstVisiblePosition();
        int last  = lv.getLastVisiblePosition();
        if (selectedIndex < first) {
            lv.setSelection(selectedIndex);
        } else if (selectedIndex >= last) {
            lv.setSelection(selectedIndex - (last - first) + 1);
        }
    }

    @Override
    protected void onDestroy() {'''

content = content.replace(old_destroy, new_scroll)

with open('/home/claude/MusicPlayer/app/src/main/java/com/musicplayer/FavoritesActivity.java', 'w') as f:
    f.write(content)
print("Done")