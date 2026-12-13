import re

with open('/home/claude/MusicPlayer/app/src/main/java/com/musicplayer/MainActivity.java', 'r') as f:
    content = f.read()

# 1. Add searchMode flag after selectedListIndex declaration
content = content.replace(
    'private int selectedListIndex = 0;   // highlighted row',
    'private int selectedListIndex = 0;   // highlighted row\n    private boolean searchMode = false;  // is search bar active'
)

# 2. Replace the dispatchKeyEvent method entirely
old_dispatch = '''    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            switch (event.getKeyCode()) {

                // 5 = עצור/הפעל
                case KeyEvent.KEYCODE_5:
                    if (bound) musicService.togglePlayPause();
                    return true;

                // 8 = הגבר שמע
                case KeyEvent.KEYCODE_8:
                    if (bound) musicService.adjustVolume(1);
                    showToast("עוצמה +");
                    return true;

                // 2 = הנמך שמע
                case KeyEvent.KEYCODE_2:
                    if (bound) musicService.adjustVolume(-1);
                    showToast("עוצמה -");
                    return true;

                // 1 = הוסף/הסר מועדפים
                case KeyEvent.KEYCODE_1:
                    toggleFavoriteCurrentSong();
                    return true;

                // 3 = פתח מועדפים
                case KeyEvent.KEYCODE_3:
                    startActivity(new Intent(this, FavoritesActivity.class));
                    return true;

                // 0 = פתח חיפוש (מיקוד ל-EditText)
                case KeyEvent.KEYCODE_0:
                    etSearch.requestFocus();
                    showToast("חיפוש");
                    return true;

                // * = חיפוש
                case KeyEvent.KEYCODE_STAR:
                    etSearch.requestFocus();
                    showToast("חיפוש");
                    return true;

                // 6 = קפיצה קדימה
                case KeyEvent.KEYCODE_6:
                    if (bound) {
                        int secs = getSharedPreferences("settings", MODE_PRIVATE).getInt("jump_seconds", 10);
                        musicService.seekBy(secs * 1000);
                        showToast("קדימה " + secs + " שניות");
                    }
                    return true;

                // 4 = קפיצה אחורה
                case KeyEvent.KEYCODE_4:
                    if (bound) {
                        int secs = getSharedPreferences("settings", MODE_PRIVATE).getInt("jump_seconds", 10);
                        musicService.seekBy(-secs * 1000);
                        showToast("אחורה " + secs + " שניות");
                    }
                    return true;

                // 9 = שיר הבא
                case KeyEvent.KEYCODE_9:
                    if (bound) {
                        musicService.setPlaylist(filteredPaths, filteredNames);
                        musicService.playNext();
                        showToast("שיר הבא ⏭");
                    }
                    return true;

                // 7 = שיר קודם
                case KeyEvent.KEYCODE_7:
                    if (bound) {
                        musicService.setPlaylist(filteredPaths, filteredNames);
                        musicService.playPrev();
                        showToast("שיר קודם ⏮");
                    }
                    return true;

                // חצים — ניווט ברשימה
                case KeyEvent.KEYCODE_DPAD_DOWN:
                    moveSelection(1);
                    return true;
                case KeyEvent.KEYCODE_DPAD_UP:
                    moveSelection(-1);
                    return true;
                case KeyEvent.KEYCODE_DPAD_CENTER:
                case KeyEvent.KEYCODE_ENTER:
                    playSongAt(selectedListIndex);
                    return true;

                // עוצמה פיזית
                case KeyEvent.KEYCODE_VOLUME_UP:
                    if (bound) musicService.adjustVolume(1);
                    return true;
                case KeyEvent.KEYCODE_VOLUME_DOWN:
                    if (bound) musicService.adjustVolume(-1);
                    return true;

                case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                case KeyEvent.KEYCODE_HEADSETHOOK:
                    if (bound) musicService.togglePlayPause();
                    return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }'''

new_dispatch = '''    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            int kc = event.getKeyCode();

            // אם מצב חיפוש פעיל — כל מקש חוץ מ-0 עובר לשדה החיפוש
            if (searchMode) {
                if (kc == KeyEvent.KEYCODE_0 || kc == KeyEvent.KEYCODE_STAR) {
                    // סגור חיפוש
                    searchMode = false;
                    etSearch.clearFocus();
                    etSearch.setText("");
                    lvSongs.requestFocus();
                    showToast("חיפוש בוטל");
                    return true;
                }
                // תן לשדה החיפוש לטפל בשאר המקשים
                return super.dispatchKeyEvent(event);
            }

            // מצב רגיל
            switch (kc) {
                case KeyEvent.KEYCODE_5:
                    if (bound) musicService.togglePlayPause();
                    return true;
                case KeyEvent.KEYCODE_8:
                    if (bound) musicService.adjustVolume(1);
                    showToast("עוצמה +");
                    return true;
                case KeyEvent.KEYCODE_2:
                    if (bound) musicService.adjustVolume(-1);
                    showToast("עוצמה -");
                    return true;
                case KeyEvent.KEYCODE_1:
                    toggleFavoriteCurrentSong();
                    return true;
                case KeyEvent.KEYCODE_3:
                    startActivity(new Intent(this, FavoritesActivity.class));
                    return true;
                case KeyEvent.KEYCODE_0:
                case KeyEvent.KEYCODE_STAR:
                    // פתח חיפוש
                    searchMode = true;
                    etSearch.requestFocus();
                    showToast("מצב חיפוש — לחץ 0 שוב לביטול");
                    return true;
                case KeyEvent.KEYCODE_6:
                    if (bound) {
                        int secs = getSharedPreferences("settings", MODE_PRIVATE).getInt("jump_seconds", 10);
                        musicService.seekBy(secs * 1000);
                        showToast("קדימה " + secs + " שניות");
                    }
                    return true;
                case KeyEvent.KEYCODE_4:
                    if (bound) {
                        int secs = getSharedPreferences("settings", MODE_PRIVATE).getInt("jump_seconds", 10);
                        musicService.seekBy(-secs * 1000);
                        showToast("אחורה " + secs + " שניות");
                    }
                    return true;
                case KeyEvent.KEYCODE_9:
                    if (bound) {
                        musicService.setPlaylist(filteredPaths, filteredNames);
                        musicService.playNext();
                        showToast("שיר הבא ⏭");
                    }
                    return true;
                case KeyEvent.KEYCODE_7:
                    if (bound) {
                        musicService.setPlaylist(filteredPaths, filteredNames);
                        musicService.playPrev();
                        showToast("שיר קודם ⏮");
                    }
                    return true;
                case KeyEvent.KEYCODE_DPAD_DOWN:
                    moveSelection(1);
                    return true;
                case KeyEvent.KEYCODE_DPAD_UP:
                    moveSelection(-1);
                    return true;
                case KeyEvent.KEYCODE_DPAD_CENTER:
                case KeyEvent.KEYCODE_ENTER:
                    playSongAt(selectedListIndex);
                    return true;
                case KeyEvent.KEYCODE_VOLUME_UP:
                    if (bound) musicService.adjustVolume(1);
                    return true;
                case KeyEvent.KEYCODE_VOLUME_DOWN:
                    if (bound) musicService.adjustVolume(-1);
                    return true;
                case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                case KeyEvent.KEYCODE_HEADSETHOOK:
                    if (bound) musicService.togglePlayPause();
                    return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }'''

content = content.replace(old_dispatch, new_dispatch)

with open('/home/claude/MusicPlayer/app/src/main/java/com/musicplayer/MainActivity.java', 'w') as f:
    f.write(content)

print("Done")